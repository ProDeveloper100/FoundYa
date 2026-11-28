package foundya.ui;

import foundya.controller.ClaimController;
import foundya.controller.LostItemController;
import foundya.model.*;
import foundya.repository.CatalogRepository;
import foundya.service.SessionContext;
import foundya.ui.AppWidgets.*;

import javax.swing.*;
import javax.swing.border.CompoundBorder;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.time.LocalDateTime;
import java.util.*;
import java.util.List;

/**
 * Lost & Found Hub workspace with progressive detail disclosure across
 * COMPACT, MEDIUM, and FULL window breakpoints plus themed workflow dialogs.
 */
@SuppressWarnings("serial")
public class LostAndFoundPanel extends JPanel {
    private final LostItemController itemCtrl;
    private final ClaimController claimCtrl;
    private final CatalogRepository catalogRepo;
    private final Frame parentFrame;
    private final Runnable onActivity;

    // Top responsive containers
    private JPanel statsRow;
    private JPanel locationWrap;
    private ActionButton filterBtn;
    private JButton resetBtn;
    private ActionButton myItemsBtn;
    private ActionButton reportBtn;
    private ActionButton disputeBtn;
    private ActionButton viewClaimBtn;
    private JLabel resizeHintLabel;

    // Filters & Metrics
    private ModernTextField searchField;
    private JComboBox<Category> categoryCombo;
    private ModernTextField locationField;
    private JLabel statActiveVal;
    private JLabel statUnderReviewVal;
    private JLabel statReturnedVal;

    // Table & Inspector
    private JTable itemTable;
    private DefaultTableModel tableModel;
    private ResponsiveTableHelper tableHelper;
    private InspectorShell inspectorPanel;
    private DetailLevel currentDetailLevel = DetailLevel.COMPACT;

    private List<LostItem> currentList = new ArrayList<>();

    public LostAndFoundPanel(Frame parent, LostItemController itemCtrl, ClaimController claimCtrl, CatalogRepository catalogRepo) {
        this(parent, itemCtrl, claimCtrl, catalogRepo, null);
    }

    public LostAndFoundPanel(Frame parent, LostItemController itemCtrl, ClaimController claimCtrl,
                             CatalogRepository catalogRepo, Runnable onActivity) {
        this.parentFrame = parent;
        this.itemCtrl = itemCtrl;
        this.claimCtrl = claimCtrl;
        this.catalogRepo = catalogRepo;
        this.onActivity = onActivity;

        setLayout(new BorderLayout(14, 14));
        setBackground(UIUtils.bgCanvas());
        setBorder(new EmptyBorder(16, 20, 14, 20));

        initUI();
        applyDetailLevel(DetailLevel.COMPACT);
        refreshItems();
    }

    private void initUI() {
        JPanel topContainer = new JPanel();
        topContainer.setLayout(new BoxLayout(topContainer, BoxLayout.Y_AXIS));
        topContainer.setOpaque(false);

        // 1. KPI Stat Row (MEDIUM & FULL)
        statsRow = new JPanel(new GridLayout(1, 3, 14, 0));
        statsRow.setOpaque(false);
        statsRow.setBorder(new EmptyBorder(0, 0, 12, 0));

        statActiveVal = new JLabel("0");
        statUnderReviewVal = new JLabel("0");
        statReturnedVal = new JLabel("0");

        statsRow.add(AppWidgets.createMetricCard("Verified Active Listings", statActiveVal, UIUtils.SECONDARY_NAVY, UIUtils::renderSearchIcon));
        statsRow.add(AppWidgets.createMetricCard("Claims Under Review", statUnderReviewVal, UIUtils.PURPLE_TEXT, UIUtils::renderDocumentIcon));
        statsRow.add(AppWidgets.createMetricCard("Successfully Returned", statReturnedVal, UIUtils.GREEN_TEXT, UIUtils::renderCheckCircleIcon));
        topContainer.add(statsRow);

        // 2. Filter & Action Surface Card
        JPanel filterCard = AppWidgets.createSurfaceCard();
        filterCard.setLayout(new BorderLayout(12, 8));

        JPanel inputsPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
        inputsPanel.setOpaque(false);

        searchField = new ModernTextField("Search keywords...", UIUtils::renderSearchIcon);
        searchField.setPreferredSize(new Dimension(160, 36));
        searchField.addActionListener(e -> refreshItems());
        inputsPanel.add(searchField);

        categoryCombo = new JComboBox<>();
        categoryCombo.addItem(new Category(0, "All Categories"));
        for (Category c : catalogRepo.findAllCategories()) {
            categoryCombo.addItem(c);
        }
        AppWidgets.styleComboBox(categoryCombo);
        categoryCombo.setPreferredSize(new Dimension(145, 36));
        categoryCombo.addActionListener(e -> refreshItems());
        inputsPanel.add(categoryCombo);

        locationWrap = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        locationWrap.setOpaque(false);
        locationField = new ModernTextField("Location...", UIUtils::renderLocationPinIcon);
        locationField.setPreferredSize(new Dimension(140, 36));
        locationField.addActionListener(e -> refreshItems());
        locationWrap.add(locationField);
        inputsPanel.add(locationWrap);

        filterBtn = AppWidgets.createActionButton("Filter", ButtonVariant.SECONDARY, UIUtils::renderFilterIcon);
        filterBtn.addActionListener(e -> refreshItems());
        inputsPanel.add(filterBtn);

        resetBtn = AppWidgets.createActionButton("Reset", ButtonVariant.SECONDARY, null);
        resetBtn.addActionListener(e -> {
            searchField.setText("");
            categoryCombo.setSelectedIndex(0);
            locationField.setText("");
            refreshItems();
        });
        inputsPanel.add(resetBtn);

        JPanel actionsPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 2));
        actionsPanel.setOpaque(false);

        myItemsBtn = AppWidgets.createActionButton("My Listings", ButtonVariant.SECONDARY, UIUtils::renderDocumentIcon);
        myItemsBtn.addActionListener(e -> openMyItemsDialog());

        reportBtn = AppWidgets.createActionButton("Report Lost Item", ButtonVariant.PRIMARY, UIUtils::renderPlusCircleIcon);
        reportBtn.addActionListener(e -> openReportDialog());

        actionsPanel.add(myItemsBtn);
        actionsPanel.add(reportBtn);

        filterCard.add(inputsPanel, BorderLayout.CENTER);
        filterCard.add(actionsPanel, BorderLayout.EAST);
        topContainer.add(filterCard);

        add(topContainer, BorderLayout.NORTH);

        // Center Area: Table Card + Contextual Right Inspector
        JPanel centerSplit = new JPanel(new BorderLayout(16, 0));
        centerSplit.setOpaque(false);

        JPanel tableCard = AppWidgets.createSurfaceCard();
        tableCard.setLayout(new BorderLayout());
        tableCard.setBorder(new EmptyBorder(10, 12, 10, 12));

        String[] columns = {"Ref ID", "Item Title", "Category", "Location", "Date Lost", "Listing Status", "Owner"};
        tableModel = new DefaultTableModel(columns, 0) {
            @Override public boolean isCellEditable(int row, int col) { return false; }
        };
        itemTable = new JTable(tableModel);
        AppWidgets.styleModernTable(itemTable);

        tableHelper = new ResponsiveTableHelper(itemTable, Arrays.asList(
                new ColumnSpec(0, DetailLevel.COMPACT, 108, 92, 130, null),
                new ColumnSpec(1, DetailLevel.COMPACT, 230, 140, Integer.MAX_VALUE, null),
                new ColumnSpec(2, DetailLevel.COMPACT, 145, 110, 210, null),
                new ColumnSpec(3, DetailLevel.MEDIUM, 145, 100, 210, null),
                new ColumnSpec(4, DetailLevel.MEDIUM, 105, 90, 130, null),
                new ColumnSpec(5, DetailLevel.COMPACT, 145, 125, 175, AppWidgets.statusBadgeRenderer()),
                new ColumnSpec(6, DetailLevel.MEDIUM, 130, 95, 180, null)
        ));

        itemTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) updateInspector();
        });
        itemTable.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && itemTable.getSelectedRow() >= 0) {
                    openClaimDialog();
                }
            }
        });

        JScrollPane itemScroll = AppWidgets.styleScrollPane(new JScrollPane(itemTable), false);
        AppWidgets.refreshScrollPaneTheme(itemScroll, UIUtils.bgSurface());
        tableCard.add(itemScroll, BorderLayout.CENTER);
        centerSplit.add(tableCard, BorderLayout.CENTER);

        inspectorPanel = new InspectorShell();
        centerSplit.add(inspectorPanel, BorderLayout.EAST);
        add(centerSplit, BorderLayout.CENTER);

        // Bottom Action Bar
        JPanel bottomBar = new JPanel(new BorderLayout(12, 0));
        bottomBar.setOpaque(false);

        resizeHintLabel = new JLabel("Resize or maximize window for full item details & live preview");
        resizeHintLabel.setFont(new Font("Segoe UI", Font.ITALIC, 12));
        resizeHintLabel.setForeground(UIUtils.textSecondary());
        bottomBar.add(resizeHintLabel, BorderLayout.WEST);

        JPanel btnGroup = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        btnGroup.setOpaque(false);

        disputeBtn = AppWidgets.createActionButton("Report Dispute", ButtonVariant.DANGER_OUTLINE, UIUtils::renderAlertIcon);
        disputeBtn.addActionListener(e -> openDisputeDialog());

        viewClaimBtn = AppWidgets.createActionButton("View Details & Submit Claim", ButtonVariant.PRIMARY, UIUtils::renderCheckCircleIcon);
        viewClaimBtn.addActionListener(e -> openClaimDialog());

        btnGroup.add(disputeBtn);
        btnGroup.add(viewClaimBtn);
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
        myItemsBtn.setIconOnly(compact);
        reportBtn.setIconOnly(compact);
        disputeBtn.setIconOnly(compact);

        statsRow.setVisible(showMedium);
        locationWrap.setVisible(showMedium);
        resetBtn.setVisible(showMedium);
        inspectorPanel.setVisible(showFull);
        resizeHintLabel.setVisible(!showFull);

        tableHelper.applyDetailLevel(level);
        if (showFull) {
            updateInspector();
        } else {
            viewClaimBtn.setVisible(true);
        }
        revalidate();
        repaint();
    }

    public int getVisibleColumnCount() {
        return itemTable.getColumnCount();
    }

    public boolean isInspectorVisible() {
        return inspectorPanel.isVisible();
    }

    public void applyTheme() {
        setBackground(UIUtils.bgCanvas());
        if (resizeHintLabel != null) {
            resizeHintLabel.setForeground(UIUtils.textSecondary());
        }
        if (categoryCombo != null) {
            AppWidgets.applyComboTheme(categoryCombo);
        }
        if (itemTable != null) {
            AppWidgets.applyTableTheme(itemTable);
            JScrollPane sp = (JScrollPane) SwingUtilities.getAncestorOfClass(JScrollPane.class, itemTable);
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

    public void refreshItems() {
        String kw = searchField.getText().trim();
        Category selectedCat = (Category) categoryCombo.getSelectedItem();
        Integer catId = (selectedCat != null && selectedCat.getId() > 0) ? selectedCat.getId() : null;
        String loc = locationField.getText().trim();

        currentList = itemCtrl.searchListings(kw, catId, loc);
        tableModel.setRowCount(0);

        int active = 0, underReview = 0, returned = 0;
        for (LostItem item : currentList) {
            if (item.getStatus() == ListingStatus.ACTIVE_LISTING) active++;
            else if (item.getStatus() == ListingStatus.CLAIM_UNDER_REVIEW) underReview++;
            else if (item.getStatus() == ListingStatus.RETURNED) returned++;

            tableModel.addRow(new Object[]{
                    item.getReferenceId(),
                    item.getTitle(),
                    item.getCategoryName(),
                    item.getLocation(),
                    item.getDateLost() != null ? item.getDateLost().toLocalDate().toString() : "Unknown",
                    item.getStatus().name(),
                    item.getOwnerName()
            });
        }

        statActiveVal.setText(String.valueOf(active));
        statUnderReviewVal.setText(String.valueOf(underReview));
        statReturnedVal.setText(String.valueOf(returned));

        if (currentDetailLevel == DetailLevel.FULL) {
            updateInspector();
        }
    }

    private void updateInspector() {
        if (currentDetailLevel != DetailLevel.FULL) return;
        int sel = itemTable.getSelectedRow();
        if (sel < 0 || sel >= currentList.size()) {
            viewClaimBtn.setVisible(true);
            inspectorPanel.showEmpty(
                    "Select a Lost Item",
                    "Choose any listing on the left to inspect its full description, verification questions, and claim options.",
                    UIUtils::renderSearchIcon
            );
            return;
        }
        viewClaimBtn.setVisible(false);

        LostItem brief = currentList.get(sel);
        LostItem full = itemCtrl.selectSubmission(brief.getReferenceId());
        if (full == null) full = brief;

        inspectorPanel.beginDetail(
                full.getTitle(),
                full.getReferenceId(),
                UIUtils.getStatusBadge(full.getStatus().name())
        );

        inspectorPanel.addMetaRow("Category", full.getCategoryName());
        inspectorPanel.addMetaRow("Location Lost", full.getLocation());
        inspectorPanel.addMetaRow("Date Lost", full.getDateLost() != null ? full.getDateLost().toLocalDate().toString() : "Unknown");
        inspectorPanel.addMetaRow("Submitted", full.getSubmittedAt() != null ? full.getSubmittedAt().toLocalDate().toString() : "—");
        inspectorPanel.addMetaRow("Reported By", full.getOwnerName());
        inspectorPanel.addMetaRow("Evidence Photos", full.getImages().size() + " file(s) attached");

        inspectorPanel.addSectionBox("Item Description", full.getDescription());

        User currentUser = SessionContext.getCurrentUser();
        boolean canSeePrivateMarks = currentUser != null && (currentUser.isAdmin() || currentUser.getId() == full.getOwnerId());
        if (canSeePrivateMarks && full.getDistinguishingMarks() != null && !full.getDistinguishingMarks().trim().isEmpty()) {
            inspectorPanel.addSectionBox("Distinguishing Marks (Private)", full.getDistinguishingMarks());
        }

        List<VerificationQuestion> qs = full.getVerificationQuestions();
        inspectorPanel.addSectionHeader("Ownership Verification (" + qs.size() + ")");
        if (qs.isEmpty()) {
            inspectorPanel.addSubItemCard("No custom verification questions", "Claimants may submit photo proof.", null);
        } else {
            for (int i = 0; i < qs.size(); i++) {
                inspectorPanel.addSubItemCard("Q" + (i + 1) + ": " + qs.get(i).getQuestionText(), null, null);
            }
        }

        JButton disputeAction = AppWidgets.createActionButton("Dispute", ButtonVariant.DANGER_OUTLINE, null);
        disputeAction.addActionListener(e -> openDisputeDialog());

        JButton claimAction = AppWidgets.createActionButton("Submit Claim", ButtonVariant.PRIMARY, UIUtils::renderCheckCircleIcon);
        claimAction.addActionListener(e -> openClaimDialog());

        inspectorPanel.setActions(disputeAction, claimAction);
        inspectorPanel.finishDetail();
    }

    // UC2: Report Lost Item Dialog
    private void openReportDialog() {
        if (!SessionContext.isLoggedIn()) {
            JOptionPane.showMessageDialog(this, "Please sign in to report a lost item.", "Authentication Required", JOptionPane.WARNING_MESSAGE);
            return;
        }

        JDialog dlg = AppWidgets.createModalDialog(
                parentFrame,
                "Report Lost Item",
                "Provide detailed characteristics so verified finders can match your item accurately.",
                600, 680
        );

        JPanel form = new JPanel(new GridBagLayout());
        form.setBackground(UIUtils.bgCanvas());
        form.setBorder(new EmptyBorder(16, 22, 16, 22));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.insets = new Insets(4, 2, 4, 2);
        gbc.weightx = 1.0;

        ModernTextField titleF = new ModernTextField("e.g., Silver MacBook Pro 14-inch", UIUtils::renderTagIcon);
        JComboBox<Category> catCombo = new JComboBox<>();
        for (Category c : catalogRepo.findAllCategories()) catCombo.addItem(c);
        AppWidgets.styleComboBox(catCombo);

        JTextArea descA = new JTextArea(3, 20);
        AppWidgets.styleTextArea(descA);
        JScrollPane descScroll = AppWidgets.styleScrollPane(new JScrollPane(descA), true);
        descScroll.setPreferredSize(new Dimension(200, 82));

        ModernTextField marksF = new ModernTextField("Serial number, sticker, scratch (kept private)", UIUtils::renderShieldIcon);
        ModernTextField locF = new ModernTextField("Building, lab, or campus area", UIUtils::renderLocationPinIcon);

        JLabel photoStatusLbl = new JLabel("No photos selected");
        photoStatusLbl.setFont(UIUtils.FONT_SMALL);
        photoStatusLbl.setForeground(UIUtils.textSecondary());
        List<File> selectedPhotos = new ArrayList<>();
        JButton choosePhotoBtn = AppWidgets.createActionButton("Select Photos (Max 5)", ButtonVariant.SECONDARY, null);
        choosePhotoBtn.addActionListener(e -> {
            JFileChooser chooser = new JFileChooser();
            chooser.setMultiSelectionEnabled(true);
            if (chooser.showOpenDialog(dlg) == JFileChooser.APPROVE_OPTION) {
                selectedPhotos.clear();
                for (File f : chooser.getSelectedFiles()) {
                    if (selectedPhotos.size() < 5) selectedPhotos.add(f);
                }
                photoStatusLbl.setText(selectedPhotos.size() + " photo(s) attached.");
            }
        });

        ModernTextField q1 = new ModernTextField("Optional question 1 for finder", null);
        ModernTextField q2 = new ModernTextField("Optional question 2 for finder", null);

        gbc.gridx = 0; gbc.gridy = 0; form.add(AppWidgets.createFormLabel("Item Title *"), gbc);
        gbc.gridy = 1; form.add(titleF, gbc);

        gbc.gridy = 2; form.add(AppWidgets.createFormLabel("Category *"), gbc);
        gbc.gridy = 3; form.add(catCombo, gbc);

        gbc.gridy = 4; form.add(AppWidgets.createFormLabel("Detailed Description *"), gbc);
        gbc.gridy = 5; form.add(descScroll, gbc);

        gbc.gridy = 6; form.add(AppWidgets.createFormLabel("Distinguishing Marks / Serial Number (Private Aid)"), gbc);
        gbc.gridy = 7; form.add(marksF, gbc);

        gbc.gridy = 8; form.add(AppWidgets.createFormLabel("Location Lost *"), gbc);
        gbc.gridy = 9; form.add(locF, gbc);

        gbc.gridy = 10; form.add(AppWidgets.createFormLabel("Attach Reference Photos"), gbc);
        gbc.gridy = 11;
        JPanel photoRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        photoRow.setOpaque(false);
        photoRow.add(choosePhotoBtn);
        photoRow.add(photoStatusLbl);
        form.add(photoRow, gbc);

        gbc.gridy = 12; form.add(AppWidgets.createFormLabel("Custom Verification Question 1 (Finder must answer)"), gbc);
        gbc.gridy = 13; form.add(q1, gbc);

        gbc.gridy = 14; form.add(AppWidgets.createFormLabel("Custom Verification Question 2"), gbc);
        gbc.gridy = 15; form.add(q2, gbc);

        JScrollPane formScroll = AppWidgets.styleScrollPane(new JScrollPane(form), false);
        AppWidgets.refreshScrollPaneTheme(formScroll, UIUtils.bgCanvas());
        dlg.add(formScroll, BorderLayout.CENTER);

        JButton cancelBtn = AppWidgets.createActionButton("Cancel", ButtonVariant.SECONDARY, null);
        cancelBtn.addActionListener(e -> dlg.dispose());

        JButton submitBtn = AppWidgets.createActionButton("Submit Report", ButtonVariant.PRIMARY, UIUtils::renderCheckCircleIcon);
        submitBtn.addActionListener(e -> {
            Category c = (Category) catCombo.getSelectedItem();
            List<String> qs = new ArrayList<>();
            if (!q1.getText().trim().isEmpty()) qs.add(q1.getText().trim());
            if (!q2.getText().trim().isEmpty()) qs.add(q2.getText().trim());

            try {
                Map<String, Object> res = itemCtrl.submitLostItemReport(
                        titleF.getText().trim(),
                        c != null ? c.getId() : 1,
                        c != null ? c.getName() : "General",
                        descA.getText().trim(),
                        marksF.getText().trim(),
                        LocalDateTime.now(),
                        locF.getText().trim(),
                        selectedPhotos,
                        qs
                );
                JOptionPane.showMessageDialog(dlg, res.get("message"), "Report Submitted", JOptionPane.INFORMATION_MESSAGE);
                dlg.dispose();
                refreshItems();
                if (onActivity != null) onActivity.run();
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(dlg, ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
            }
        });

        dlg.add(AppWidgets.createDialogFooter(cancelBtn, submitBtn), BorderLayout.SOUTH);
        dlg.setVisible(true);
    }

    // UC4: Submit Possession Claim Dialog
    private void openClaimDialog() {
        int sel = itemTable.getSelectedRow();
        if (sel < 0) {
            JOptionPane.showMessageDialog(this, "Please select an item from the table first.", "Select Item", JOptionPane.WARNING_MESSAGE);
            return;
        }
        if (!SessionContext.isLoggedIn()) {
            JOptionPane.showMessageDialog(this, "Please sign in to submit a claim.", "Authentication Required", JOptionPane.WARNING_MESSAGE);
            return;
        }

        LostItem item = itemCtrl.selectSubmission(currentList.get(sel).getReferenceId());
        if (item == null) item = currentList.get(sel);

        JDialog dlg = AppWidgets.createModalDialog(
                parentFrame,
                "Submit Claim — " + item.getReferenceId(),
                "Complete verification answers and attach possession evidence for moderator review.",
                620, 680
        );

        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setBackground(UIUtils.bgCanvas());
        p.setBorder(new EmptyBorder(16, 22, 16, 22));

        JPanel infoBox = AppWidgets.createSurfaceCard();
        infoBox.setLayout(new BoxLayout(infoBox, BoxLayout.Y_AXIS));
        infoBox.setAlignmentX(Component.LEFT_ALIGNMENT);
        infoBox.setMaximumSize(new Dimension(Integer.MAX_VALUE, 130));

        JPanel titleLine = new JPanel(new BorderLayout(8, 0));
        titleLine.setOpaque(false);
        JLabel itemTitleLbl = new JLabel(item.getTitle());
        itemTitleLbl.setFont(new Font("Georgia", Font.BOLD, 16));
        itemTitleLbl.setForeground(UIUtils.textPrimary());
        titleLine.add(itemTitleLbl, BorderLayout.WEST);
        titleLine.add(UIUtils.getStatusBadge(item.getStatus().name()), BorderLayout.EAST);
        infoBox.add(titleLine);
        infoBox.add(Box.createVerticalStrut(6));

        JLabel metaLbl = new JLabel("Category: " + item.getCategoryName() + "   |   Location: " + item.getLocation() + "   |   Owner: " + item.getOwnerName());
        metaLbl.setFont(UIUtils.FONT_SMALL);
        metaLbl.setForeground(UIUtils.textSecondary());
        infoBox.add(metaLbl);
        infoBox.add(Box.createVerticalStrut(4));

        JLabel descLbl = new JLabel("<html><div style='width:515px;'>" + AppWidgets.escapeHtml(item.getDescription()) + "</div></html>");
        descLbl.setFont(UIUtils.FONT_REGULAR);
        descLbl.setForeground(UIUtils.textPrimary());
        infoBox.add(descLbl);

        p.add(infoBox);
        p.add(Box.createVerticalStrut(14));

        JLabel locLbl = AppWidgets.createFormLabel("Where did you find this item? *");
        locLbl.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(locLbl);
        p.add(Box.createVerticalStrut(5));
        ModernTextField foundLocF = new ModernTextField("Exact pickup spot or building", UIUtils::renderLocationPinIcon);
        foundLocF.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        foundLocF.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(foundLocF);
        p.add(Box.createVerticalStrut(10));

        JLabel condLbl = AppWidgets.createFormLabel("Current Condition of Item *");
        condLbl.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(condLbl);
        p.add(Box.createVerticalStrut(5));
        JComboBox<String> condCombo = new JComboBox<>(new String[]{"Excellent (Like New)", "Good (Working)", "Fair (Scratched)", "Damaged"});
        AppWidgets.styleComboBox(condCombo);
        condCombo.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        condCombo.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(condCombo);
        p.add(Box.createVerticalStrut(14));

        JLabel vqHeader = new JLabel("Ownership Verification Questions (Set by Owner)");
        vqHeader.setFont(new Font("Segoe UI", Font.BOLD, 13));
        vqHeader.setForeground(UIUtils.textAccent());
        vqHeader.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(vqHeader);
        p.add(Box.createVerticalStrut(4));
        p.add(AppWidgets.createGoldDivider());
        p.add(Box.createVerticalStrut(10));

        List<VerificationQuestion> questions = item.getVerificationQuestions();
        Map<VerificationQuestion, ModernTextField> answerFields = new LinkedHashMap<>();

        if (questions.isEmpty()) {
            JLabel noneLbl = new JLabel("No specific questions set. Please attach proof photos below.");
            noneLbl.setFont(UIUtils.FONT_SMALL);
            noneLbl.setForeground(UIUtils.textSecondary());
            noneLbl.setAlignmentX(Component.LEFT_ALIGNMENT);
            p.add(noneLbl);
        } else {
            for (VerificationQuestion q : questions) {
                JLabel ql = AppWidgets.createFormLabel(q.getQuestionText());
                ql.setAlignmentX(Component.LEFT_ALIGNMENT);
                p.add(ql);
                p.add(Box.createVerticalStrut(4));
                ModernTextField ansF = new ModernTextField("Your answer...", null);
                ansF.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
                ansF.setAlignmentX(Component.LEFT_ALIGNMENT);
                p.add(ansF);
                p.add(Box.createVerticalStrut(8));
                answerFields.put(q, ansF);
            }
        }
        p.add(Box.createVerticalStrut(10));

        JLabel proofLbl = AppWidgets.createFormLabel("Attach Proof Photos of Item in Your Possession");
        proofLbl.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(proofLbl);
        p.add(Box.createVerticalStrut(6));

        List<File> proofFiles = new ArrayList<>();
        JLabel proofCountLbl = new JLabel("0 photos attached");
        proofCountLbl.setFont(UIUtils.FONT_SMALL);
        proofCountLbl.setForeground(UIUtils.textSecondary());
        JButton attachProofBtn = AppWidgets.createActionButton("Select Proof Photos", ButtonVariant.SECONDARY, null);
        attachProofBtn.addActionListener(e -> {
            JFileChooser chooser = new JFileChooser();
            chooser.setMultiSelectionEnabled(true);
            if (chooser.showOpenDialog(dlg) == JFileChooser.APPROVE_OPTION) {
                proofFiles.clear();
                for (File f : chooser.getSelectedFiles()) {
                    if (proofFiles.size() < 5) proofFiles.add(f);
                }
                proofCountLbl.setText(proofFiles.size() + " proof photo(s) selected.");
            }
        });

        JPanel proofRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        proofRow.setOpaque(false);
        proofRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        proofRow.add(attachProofBtn);
        proofRow.add(proofCountLbl);
        p.add(proofRow);

        JScrollPane claimScroll = AppWidgets.styleScrollPane(new JScrollPane(p), false);
        AppWidgets.refreshScrollPaneTheme(claimScroll, UIUtils.bgCanvas());
        dlg.add(claimScroll, BorderLayout.CENTER);

        JButton cancelBtn = AppWidgets.createActionButton("Cancel", ButtonVariant.SECONDARY, null);
        cancelBtn.addActionListener(e -> dlg.dispose());

        JButton submitClaimBtn = AppWidgets.createActionButton("Submit Possession Claim", ButtonVariant.PRIMARY, UIUtils::renderCheckCircleIcon);
        final LostItem finalItem = item;
        submitClaimBtn.addActionListener(e -> {
            Map<VerificationQuestion, String> ansMap = new LinkedHashMap<>();
            for (Map.Entry<VerificationQuestion, ModernTextField> entry : answerFields.entrySet()) {
                ansMap.put(entry.getKey(), entry.getValue().getText().trim());
            }

            try {
                Map<String, Object> res = claimCtrl.submitPossessionClaim(
                        finalItem.getReferenceId(),
                        foundLocF.getText().trim(),
                        LocalDateTime.now(),
                        (String) condCombo.getSelectedItem(),
                        ansMap,
                        proofFiles
                );
                JOptionPane.showMessageDialog(dlg, res.get("message"), "Claim Submitted", JOptionPane.INFORMATION_MESSAGE);
                dlg.dispose();
                refreshItems();
                if (onActivity != null) onActivity.run();
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(dlg, ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
            }
        });

        dlg.add(AppWidgets.createDialogFooter(cancelBtn, submitClaimBtn), BorderLayout.SOUTH);
        dlg.setVisible(true);
    }

    // UC6: Confirm Return & Rate Finder Dialog
    private void openMyItemsDialog() {
        if (!SessionContext.isLoggedIn()) {
            JOptionPane.showMessageDialog(this, "Please sign in to view your listings.", "Authentication Required", JOptionPane.WARNING_MESSAGE);
            return;
        }

        JDialog dlg = AppWidgets.createModalDialog(
                parentFrame,
                "My Listings & Completed Returns",
                "Track your reported lost items and confirm handovers once your belongings are recovered.",
                720, 500
        );

        List<LostItem> myList = itemCtrl.getMyListings();
        String[] cols = {"Ref ID", "Title", "Date Lost", "Status"};
        DefaultTableModel m = new DefaultTableModel(cols, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        for (LostItem item : myList) {
            m.addRow(new Object[]{
                    item.getReferenceId(),
                    item.getTitle(),
                    item.getDateLost() != null ? item.getDateLost().toLocalDate().toString() : "Unknown",
                    item.getStatus().name()
            });
        }
        JTable table = new JTable(m);
        AppWidgets.styleModernTable(table);
        table.getColumnModel().getColumn(3).setCellRenderer(AppWidgets.statusBadgeRenderer());

        JPanel bodyWrap = new JPanel(new BorderLayout());
        bodyWrap.setBackground(UIUtils.bgCanvas());
        bodyWrap.setBorder(new EmptyBorder(14, 18, 14, 18));
        JPanel card = AppWidgets.createSurfaceCard();
        card.setLayout(new BorderLayout());
        card.setBorder(new EmptyBorder(8, 10, 8, 10));
        JScrollPane myItemsScroll = AppWidgets.styleScrollPane(new JScrollPane(table), false);
        AppWidgets.refreshScrollPaneTheme(myItemsScroll, UIUtils.bgSurface());
        card.add(myItemsScroll, BorderLayout.CENTER);
        bodyWrap.add(card, BorderLayout.CENTER);
        dlg.add(bodyWrap, BorderLayout.CENTER);

        JButton closeBtn = AppWidgets.createActionButton("Close", ButtonVariant.SECONDARY, null);
        closeBtn.addActionListener(e -> dlg.dispose());

        JButton confirmReturnBtn = AppWidgets.createActionButton("Confirm Return & Rate Finder", ButtonVariant.PRIMARY, UIUtils::renderCheckCircleIcon);
        confirmReturnBtn.addActionListener(e -> {
            int sel = table.getSelectedRow();
            if (sel < 0) {
                JOptionPane.showMessageDialog(dlg, "Please select an item first.", "Select Item", JOptionPane.WARNING_MESSAGE);
                return;
            }
            LostItem item = myList.get(sel);
            Integer rating = showRatingPickerDialog(dlg, item.getTitle());
            if (rating != null) {
                try {
                    Map<String, Object> res = itemCtrl.confirmReturn(item.getReferenceId(), rating, 0);
                    JOptionPane.showMessageDialog(dlg, res.get("message"), "Return Confirmed", JOptionPane.INFORMATION_MESSAGE);
                    dlg.dispose();
                    refreshItems();
                    if (onActivity != null) onActivity.run();
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(dlg, ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
                }
            }
        });

        dlg.add(AppWidgets.createDialogFooter(closeBtn, confirmReturnBtn), BorderLayout.SOUTH);
        dlg.setVisible(true);
    }

    private Integer showRatingPickerDialog(JDialog ownerDlg, String itemTitle) {
        JDialog dlg = AppWidgets.createModalDialog(
                parentFrame,
                "Confirm Return & Rate Finder",
                "Item: " + itemTitle,
                440, 265
        );
        dlg.setLocationRelativeTo(ownerDlg);
        final Integer[] chosen = {null};

        JPanel body = new JPanel();
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        body.setBackground(UIUtils.bgCanvas());
        body.setBorder(new EmptyBorder(18, 22, 16, 22));

        JLabel lbl = AppWidgets.createFormLabel("Rate the finder's honesty & cooperation (1 to 5):");
        lbl.setAlignmentX(Component.LEFT_ALIGNMENT);
        body.add(lbl);
        body.add(Box.createVerticalStrut(10));

        JComboBox<Integer> ratingCombo = new JComboBox<>(new Integer[]{5, 4, 3, 2, 1});
        AppWidgets.styleComboBox(ratingCombo);
        ratingCombo.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        ratingCombo.setAlignmentX(Component.LEFT_ALIGNMENT);
        body.add(ratingCombo);

        dlg.add(body, BorderLayout.CENTER);

        JButton cancelBtn = AppWidgets.createActionButton("Cancel", ButtonVariant.SECONDARY, null);
        cancelBtn.addActionListener(e -> dlg.dispose());
        JButton confirmBtn = AppWidgets.createActionButton("Confirm Handover", ButtonVariant.SUCCESS, UIUtils::renderCheckCircleIcon);
        confirmBtn.addActionListener(e -> {
            chosen[0] = (Integer) ratingCombo.getSelectedItem();
            dlg.dispose();
        });
        dlg.add(AppWidgets.createDialogFooter(cancelBtn, confirmBtn), BorderLayout.SOUTH);
        dlg.setVisible(true);
        return chosen[0];
    }

    // UC7: Report Dispute Dialog
    private void openDisputeDialog() {
        if (!SessionContext.isLoggedIn()) {
            JOptionPane.showMessageDialog(this, "Please sign in to file a dispute.", "Authentication Required", JOptionPane.WARNING_MESSAGE);
            return;
        }

        JDialog dlg = AppWidgets.createModalDialog(
                parentFrame,
                "File Return Dispute",
                "Report a contested claim or inaccurate verification details to moderation.",
                480, 360
        );

        JPanel body = new JPanel();
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        body.setBackground(UIUtils.bgCanvas());
        body.setBorder(new EmptyBorder(18, 22, 16, 22));

        JLabel cidLbl = AppWidgets.createFormLabel("Claim ID *");
        cidLbl.setAlignmentX(Component.LEFT_ALIGNMENT);
        body.add(cidLbl);
        body.add(Box.createVerticalStrut(5));

        ModernTextField claimIdF = new ModernTextField("Numeric Claim ID (e.g., 1)", UIUtils::renderTagIcon);
        claimIdF.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        claimIdF.setAlignmentX(Component.LEFT_ALIGNMENT);
        body.add(claimIdF);
        body.add(Box.createVerticalStrut(12));

        JLabel descLbl = AppWidgets.createFormLabel("Dispute Statement *");
        descLbl.setAlignmentX(Component.LEFT_ALIGNMENT);
        body.add(descLbl);
        body.add(Box.createVerticalStrut(5));

        JTextArea descA = new JTextArea(4, 24);
        AppWidgets.styleTextArea(descA);
        JScrollPane sp = AppWidgets.styleScrollPane(new JScrollPane(descA), true);
        sp.setAlignmentX(Component.LEFT_ALIGNMENT);
        body.add(sp);

        dlg.add(body, BorderLayout.CENTER);

        JButton cancelBtn = AppWidgets.createActionButton("Cancel", ButtonVariant.SECONDARY, null);
        cancelBtn.addActionListener(e -> dlg.dispose());
        JButton submitBtn = AppWidgets.createActionButton("Submit Dispute", ButtonVariant.DANGER, UIUtils::renderAlertIcon);
        submitBtn.addActionListener(e -> {
            String rawId = claimIdF.getText().trim();
            String desc = descA.getText().trim();
            if (rawId.isEmpty() || desc.isEmpty()) {
                JOptionPane.showMessageDialog(dlg, "Both Claim ID and Dispute Statement are required.", "Missing Information", JOptionPane.WARNING_MESSAGE);
                return;
            }
            try {
                int claimId = Integer.parseInt(rawId);
                Map<String, Object> res = claimCtrl.reportDispute(claimId, desc);
                JOptionPane.showMessageDialog(dlg, res.get("message"), "Dispute Filed", JOptionPane.INFORMATION_MESSAGE);
                dlg.dispose();
                refreshItems();
                if (onActivity != null) onActivity.run();
            } catch (NumberFormatException ex) {
                JOptionPane.showMessageDialog(dlg, "Please enter a valid numeric Claim ID.", "Invalid Input", JOptionPane.ERROR_MESSAGE);
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(dlg, ex.getMessage(), "Dispute Error", JOptionPane.ERROR_MESSAGE);
            }
        });

        dlg.add(AppWidgets.createDialogFooter(cancelBtn, submitBtn), BorderLayout.SOUTH);
        dlg.setVisible(true);
    }
}
