package foundya.ui;

import foundya.controller.RequestBoardController;
import foundya.model.Arrangement;
import foundya.model.Category;
import foundya.model.ItemRequest;
import foundya.model.Offer;
import foundya.model.OfferType;
import foundya.repository.CatalogRepository;
import foundya.service.SessionContext;
import foundya.ui.AppWidgets.*;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * Community Request Board workspace with progressive column disclosure,
 * live Right Detail Inspector in FULL mode, and themed request/offer dialogs.
 */
@SuppressWarnings("serial")
public class RequestBoardPanel extends JPanel {
    private final RequestBoardController requestCtrl;
    private final CatalogRepository catalogRepo;
    private final Frame parentFrame;
    private final Runnable onActivity;

    // Responsive containers & search filters
    private JPanel statsRow;
    private ModernTextField searchField;
    private JComboBox<Category> categoryCombo;
    private JPanel arrangementWrap;
    private JComboBox<String> arrangementCombo;
    private ActionButton filterBtn;
    private ActionButton resetBtn;
    private ActionButton refreshBtn;
    private ActionButton postBtn;
    private ActionButton viewOffersBtn;
    private JLabel resizeHintLabel;

    // Metrics
    private JLabel statOpenVal;
    private JLabel statBuyTradeVal;
    private JLabel statBorrowVal;

    // Table & Inspector
    private JTable requestTable;
    private DefaultTableModel tableModel;
    private ResponsiveTableHelper tableHelper;
    private InspectorShell inspectorPanel;
    private DetailLevel currentDetailLevel = DetailLevel.COMPACT;

    private List<ItemRequest> allRequests = new ArrayList<>();
    private List<ItemRequest> currentRequests = new ArrayList<>();

    public RequestBoardPanel(Frame parent, RequestBoardController requestCtrl, CatalogRepository catalogRepo) {
        this(parent, requestCtrl, catalogRepo, null);
    }

    public RequestBoardPanel(Frame parent, RequestBoardController requestCtrl, CatalogRepository catalogRepo, Runnable onActivity) {
        this.parentFrame = parent;
        this.requestCtrl = requestCtrl;
        this.catalogRepo = catalogRepo;
        this.onActivity = onActivity;

        setLayout(new BorderLayout(14, 14));
        setBackground(UIUtils.bgCanvas());
        setBorder(new EmptyBorder(16, 20, 14, 20));

        initUI();
        applyDetailLevel(DetailLevel.COMPACT);
        refreshRequests();
    }

    private void initUI() {
        JPanel topContainer = new JPanel();
        topContainer.setLayout(new BoxLayout(topContainer, BoxLayout.Y_AXIS));
        topContainer.setOpaque(false);

        // 1. KPI Metric Strip (MEDIUM & FULL)
        statsRow = new JPanel(new GridLayout(1, 3, 14, 0));
        statsRow.setOpaque(false);
        statsRow.setBorder(new EmptyBorder(0, 0, 12, 0));

        statOpenVal = new JLabel("0");
        statBuyTradeVal = new JLabel("0");
        statBorrowVal = new JLabel("0");

        statsRow.add(AppWidgets.createMetricCard("Open Requests", statOpenVal, UIUtils.SECONDARY_NAVY, UIUtils::renderClipboardIcon));
        statsRow.add(AppWidgets.createMetricCard("Buy / Trade Listings", statBuyTradeVal, UIUtils.GREEN_TEXT, UIUtils::renderTagIcon));
        statsRow.add(AppWidgets.createMetricCard("Borrow / Help Requests", statBorrowVal, UIUtils.YELLOW_TEXT, UIUtils::renderCalendarIcon));
        topContainer.add(statsRow);

        // 2. Search, Filter & Action Surface Card
        JPanel topBar = AppWidgets.createSurfaceCard();
        topBar.setLayout(new BorderLayout(12, 8));

        JPanel inputsPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
        inputsPanel.setOpaque(false);

        searchField = new ModernTextField("Search requests...", UIUtils::renderSearchIcon);
        searchField.setPreferredSize(new Dimension(195, 36));
        searchField.addActionListener(e -> applyFilters());
        searchField.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { applyFilters(); }
            @Override public void removeUpdate(DocumentEvent e) { applyFilters(); }
            @Override public void changedUpdate(DocumentEvent e) { applyFilters(); }
        });
        inputsPanel.add(searchField);

        categoryCombo = new JComboBox<>();
        categoryCombo.addItem(new Category(0, "All Categories"));
        for (Category c : catalogRepo.findAllCategories()) {
            categoryCombo.addItem(c);
        }
        AppWidgets.styleComboBox(categoryCombo);
        categoryCombo.setPreferredSize(new Dimension(145, 36));
        categoryCombo.addActionListener(e -> applyFilters());
        inputsPanel.add(categoryCombo);

        arrangementWrap = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        arrangementWrap.setOpaque(false);
        arrangementCombo = new JComboBox<>(new String[]{"All Types", "BUY", "TRADE", "BORROW"});
        AppWidgets.styleComboBox(arrangementCombo);
        arrangementCombo.setPreferredSize(new Dimension(115, 36));
        arrangementCombo.addActionListener(e -> applyFilters());
        arrangementWrap.add(arrangementCombo);
        inputsPanel.add(arrangementWrap);

        filterBtn = AppWidgets.createActionButton("Filter", ButtonVariant.SECONDARY, UIUtils::renderFilterIcon);
        filterBtn.addActionListener(e -> applyFilters());
        inputsPanel.add(filterBtn);

        resetBtn = AppWidgets.createActionButton("Reset", ButtonVariant.SECONDARY, null);
        resetBtn.addActionListener(e -> resetFilters());
        inputsPanel.add(resetBtn);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 2));
        actions.setOpaque(false);

        refreshBtn = AppWidgets.createActionButton("Refresh", ButtonVariant.SECONDARY, UIUtils::renderRefreshIcon);
        refreshBtn.addActionListener(e -> refreshRequests());

        postBtn = AppWidgets.createActionButton("Post Item Request", ButtonVariant.PRIMARY, UIUtils::renderPlusCircleIcon);
        postBtn.addActionListener(e -> openPostRequestDialog());

        actions.add(refreshBtn);
        actions.add(postBtn);

        topBar.add(inputsPanel, BorderLayout.CENTER);
        topBar.add(actions, BorderLayout.EAST);
        topContainer.add(topBar);
        add(topContainer, BorderLayout.NORTH);

        // Center Area: Table Card + Live Right Detail Inspector
        JPanel centerSplit = new JPanel(new BorderLayout(16, 0));
        centerSplit.setOpaque(false);

        JPanel tableCard = AppWidgets.createSurfaceCard();
        tableCard.setLayout(new BorderLayout());
        tableCard.setBorder(new EmptyBorder(10, 12, 10, 12));

        String[] cols = {"Req ID", "Item Title", "Category", "Arrangement", "Budget", "Needed By", "Status", "Requester"};
        tableModel = new DefaultTableModel(cols, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        requestTable = new JTable(tableModel);
        AppWidgets.styleModernTable(requestTable);

        tableHelper = new ResponsiveTableHelper(requestTable, Arrays.asList(
                new ColumnSpec(0, DetailLevel.COMPACT, 78, 65, 95, null),
                new ColumnSpec(1, DetailLevel.COMPACT, 210, 130, Integer.MAX_VALUE, null),
                new ColumnSpec(2, DetailLevel.MEDIUM, 140, 100, 195, null),
                new ColumnSpec(3, DetailLevel.COMPACT, 115, 95, 135, AppWidgets.arrangementBadgeRenderer()),
                new ColumnSpec(4, DetailLevel.MEDIUM, 140, 100, 185, null),
                new ColumnSpec(5, DetailLevel.MEDIUM, 105, 85, 130, null),
                new ColumnSpec(6, DetailLevel.COMPACT, 110, 95, 140, AppWidgets.statusBadgeRenderer()),
                new ColumnSpec(7, DetailLevel.MEDIUM, 130, 95, 180, null)
        ));

        requestTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) updateInspector();
        });
        requestTable.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && requestTable.getSelectedRow() >= 0) {
                    openRequestDetailsDialog();
                }
            }
        });

        JScrollPane reqScroll = AppWidgets.styleScrollPane(new JScrollPane(requestTable), false);
        AppWidgets.refreshScrollPaneTheme(reqScroll, UIUtils.bgSurface());
        tableCard.add(reqScroll, BorderLayout.CENTER);
        centerSplit.add(tableCard, BorderLayout.CENTER);

        inspectorPanel = new InspectorShell();
        centerSplit.add(inspectorPanel, BorderLayout.EAST);
        add(centerSplit, BorderLayout.CENTER);

        // Bottom Action Bar
        JPanel bottomBar = new JPanel(new BorderLayout(12, 0));
        bottomBar.setOpaque(false);

        resizeHintLabel = new JLabel("Resize or maximize window for full request details & live offers");
        resizeHintLabel.setFont(new Font("Segoe UI", Font.ITALIC, 12));
        resizeHintLabel.setForeground(UIUtils.textSecondary());
        bottomBar.add(resizeHintLabel, BorderLayout.WEST);

        JPanel btnGroup = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        btnGroup.setOpaque(false);
        viewOffersBtn = AppWidgets.createActionButton("View Request Details & Offers", ButtonVariant.PRIMARY, UIUtils::renderClipboardIcon);
        viewOffersBtn.addActionListener(e -> openRequestDetailsDialog());
        btnGroup.add(viewOffersBtn);
        bottomBar.add(btnGroup, BorderLayout.EAST);

        add(bottomBar, BorderLayout.SOUTH);
    }

    public void applyDetailLevel(DetailLevel level) {
        if (level == null) return;
        this.currentDetailLevel = level;
        boolean compact = (level == DetailLevel.COMPACT);
        boolean showMedium = !compact;
        boolean showFull = (level == DetailLevel.FULL);

        filterBtn.setIconOnly(compact);
        refreshBtn.setIconOnly(compact);
        postBtn.setIconOnly(compact);
        statsRow.setVisible(showMedium);
        arrangementWrap.setVisible(showMedium);
        resetBtn.setVisible(showMedium);
        inspectorPanel.setVisible(showFull);
        resizeHintLabel.setVisible(!showFull);

        tableHelper.applyDetailLevel(level);
        if (showFull) {
            updateInspector();
        } else {
            viewOffersBtn.setVisible(true);
        }
        revalidate();
        repaint();
    }

    public int getVisibleColumnCount() {
        return requestTable.getColumnCount();
    }

    public boolean isInspectorVisible() {
        return inspectorPanel.isVisible();
    }

    public void applyTheme() {
        setBackground(UIUtils.bgCanvas());
        if (categoryCombo != null) AppWidgets.applyComboTheme(categoryCombo);
        if (arrangementCombo != null) AppWidgets.applyComboTheme(arrangementCombo);
        if (resizeHintLabel != null) resizeHintLabel.setForeground(UIUtils.textSecondary());
        if (requestTable != null) {
            AppWidgets.applyTableTheme(requestTable);
            JScrollPane sp = (JScrollPane) SwingUtilities.getAncestorOfClass(JScrollPane.class, requestTable);
            AppWidgets.refreshScrollPaneTheme(sp, UIUtils.bgSurface());
        }
        if (inspectorPanel != null) {
            inspectorPanel.refreshTheme();
            if (currentDetailLevel == DetailLevel.FULL) {
                updateInspector();
            }
        }
        revalidate();
        repaint();
    }

    public void setSearchQuery(String query) {
        if (searchField != null) {
            searchField.setText(query != null ? query : "");
            applyFilters();
        }
    }

    public void resetFilters() {
        if (searchField != null) searchField.setText("");
        if (categoryCombo != null) categoryCombo.setSelectedIndex(0);
        if (arrangementCombo != null) arrangementCombo.setSelectedIndex(0);
        applyFilters();
    }

    public int getDisplayedRowCount() {
        return tableModel != null ? tableModel.getRowCount() : 0;
    }

    public void refreshRequests() {
        allRequests = requestCtrl.getOpenRequests();

        int openCount = 0, buyTradeCount = 0, borrowCount = 0;
        for (ItemRequest r : allRequests) {
            openCount++;
            if (r.getArrangement() == Arrangement.BUY || r.getArrangement() == Arrangement.TRADE) {
                buyTradeCount++;
            } else if (r.getArrangement() == Arrangement.BORROW) {
                borrowCount++;
            }
        }

        statOpenVal.setText(String.valueOf(openCount));
        statBuyTradeVal.setText(String.valueOf(buyTradeCount));
        statBorrowVal.setText(String.valueOf(borrowCount));

        applyFilters();
    }

    private void applyFilters() {
        String kw = searchField != null ? searchField.getText().trim().toLowerCase() : "";
        Category selCat = categoryCombo != null ? (Category) categoryCombo.getSelectedItem() : null;
        String selArr = arrangementCombo != null && arrangementCombo.getSelectedItem() != null
                ? arrangementCombo.getSelectedItem().toString()
                : "All Types";

        List<ItemRequest> filtered = new ArrayList<>();
        for (ItemRequest r : allRequests) {
            if (selCat != null && selCat.getId() > 0) {
                if (r.getCategoryName() == null || !r.getCategoryName().equalsIgnoreCase(selCat.getName())) {
                    continue;
                }
            }
            if (!"All Types".equalsIgnoreCase(selArr)) {
                if (r.getArrangement() == null || !r.getArrangement().name().equalsIgnoreCase(selArr)) {
                    continue;
                }
            }
            if (!kw.isEmpty()) {
                boolean match = containsIgnoreCase("#" + r.getId(), kw)
                        || containsIgnoreCase(r.getTitle(), kw)
                        || containsIgnoreCase(r.getDescription(), kw)
                        || containsIgnoreCase(r.getCategoryName(), kw)
                        || containsIgnoreCase(r.getArrangement() != null ? r.getArrangement().name() : "", kw)
                        || containsIgnoreCase(r.getTradeItem(), kw)
                        || containsIgnoreCase(r.getRequesterName(), kw)
                        || containsIgnoreCase(r.getStatus() != null ? r.getStatus().name() : "", kw);
                if (!match) continue;
            }
            filtered.add(r);
        }

        currentRequests = filtered;
        tableModel.setRowCount(0);
        for (ItemRequest r : currentRequests) {
            tableModel.addRow(new Object[]{
                    "#" + r.getId(),
                    r.getTitle(),
                    r.getCategoryName(),
                    r.getArrangement().name(),
                    formatBudget(r),
                    r.getNeededBy() != null ? r.getNeededBy().toString() : "Flexible",
                    r.getStatus().name(),
                    r.getRequesterName()
            });
        }

        if (currentDetailLevel == DetailLevel.FULL) {
            updateInspector();
        }
    }

    private static boolean containsIgnoreCase(String hay, String lowerNeedle) {
        return hay != null && hay.toLowerCase().contains(lowerNeedle);
    }

    private static String formatBudget(ItemRequest r) {
        if (r.getBudgetMin() == null && r.getBudgetMax() == null) return "N/A";
        int min = r.getBudgetMin() != null ? r.getBudgetMin().intValue() : 0;
        int max = r.getBudgetMax() != null ? r.getBudgetMax().intValue() : 0;
        return "PKR " + min + " - " + max;
    }

    private void updateInspector() {
        if (currentDetailLevel != DetailLevel.FULL) return;
        int sel = requestTable.getSelectedRow();
        if (sel < 0 || sel >= currentRequests.size()) {
            viewOffersBtn.setVisible(true);
            inspectorPanel.showEmpty(
                    "Select an Item Request",
                    "Choose any request on the left to inspect its budget, timeline, description, and community offers.",
                    UIUtils::renderClipboardIcon
            );
            return;
        }
        viewOffersBtn.setVisible(false);

        ItemRequest brief = currentRequests.get(sel);
        ItemRequest req = requestCtrl.viewRequest(brief.getId());
        if (req == null) req = brief;
        List<Offer> offers = requestCtrl.getOffers(req.getId());

        JLabel arrBadge;
        if (req.getArrangement() == Arrangement.BUY) arrBadge = UIUtils.createBadge("BUY", UIUtils.badgeGreenBg(), UIUtils.badgeGreenText());
        else if (req.getArrangement() == Arrangement.TRADE) arrBadge = UIUtils.createBadge("TRADE", UIUtils.badgePurpleBg(), UIUtils.badgePurpleText());
        else if (req.getArrangement() == Arrangement.BORROW) arrBadge = UIUtils.createBadge("BORROW", UIUtils.badgeYellowBg(), UIUtils.badgeYellowText());
        else arrBadge = UIUtils.createBadge(req.getArrangement().name(), UIUtils.badgeBlueBg(), UIUtils.badgeBlueText());

        inspectorPanel.beginDetail(
                req.getTitle(),
                "#" + req.getId(),
                arrBadge,
                UIUtils.getStatusBadge(req.getStatus().name())
        );

        inspectorPanel.addMetaRow("Category", req.getCategoryName());
        inspectorPanel.addMetaRow("Budget Range", formatBudget(req));
        if (req.getTradeItem() != null && !req.getTradeItem().trim().isEmpty()) {
            inspectorPanel.addMetaRow("Trade Offered", req.getTradeItem());
        }
        inspectorPanel.addMetaRow("Needed By", req.getNeededBy() != null ? req.getNeededBy().toString() : "Flexible");
        inspectorPanel.addMetaRow("Requester", req.getRequesterName());
        inspectorPanel.addMetaRow("Contact Phone", req.getRequesterPhone());

        inspectorPanel.addSectionBox("Request Description", req.getDescription());

        inspectorPanel.addSectionHeader("Submitted Offers (" + offers.size() + ")");
        if (offers.isEmpty()) {
            inspectorPanel.addSubItemCard("No offers yet", "Be the first peer to propose an offer on this request.", null);
        } else {
            int limit = Math.min(offers.size(), 5);
            for (int i = 0; i < limit; i++) {
                Offer o = offers.get(i);
                String priceOrTrade = o.getPrice() != null ? ("PKR " + o.getPrice().intValue()) : (o.getTradeItem() != null && !o.getTradeItem().isEmpty() ? o.getTradeItem() : "Trade");
                String line1 = o.getOfferorName() + " — " + priceOrTrade;
                String line2 = o.getOfferType() + " | Condition: " + o.getItemCondition()
                        + (o.getMessage() != null && !o.getMessage().isEmpty() ? " | " + o.getMessage() : "");
                inspectorPanel.addSubItemCard(line1, line2, UIUtils.getStatusBadge(o.getStatus().name()));
            }
        }

        final ItemRequest targetReq = req;
        JButton makeOfferBtn = AppWidgets.createActionButton("Submit Offer", ButtonVariant.SECONDARY, UIUtils::renderPlusCircleIcon);
        makeOfferBtn.addActionListener(e -> openMakeOfferDialog(targetReq.getId(), null));

        JButton manageBtn = AppWidgets.createActionButton("Manage Offers", ButtonVariant.PRIMARY, UIUtils::renderClipboardIcon);
        manageBtn.addActionListener(e -> openRequestDetailsDialog());

        inspectorPanel.setActions(makeOfferBtn, manageBtn);
        inspectorPanel.finishDetail();
    }

    // UC9: Post Item Request Dialog
    private void openPostRequestDialog() {
        if (!SessionContext.isLoggedIn()) {
            JOptionPane.showMessageDialog(this, "Please sign in to post an item request.", "Authentication Required", JOptionPane.WARNING_MESSAGE);
            return;
        }

        JDialog dlg = AppWidgets.createModalDialog(
                parentFrame,
                "Post Item Request",
                "Specify what you are looking for — all posts are screened automatically for policy compliance.",
                560, 620
        );

        JPanel p = new JPanel(new GridBagLayout());
        p.setBackground(UIUtils.bgCanvas());
        p.setBorder(new EmptyBorder(16, 22, 16, 22));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.insets = new Insets(4, 2, 4, 2);
        gbc.weightx = 1.0;

        ModernTextField titleF = new ModernTextField("e.g., Casio fx-991EX Scientific Calculator", UIUtils::renderTagIcon);
        JComboBox<Category> catCombo = new JComboBox<>();
        for (Category c : catalogRepo.findAllCategories()) catCombo.addItem(c);
        AppWidgets.styleComboBox(catCombo);

        JTextArea descA = new JTextArea(3, 20);
        AppWidgets.styleTextArea(descA);
        JScrollPane descScroll = AppWidgets.styleScrollPane(new JScrollPane(descA), true);
        descScroll.setPreferredSize(new Dimension(200, 82));

        JComboBox<Arrangement> arrCombo = new JComboBox<>(Arrangement.values());
        AppWidgets.styleComboBox(arrCombo);

        ModernTextField bMinF = new ModernTextField("e.g., 1500", null);
        ModernTextField bMaxF = new ModernTextField("e.g., 4000", null);
        ModernTextField tradeF = new ModernTextField("Item offered in exchange (if trading)", null);
        ModernTextField daysF = new ModernTextField("7", UIUtils::renderCalendarIcon);
        daysF.setText("7");

        gbc.gridx = 0; gbc.gridy = 0; p.add(AppWidgets.createFormLabel("Item Name / Title *"), gbc);
        gbc.gridy = 1; p.add(titleF, gbc);

        gbc.gridy = 2; p.add(AppWidgets.createFormLabel("Category *"), gbc);
        gbc.gridy = 3; p.add(catCombo, gbc);

        gbc.gridy = 4; p.add(AppWidgets.createFormLabel("Detailed Description *"), gbc);
        gbc.gridy = 5; p.add(descScroll, gbc);

        gbc.gridy = 6; p.add(AppWidgets.createFormLabel("Preferred Arrangement"), gbc);
        gbc.gridy = 7; p.add(arrCombo, gbc);

        gbc.gridy = 8;
        JPanel budgetPanel = new JPanel(new GridLayout(1, 2, 10, 0));
        budgetPanel.setOpaque(false);
        JPanel b1 = new JPanel(new BorderLayout(0, 4));
        b1.setOpaque(false);
        b1.add(AppWidgets.createFormLabel("Min Budget (PKR)"), BorderLayout.NORTH);
        b1.add(bMinF, BorderLayout.CENTER);
        JPanel b2 = new JPanel(new BorderLayout(0, 4));
        b2.setOpaque(false);
        b2.add(AppWidgets.createFormLabel("Max Budget (PKR)"), BorderLayout.NORTH);
        b2.add(bMaxF, BorderLayout.CENTER);
        budgetPanel.add(b1);
        budgetPanel.add(b2);
        p.add(budgetPanel, gbc);

        gbc.gridy = 9; p.add(AppWidgets.createFormLabel("Item Offered in Trade (if applicable)"), gbc);
        gbc.gridy = 10; p.add(tradeF, gbc);

        gbc.gridy = 11; p.add(AppWidgets.createFormLabel("Needed within (days)"), gbc);
        gbc.gridy = 12; p.add(daysF, gbc);

        JScrollPane pScroll = AppWidgets.styleScrollPane(new JScrollPane(p), false);
        AppWidgets.refreshScrollPaneTheme(pScroll, UIUtils.bgCanvas());
        dlg.add(pScroll, BorderLayout.CENTER);

        JButton cancelBtn = AppWidgets.createActionButton("Cancel", ButtonVariant.SECONDARY, null);
        cancelBtn.addActionListener(e -> dlg.dispose());

        JButton submitBtn = AppWidgets.createActionButton("Publish Request", ButtonVariant.PRIMARY, UIUtils::renderCheckCircleIcon);
        submitBtn.addActionListener(e -> {
            Category c = (Category) catCombo.getSelectedItem();
            Double minB = null, maxB = null;
            try {
                if (!bMinF.getText().trim().isEmpty()) minB = Double.parseDouble(bMinF.getText().trim());
                if (!bMaxF.getText().trim().isEmpty()) maxB = Double.parseDouble(bMaxF.getText().trim());
            } catch (Exception ignored) {}

            int days = 7;
            try { days = Integer.parseInt(daysF.getText().trim()); } catch (Exception ignored) {}
            LocalDate needed = LocalDate.now().plusDays(days);

            try {
                Map<String, Object> res = requestCtrl.postItemRequest(
                        titleF.getText().trim(),
                        descA.getText().trim(),
                        c != null ? c.getId() : 1,
                        c != null ? c.getName() : "General",
                        (Arrangement) arrCombo.getSelectedItem(),
                        minB, maxB,
                        tradeF.getText().trim(),
                        needed
                );
                JOptionPane.showMessageDialog(dlg, res.get("message"), "Request Published", JOptionPane.INFORMATION_MESSAGE);
                dlg.dispose();
                refreshRequests();
                if (onActivity != null) onActivity.run();
            } catch (SecurityException secEx) {
                JOptionPane.showMessageDialog(dlg, secEx.getMessage(), "Prohibited Item Alert", JOptionPane.ERROR_MESSAGE);
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(dlg, ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
            }
        });

        dlg.add(AppWidgets.createDialogFooter(cancelBtn, submitBtn), BorderLayout.SOUTH);
        dlg.setVisible(true);
    }

    // UC10 & UC11: View Request & Offers Dialog
    private void openRequestDetailsDialog() {
        int sel = requestTable.getSelectedRow();
        if (sel < 0) {
            JOptionPane.showMessageDialog(this, "Please select an item request from the table.", "Select Request", JOptionPane.WARNING_MESSAGE);
            return;
        }

        ItemRequest req = requestCtrl.viewRequest(currentRequests.get(sel).getId());
        if (req == null) req = currentRequests.get(sel);

        JDialog dlg = AppWidgets.createModalDialog(
                parentFrame,
                "Request #" + req.getId() + " — " + req.getTitle(),
                "Arrangement: " + req.getArrangement() + "   |   Category: " + req.getCategoryName(),
                740, 620
        );

        JPanel body = new JPanel(new BorderLayout(12, 12));
        body.setBackground(UIUtils.bgCanvas());
        body.setBorder(new EmptyBorder(14, 18, 14, 18));

        JPanel topBox = AppWidgets.createSurfaceCard();
        topBox.setLayout(new BoxLayout(topBox, BoxLayout.Y_AXIS));

        JPanel topMetaRow = new JPanel(new BorderLayout(8, 0));
        topMetaRow.setOpaque(false);
        JLabel requesterLbl = new JLabel("Requester: " + req.getRequesterName() + " (" + req.getRequesterPhone() + ")   |   Budget: " + formatBudget(req));
        requesterLbl.setFont(UIUtils.FONT_BOLD);
        requesterLbl.setForeground(UIUtils.textPrimary());
        topMetaRow.add(requesterLbl, BorderLayout.WEST);
        topMetaRow.add(UIUtils.getStatusBadge(req.getStatus().name()), BorderLayout.EAST);
        topBox.add(topMetaRow);
        topBox.add(Box.createVerticalStrut(6));

        JLabel descLbl = new JLabel("<html><div style='width:640px;'>" + AppWidgets.escapeHtml(req.getDescription()) + "</div></html>");
        descLbl.setFont(UIUtils.FONT_REGULAR);
        descLbl.setForeground(UIUtils.textSecondary());
        topBox.add(descLbl);

        body.add(topBox, BorderLayout.NORTH);

        List<Offer> offers = requestCtrl.getOffers(req.getId());
        String[] cols = {"Offer ID", "Offerer", "Type", "Price", "Condition", "Status", "Message"};
        DefaultTableModel offerModel = new DefaultTableModel(cols, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        for (Offer o : offers) {
            offerModel.addRow(new Object[]{
                    "#" + o.getId(),
                    o.getOfferorName(),
                    o.getOfferType(),
                    o.getPrice() != null ? "PKR " + o.getPrice() : "Trade",
                    o.getItemCondition(),
                    o.getStatus().name(),
                    o.getMessage()
            });
        }
        JTable offerTable = new JTable(offerModel);
        AppWidgets.styleModernTable(offerTable);
        offerTable.getColumnModel().getColumn(5).setCellRenderer(AppWidgets.statusBadgeRenderer());

        JPanel centerCard = AppWidgets.createSurfaceCard();
        centerCard.setLayout(new BorderLayout(0, 8));
        JLabel offTitle = AppWidgets.createFormLabel("Submitted Community Offers (" + offers.size() + ")");
        centerCard.add(offTitle, BorderLayout.NORTH);
        JScrollPane offerScroll = AppWidgets.styleScrollPane(new JScrollPane(offerTable), false);
        AppWidgets.refreshScrollPaneTheme(offerScroll, UIUtils.bgSurface());
        centerCard.add(offerScroll, BorderLayout.CENTER);
        body.add(centerCard, BorderLayout.CENTER);

        dlg.add(body, BorderLayout.CENTER);

        JButton closeBtn = AppWidgets.createActionButton("Close", ButtonVariant.SECONDARY, null);
        closeBtn.addActionListener(e -> dlg.dispose());

        JButton makeOfferBtn = AppWidgets.createActionButton("Submit Offer on Request", ButtonVariant.SECONDARY, UIUtils::renderPlusCircleIcon);
        final ItemRequest finalReq = req;
        makeOfferBtn.addActionListener(e -> openMakeOfferDialog(finalReq.getId(), dlg));

        JButton acceptOfferBtn = AppWidgets.createActionButton("Accept Selected Offer", ButtonVariant.PRIMARY, UIUtils::renderCheckCircleIcon);
        acceptOfferBtn.addActionListener(e -> {
            int offSel = offerTable.getSelectedRow();
            if (offSel < 0) {
                JOptionPane.showMessageDialog(dlg, "Please select an offer to accept.", "Select Offer", JOptionPane.WARNING_MESSAGE);
                return;
            }
            Offer selOffer = offers.get(offSel);
            try {
                Map<String, Object> res = requestCtrl.acceptOffer(selOffer.getId());
                JOptionPane.showMessageDialog(dlg, res.get("message"), "Offer Accepted", JOptionPane.INFORMATION_MESSAGE);
                dlg.dispose();
                refreshRequests();
                if (onActivity != null) onActivity.run();
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(dlg, ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
            }
        });

        dlg.add(AppWidgets.createDialogFooter(closeBtn, makeOfferBtn, acceptOfferBtn), BorderLayout.SOUTH);
        dlg.setVisible(true);
    }

    // UC10: Submit Offer Dialog
    private void openMakeOfferDialog(int requestId, JDialog parentDlg) {
        if (!SessionContext.isLoggedIn()) {
            JOptionPane.showMessageDialog(parentDlg != null ? parentDlg : this,
                    "Please sign in to submit an offer.", "Authentication Required", JOptionPane.WARNING_MESSAGE);
            return;
        }

        JDialog dlg = AppWidgets.createModalDialog(
                parentFrame,
                "Submit Offer — Request #" + requestId,
                "Propose a sale, trade, or loan price and condition directly to the requester.",
                520, 520
        );
        if (parentDlg != null) dlg.setLocationRelativeTo(parentDlg);

        JPanel p = new JPanel(new GridBagLayout());
        p.setBackground(UIUtils.bgCanvas());
        p.setBorder(new EmptyBorder(16, 22, 16, 22));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.insets = new Insets(4, 2, 4, 2);
        gbc.weightx = 1.0;

        JComboBox<OfferType> typeCombo = new JComboBox<>(OfferType.values());
        AppWidgets.styleComboBox(typeCombo);

        ModernTextField priceF = new ModernTextField("Amount in PKR (leave blank if trade)", null);
        ModernTextField tradeItemF = new ModernTextField("Item offered in exchange (if trading)", UIUtils::renderTagIcon);
        JComboBox<String> condCombo = new JComboBox<>(new String[]{"Brand New", "Like New", "Good", "Used / Fair"});
        AppWidgets.styleComboBox(condCombo);

        JTextArea msgA = new JTextArea(3, 20);
        AppWidgets.styleTextArea(msgA);
        JScrollPane msgScroll = AppWidgets.styleScrollPane(new JScrollPane(msgA), true);
        msgScroll.setPreferredSize(new Dimension(200, 82));

        gbc.gridx = 0; gbc.gridy = 0; p.add(AppWidgets.createFormLabel("Offer Type"), gbc);
        gbc.gridy = 1; p.add(typeCombo, gbc);

        gbc.gridy = 2; p.add(AppWidgets.createFormLabel("Price / Fee (PKR)"), gbc);
        gbc.gridy = 3; p.add(priceF, gbc);

        gbc.gridy = 4; p.add(AppWidgets.createFormLabel("Trade Item (if offering item exchange)"), gbc);
        gbc.gridy = 5; p.add(tradeItemF, gbc);

        gbc.gridy = 6; p.add(AppWidgets.createFormLabel("Item Condition"), gbc);
        gbc.gridy = 7; p.add(condCombo, gbc);

        gbc.gridy = 8; p.add(AppWidgets.createFormLabel("Message to Requester"), gbc);
        gbc.gridy = 9; p.add(msgScroll, gbc);

        JScrollPane pScroll = AppWidgets.styleScrollPane(new JScrollPane(p), false);
        AppWidgets.refreshScrollPaneTheme(pScroll, UIUtils.bgCanvas());
        dlg.add(pScroll, BorderLayout.CENTER);

        JButton cancelBtn = AppWidgets.createActionButton("Cancel", ButtonVariant.SECONDARY, null);
        cancelBtn.addActionListener(e -> dlg.dispose());

        JButton submitOfferBtn = AppWidgets.createActionButton("Submit Offer", ButtonVariant.PRIMARY, UIUtils::renderCheckCircleIcon);
        submitOfferBtn.addActionListener(e -> {
            Double price = null;
            try {
                if (!priceF.getText().trim().isEmpty()) price = Double.parseDouble(priceF.getText().trim());
            } catch (Exception ignored) {}

            try {
                Map<String, Object> res = requestCtrl.submitOffer(
                        requestId,
                        (OfferType) typeCombo.getSelectedItem(),
                        price,
                        tradeItemF.getText().trim(),
                        (String) condCombo.getSelectedItem(),
                        msgA.getText().trim(),
                        null
                );
                JOptionPane.showMessageDialog(dlg, res.get("message"), "Offer Submitted", JOptionPane.INFORMATION_MESSAGE);
                dlg.dispose();
                if (parentDlg != null) parentDlg.dispose();
                refreshRequests();
                if (onActivity != null) onActivity.run();
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(dlg, ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
            }
        });

        dlg.add(AppWidgets.createDialogFooter(cancelBtn, submitOfferBtn), BorderLayout.SOUTH);
        dlg.setVisible(true);
    }
}
