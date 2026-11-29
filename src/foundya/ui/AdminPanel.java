package foundya.ui;

import foundya.controller.AccountController;
import foundya.controller.ClaimController;
import foundya.controller.InvestigationController;
import foundya.controller.LostItemController;
import foundya.model.*;
import foundya.repository.UserRepository;
import foundya.service.AuditLogger;
import foundya.service.SessionContext;
import foundya.service.SimplePasswordHasher;
import foundya.service.SystemNotifier;
import foundya.ui.AppWidgets.*;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.datatransfer.StringSelection;
import java.awt.geom.RoundRectangle2D;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Administrator Command Center with sleek horizontal pill sub-navigation,
 * KPI strip, progressive detail tables, and contextual right-side inspectors.
 */
@SuppressWarnings("serial")
public class AdminPanel extends JPanel {
    public static final String SUB_ITEMS = "ITEMS";
    public static final String SUB_CLAIMS = "CLAIMS";
    public static final String SUB_DISPUTES = "DISPUTES";
    public static final String SUB_AUDIT = "AUDIT";
    public static final String SUB_USERS = "USERS";

    private final LostItemController itemCtrl;
    private final ClaimController claimCtrl;
    private final InvestigationController investigationCtrl;
    private final AccountController accountCtrl;
    private final Frame parentFrame;
    private final Runnable onDataChanged;

    private DetailLevel currentDetailLevel = DetailLevel.COMPACT;
    private String activeSubTab = SUB_ITEMS;

    // Top responsive containers & KPIs
    private JPanel statsRow;
    private JLabel kpiItemsVal;
    private JLabel kpiClaimsVal;
    private JLabel kpiDisputesVal;
    private JLabel kpiUsersVal;

    // Sub-nav pills
    private JButton pillItemsBtn;
    private JButton pillClaimsBtn;
    private JButton pillDisputesBtn;
    private JButton pillAuditBtn;
    private JButton pillUsersBtn;
    private ActionButton refreshAllBtn;
    private int badgeItemsCount = 0;
    private int badgeClaimsCount = 0;
    private int badgeDisputesCount = 0;

    private CardLayout deckLayout;
    private JPanel deckPanel;

    // Tab 1: Pending Items
    private JTable pendingItemsTable;
    private DefaultTableModel pendingItemsModel;
    private ResponsiveTableHelper pendingItemsHelper;
    private InspectorShell itemsInspector;
    private List<LostItem> allPendingItemsList = new ArrayList<>();
    private List<LostItem> pendingItemsList = new ArrayList<>();
    private ModernTextField itemsSearchField;
    private ActionButton itemsSearchBtn;
    private ActionButton itemsResetBtn;

    // Tab 2: Pending Claims
    private JTable pendingClaimsTable;
    private DefaultTableModel pendingClaimsModel;
    private ResponsiveTableHelper pendingClaimsHelper;
    private InspectorShell claimsInspector;
    private List<Claim> allPendingClaimsList = new ArrayList<>();
    private List<Claim> pendingClaimsList = new ArrayList<>();
    private ModernTextField claimsSearchField;
    private ActionButton claimsSearchBtn;
    private ActionButton claimsResetBtn;

    // Tab 3: Disputes
    private JTable disputesTable;
    private DefaultTableModel disputesModel;
    private ResponsiveTableHelper disputesHelper;
    private InspectorShell disputesInspector;
    private List<Dispute> allDisputesList = new ArrayList<>();
    private List<Dispute> disputesList = new ArrayList<>();
    private ModernTextField disputesSearchField;
    private ActionButton disputesSearchBtn;
    private ActionButton disputesResetBtn;

    // Tab 4: Audit Logs
    private JTable auditTable;
    private DefaultTableModel auditModel;
    private ResponsiveTableHelper auditHelper;
    private InspectorShell auditInspector;
    private List<AuditLogEntry> auditList = new ArrayList<>();
    private ActionButton auditSearchBtn;
    private ActionButton auditResetBtn;

    // Tab 5: Users
    private JTable usersTable;
    private DefaultTableModel usersModel;
    private ResponsiveTableHelper usersHelper;
    private InspectorShell usersInspector;
    private List<User> allUsersList = new ArrayList<>();
    private List<User> usersList = new ArrayList<>();
    private final Map<Integer, Integer> userFlagCountCache = new HashMap<>();
    private ModernTextField usersSearchField;
    private JPanel usersFiltersWrap;
    private JComboBox<String> usersRoleCombo;
    private JComboBox<String> usersStatusCombo;
    private ActionButton usersSearchBtn;
    private ActionButton usersResetBtn;
    private JButton promoteBtn;
    private JButton demoteBtn;
    private JButton suspendBtn;
    private JButton activateBtn;
    private JButton resetPasswordBtn;

    public AdminPanel(Frame parent, LostItemController itemCtrl, ClaimController claimCtrl,
                      InvestigationController investigationCtrl, AccountController accountCtrl) {
        this(parent, itemCtrl, claimCtrl, investigationCtrl, accountCtrl, null);
    }

    public AdminPanel(Frame parent, LostItemController itemCtrl, ClaimController claimCtrl,
                      InvestigationController investigationCtrl, AccountController accountCtrl,
                      Runnable onDataChanged) {
        this.parentFrame = parent;
        this.itemCtrl = itemCtrl;
        this.claimCtrl = claimCtrl;
        this.investigationCtrl = investigationCtrl;
        this.accountCtrl = accountCtrl;
        this.onDataChanged = onDataChanged;

        setLayout(new BorderLayout(14, 14));
        setBackground(UIUtils.bgCanvas());
        setBorder(new EmptyBorder(16, 20, 14, 20));

        initUI();
        applyDetailLevel(DetailLevel.COMPACT);
    }

    private void initUI() {
        JPanel topContainer = new JPanel();
        topContainer.setLayout(new BoxLayout(topContainer, BoxLayout.Y_AXIS));
        topContainer.setOpaque(false);

        // 1. Admin KPI Summary Strip (MEDIUM & FULL)
        statsRow = new JPanel(new GridLayout(1, 4, 14, 0));
        statsRow.setOpaque(false);
        statsRow.setBorder(new EmptyBorder(0, 0, 12, 0));

        kpiItemsVal = new JLabel("0");
        kpiClaimsVal = new JLabel("0");
        kpiDisputesVal = new JLabel("0");
        kpiUsersVal = new JLabel("0");

        statsRow.add(AppWidgets.createMetricCard("Pending Items", kpiItemsVal, UIUtils.YELLOW_TEXT, UIUtils::renderDocumentIcon));
        statsRow.add(AppWidgets.createMetricCard("Pending Claims", kpiClaimsVal, UIUtils.PURPLE_TEXT, UIUtils::renderCheckCircleIcon));
        statsRow.add(AppWidgets.createMetricCard("Open Disputes", kpiDisputesVal, UIUtils.RED_TEXT, UIUtils::renderAlertIcon));
        statsRow.add(AppWidgets.createMetricCard("Total Accounts", kpiUsersVal, UIUtils.SECONDARY_NAVY, UIUtils::renderUserIcon));
        topContainer.add(statsRow);

        // 2. Horizontal Sub-Navigation Pill Bar
        JPanel subNavCard = AppWidgets.createSurfaceCard();
        subNavCard.setLayout(new BorderLayout(12, 4));
        subNavCard.setBorder(new EmptyBorder(8, 12, 8, 12));

        JPanel pillRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        pillRow.setOpaque(false);

        pillItemsBtn = createSubNavPill("Lost Items", SUB_ITEMS, UIUtils::renderSearchIcon);
        pillClaimsBtn = createSubNavPill("Claims", SUB_CLAIMS, UIUtils::renderCheckCircleIcon);
        pillDisputesBtn = createSubNavPill("Disputes", SUB_DISPUTES, UIUtils::renderAlertIcon);
        pillAuditBtn = createSubNavPill("Audit & Security", SUB_AUDIT, UIUtils::renderShieldIcon);
        pillUsersBtn = createSubNavPill("User Accounts", SUB_USERS, UIUtils::renderUserIcon);

        pillRow.add(pillItemsBtn);
        pillRow.add(pillClaimsBtn);
        pillRow.add(pillDisputesBtn);
        pillRow.add(pillAuditBtn);
        pillRow.add(pillUsersBtn);

        refreshAllBtn = AppWidgets.createActionButton("Refresh All", ButtonVariant.SECONDARY, UIUtils::renderRefreshIcon);
        refreshAllBtn.addActionListener(e -> refreshAll());

        subNavCard.add(pillRow, BorderLayout.CENTER);
        subNavCard.add(refreshAllBtn, BorderLayout.EAST);
        topContainer.add(subNavCard);
        add(topContainer, BorderLayout.NORTH);

        // 3. Sub-module Deck
        deckLayout = new CardLayout();
        deckPanel = new JPanel(deckLayout);
        deckPanel.setOpaque(false);

        deckPanel.add(createVerifyItemsTab(), SUB_ITEMS);
        deckPanel.add(createVerifyClaimsTab(), SUB_CLAIMS);
        deckPanel.add(createDisputesTab(), SUB_DISPUTES);
        deckPanel.add(createAuditTab(), SUB_AUDIT);
        deckPanel.add(createManageUsersTab(), SUB_USERS);

        add(deckPanel, BorderLayout.CENTER);
    }

    private JButton createSubNavPill(String baseLabel, String key, UIUtils.IconPainter iconPainter) {
        JButton btn = new JButton(baseLabel) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);

                int w = getWidth(), h = getHeight();
                boolean active = key.equals(activeSubTab);
                boolean hover = getModel().isRollover();
                boolean compact = (currentDetailLevel == DetailLevel.COMPACT);

                if (active) {
                    g2.setPaint(new GradientPaint(0, 0, UIUtils.SECONDARY_NAVY, 0, h, UIUtils.DEEP_NAVY));
                    g2.fill(new RoundRectangle2D.Double(0.5, 0.5, w - 1.0, h - 1.0, h, h));
                    g2.setStroke(new BasicStroke(1.2f));
                    g2.setColor(UIUtils.CHAMPAGNE_GOLD);
                    g2.draw(new RoundRectangle2D.Double(0.75, 0.75, w - 1.5, h - 1.5, h, h));
                } else if (hover) {
                    g2.setColor(UIUtils.bgPillHover());
                    g2.fill(new RoundRectangle2D.Double(0.5, 0.5, w - 1.0, h - 1.0, h, h));
                }

                Color fg = active ? Color.WHITE : UIUtils.textPrimary();
                Color iconCol = active ? UIUtils.CHAMPAGNE_GOLD : UIUtils.textAccent();
                int count = countForKey(key);
                String countText = count > 0 ? String.valueOf(count) : null;

                g2.setFont(getFont());
                FontMetrics fm = g2.getFontMetrics();
                int iconSize = 15, gap = 6;
                int labelW = compact ? 0 : fm.stringWidth(baseLabel);
                int badgeW = countText != null ? Math.max(18, fm.stringWidth(countText) + 10) : 0;
                int total = iconSize + (compact ? 0 : gap + labelW) + (badgeW > 0 ? (compact ? 5 : 6) + badgeW : 0);
                int sx = (w - total) / 2;

                iconPainter.paint(g2, sx, (h - iconSize) / 2, iconSize, iconCol);
                sx += iconSize;
                if (!compact) {
                    sx += gap;
                    g2.setColor(fg);
                    g2.drawString(baseLabel, sx, (h - fm.getHeight()) / 2 + fm.getAscent());
                    sx += labelW;
                }

                if (countText != null) {
                    sx += (compact ? 5 : 6);
                    int bh = 18;
                    int by = (h - bh) / 2;
                    g2.setColor(active ? UIUtils.CHAMPAGNE_GOLD : UIUtils.badgeYellowBg());
                    g2.fill(new RoundRectangle2D.Double(sx, by, badgeW, bh, bh, bh));
                    g2.setFont(new Font("Segoe UI", Font.BOLD, 10));
                    FontMetrics bfm = g2.getFontMetrics();
                    g2.setColor(active ? UIUtils.DEEP_NAVY : UIUtils.badgeYellowText());
                    g2.drawString(countText, sx + (badgeW - bfm.stringWidth(countText)) / 2, by + (bh - bfm.getHeight()) / 2 + bfm.getAscent());
                }
                g2.dispose();
            }

            @Override
            public Dimension getPreferredSize() {
                boolean compact = (currentDetailLevel == DetailLevel.COMPACT);
                FontMetrics fm = getFontMetrics(getFont());
                int count = countForKey(key);
                if (compact) {
                    int w = count > 0 ? 64 : 42;
                    return new Dimension(w, 34);
                }
                int extra = count > 0 ? 52 : 34;
                return new Dimension(fm.stringWidth(baseLabel) + extra + 12, 34);
            }
        };
        btn.setToolTipText(baseLabel);
        btn.setFont(new Font("Segoe UI", Font.BOLD, 12));
        btn.setContentAreaFilled(false);
        btn.setBorderPainted(false);
        btn.setFocusPainted(false);
        btn.setOpaque(false);
        btn.setCursor(new Cursor(Cursor.HAND_CURSOR));
        btn.addActionListener(e -> switchSubTab(key));
        return btn;
    }

    private int countForKey(String key) {
        if (SUB_ITEMS.equals(key)) return badgeItemsCount;
        if (SUB_CLAIMS.equals(key)) return badgeClaimsCount;
        if (SUB_DISPUTES.equals(key)) return badgeDisputesCount;
        return 0;
    }

    public void switchSubTab(String key) {
        this.activeSubTab = key;
        deckLayout.show(deckPanel, key);
        pillItemsBtn.repaint();
        pillClaimsBtn.repaint();
        pillDisputesBtn.repaint();
        pillAuditBtn.repaint();
        pillUsersBtn.repaint();
        if (currentDetailLevel == DetailLevel.FULL) {
            updateActiveInspector();
        }
    }

    public String getActiveSubTab() {
        return activeSubTab;
    }

    public void applyDetailLevel(DetailLevel level) {
        if (level == null) return;
        this.currentDetailLevel = level;
        boolean compact = (level == DetailLevel.COMPACT);
        boolean showMedium = !compact;
        boolean showFull = (level == DetailLevel.FULL);

        refreshAllBtn.setIconOnly(compact);
        if (itemsSearchBtn != null) itemsSearchBtn.setIconOnly(compact);
        if (itemsResetBtn != null) itemsResetBtn.setVisible(showMedium);
        if (claimsSearchBtn != null) claimsSearchBtn.setIconOnly(compact);
        if (claimsResetBtn != null) claimsResetBtn.setVisible(showMedium);
        if (disputesSearchBtn != null) disputesSearchBtn.setIconOnly(compact);
        if (disputesResetBtn != null) disputesResetBtn.setVisible(showMedium);
        if (auditSearchBtn != null) auditSearchBtn.setIconOnly(compact);
        if (auditResetBtn != null) auditResetBtn.setVisible(showMedium);
        if (usersSearchBtn != null) usersSearchBtn.setIconOnly(compact);
        if (usersResetBtn != null) usersResetBtn.setVisible(showMedium);
        if (usersFiltersWrap != null) usersFiltersWrap.setVisible(showMedium);

        pillItemsBtn.revalidate();
        pillClaimsBtn.revalidate();
        pillDisputesBtn.revalidate();
        pillAuditBtn.revalidate();
        pillUsersBtn.revalidate();
        statsRow.setVisible(showMedium);
        pendingItemsHelper.applyDetailLevel(level);
        pendingClaimsHelper.applyDetailLevel(level);
        disputesHelper.applyDetailLevel(level);
        auditHelper.applyDetailLevel(level);
        usersHelper.applyDetailLevel(level);

        itemsInspector.setVisible(showFull);
        claimsInspector.setVisible(showFull);
        disputesInspector.setVisible(showFull);
        auditInspector.setVisible(showFull);
        usersInspector.setVisible(showFull);

        if (showFull) {
            updateActiveInspector();
        }
        revalidate();
        repaint();
    }

    public int getVisibleColumnCountForActiveTab() {
        switch (activeSubTab) {
            case SUB_CLAIMS: return pendingClaimsTable.getColumnCount();
            case SUB_DISPUTES: return disputesTable.getColumnCount();
            case SUB_AUDIT: return auditTable.getColumnCount();
            case SUB_USERS: return usersTable.getColumnCount();
            case SUB_ITEMS:
            default:
                return pendingItemsTable.getColumnCount();
        }
    }

    public boolean isActiveInspectorVisible() {
        switch (activeSubTab) {
            case SUB_CLAIMS: return claimsInspector.isVisible();
            case SUB_DISPUTES: return disputesInspector.isVisible();
            case SUB_AUDIT: return auditInspector.isVisible();
            case SUB_USERS: return usersInspector.isVisible();
            case SUB_ITEMS:
            default:
                return itemsInspector.isVisible();
        }
    }

    public void applyTheme() {
        setBackground(UIUtils.bgCanvas());
        JTable[] tables = { pendingItemsTable, pendingClaimsTable, disputesTable, auditTable, usersTable };
        for (JTable tbl : tables) {
            if (tbl != null) {
                AppWidgets.applyTableTheme(tbl);
                JScrollPane sp = (JScrollPane) SwingUtilities.getAncestorOfClass(JScrollPane.class, tbl);
                AppWidgets.refreshScrollPaneTheme(sp, UIUtils.bgSurface());
            }
        }
        InspectorShell[] shells = { itemsInspector, claimsInspector, disputesInspector, auditInspector, usersInspector };
        for (InspectorShell shell : shells) {
            if (shell != null) shell.refreshTheme();
        }
        if (usersRoleCombo != null) AppWidgets.applyComboTheme(usersRoleCombo);
        if (usersStatusCombo != null) AppWidgets.applyComboTheme(usersStatusCombo);
        if (currentDetailLevel == DetailLevel.FULL) {
            updateActiveInspector();
        }
        revalidate();
        repaint();
    }

    private static void attachLiveSearch(ModernTextField field, Runnable onFilter) {
        field.addActionListener(e -> onFilter.run());
        field.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { onFilter.run(); }
            @Override public void removeUpdate(DocumentEvent e) { onFilter.run(); }
            @Override public void changedUpdate(DocumentEvent e) { onFilter.run(); }
        });
    }

    private static boolean safeContains(String hay, String lowerNeedle) {
        return hay != null && hay.toLowerCase().contains(lowerNeedle);
    }

    public void setUsersSearchQuery(String query) {
        if (usersSearchField != null) {
            usersSearchField.setText(query != null ? query : "");
            applyUsersFilter();
        }
    }

    public void setUsersRoleFilter(String role) {
        if (usersRoleCombo != null && role != null) {
            usersRoleCombo.setSelectedItem(role);
            applyUsersFilter();
        }
    }

    public void resetUsersFilters() {
        if (usersSearchField != null) usersSearchField.setText("");
        if (usersRoleCombo != null) usersRoleCombo.setSelectedIndex(0);
        if (usersStatusCombo != null) usersStatusCombo.setSelectedIndex(0);
        applyUsersFilter();
    }

    public int getUsersDisplayedCount() {
        return usersModel != null ? usersModel.getRowCount() : 0;
    }

    private void updateActiveInspector() {
        updateItemsInspector();
        updateClaimsInspector();
        updateDisputesInspector();
        updateAuditInspector();
        updateUsersInspector();
    }

    public void refreshAll() {
        if (!SessionContext.isAdmin()) return;
        refreshPendingItems();
        refreshPendingClaims();
        refreshDisputes();
        refreshAuditLogs();
        refreshUsers();
        revalidate();
        repaint();
    }

    private void notifyChanged() {
        if (onDataChanged != null) onDataChanged.run();
    }

    // -------------------------------------------------------------
    // TAB 1: UC3 - Verify Lost Item Submissions
    // -------------------------------------------------------------
    private JPanel createVerifyItemsTab() {
        JPanel p = new JPanel(new BorderLayout(14, 12));
        p.setOpaque(false);

        JPanel filterCard = AppWidgets.createSurfaceCard();
        filterCard.setLayout(new FlowLayout(FlowLayout.LEFT, 8, 2));
        itemsSearchField = new ModernTextField("Search items, ref, or owner...", UIUtils::renderSearchIcon);
        itemsSearchField.setPreferredSize(new Dimension(255, 36));
        attachLiveSearch(itemsSearchField, this::applyPendingItemsFilter);
        itemsSearchBtn = AppWidgets.createActionButton("Filter", ButtonVariant.SECONDARY, UIUtils::renderFilterIcon);
        itemsSearchBtn.addActionListener(e -> applyPendingItemsFilter());
        itemsResetBtn = AppWidgets.createActionButton("Reset", ButtonVariant.SECONDARY, null);
        itemsResetBtn.addActionListener(e -> {
            itemsSearchField.setText("");
            applyPendingItemsFilter();
        });
        filterCard.add(itemsSearchField);
        filterCard.add(itemsSearchBtn);
        filterCard.add(itemsResetBtn);
        p.add(filterCard, BorderLayout.NORTH);

        JPanel centerSplit = new JPanel(new BorderLayout(16, 0));
        centerSplit.setOpaque(false);

        JPanel tableCard = AppWidgets.createSurfaceCard();
        tableCard.setLayout(new BorderLayout());
        tableCard.setBorder(new EmptyBorder(10, 12, 10, 12));

        String[] cols = {"Ref ID", "Title", "Category", "Location", "Owner", "Submitted At"};
        pendingItemsModel = new DefaultTableModel(cols, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        pendingItemsTable = new JTable(pendingItemsModel);
        AppWidgets.styleModernTable(pendingItemsTable);
        pendingItemsHelper = new ResponsiveTableHelper(pendingItemsTable, Arrays.asList(
                new ColumnSpec(0, DetailLevel.COMPACT, 105, 85, 130, null),
                new ColumnSpec(1, DetailLevel.COMPACT, 220, 130, Integer.MAX_VALUE, null),
                new ColumnSpec(2, DetailLevel.COMPACT, 145, 105, 190, null),
                new ColumnSpec(3, DetailLevel.MEDIUM, 145, 100, 195, null),
                new ColumnSpec(4, DetailLevel.MEDIUM, 135, 95, 180, null),
                new ColumnSpec(5, DetailLevel.MEDIUM, 110, 90, 140, null)
        ));
        pendingItemsTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) updateItemsInspector();
        });

        tableCard.add(AppWidgets.styleScrollPane(new JScrollPane(pendingItemsTable), false), BorderLayout.CENTER);
        centerSplit.add(tableCard, BorderLayout.CENTER);

        itemsInspector = new InspectorShell();
        centerSplit.add(itemsInspector, BorderLayout.EAST);
        p.add(centerSplit, BorderLayout.CENTER);

        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        bottom.setOpaque(false);

        JButton refreshBtn = AppWidgets.createActionButton("Refresh", ButtonVariant.SECONDARY, UIUtils::renderRefreshIcon);
        refreshBtn.addActionListener(e -> refreshPendingItems());

        JButton rejectBtn = AppWidgets.createActionButton("Reject Report", ButtonVariant.DANGER, UIUtils::renderAlertIcon);
        rejectBtn.addActionListener(e -> rejectSelectedPendingItem());

        JButton approveBtn = AppWidgets.createActionButton("Approve & Publish Listing", ButtonVariant.SUCCESS, UIUtils::renderCheckCircleIcon);
        approveBtn.addActionListener(e -> approveSelectedPendingItem());

        bottom.add(refreshBtn);
        bottom.add(rejectBtn);
        bottom.add(approveBtn);
        p.add(bottom, BorderLayout.SOUTH);
        return p;
    }

    private void approveSelectedPendingItem() {
        int sel = pendingItemsTable.getSelectedRow();
        if (sel < 0 || sel >= pendingItemsList.size()) {
            JOptionPane.showMessageDialog(this, "Select a pending item first.");
            return;
        }
        LostItem item = pendingItemsList.get(sel);
        try {
            Map<String, Object> res = itemCtrl.approveSubmission(item.getReferenceId());
            JOptionPane.showMessageDialog(this, res.get("message"), "Approved", JOptionPane.INFORMATION_MESSAGE);
            refreshPendingItems();
            refreshAuditLogs();
            notifyChanged();
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void rejectSelectedPendingItem() {
        int sel = pendingItemsTable.getSelectedRow();
        if (sel < 0 || sel >= pendingItemsList.size()) {
            JOptionPane.showMessageDialog(this, "Select a pending item first.");
            return;
        }
        LostItem item = pendingItemsList.get(sel);
        String reason = AppWidgets.showStyledInputDialog(
                this,
                "Reject Lost Item Report",
                "Item: " + item.getReferenceId() + " — " + item.getTitle(),
                "Enter reason for rejection:",
                ""
        );
        if (reason != null && !reason.trim().isEmpty()) {
            try {
                Map<String, Object> res = itemCtrl.rejectSubmission(item.getReferenceId(), reason.trim());
                JOptionPane.showMessageDialog(this, res.get("message"), "Rejected", JOptionPane.INFORMATION_MESSAGE);
                refreshPendingItems();
                refreshAuditLogs();
                notifyChanged();
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void refreshPendingItems() {
        try {
            allPendingItemsList = itemCtrl.getPendingSubmissions();
            badgeItemsCount = allPendingItemsList.size();
            kpiItemsVal.setText(String.valueOf(badgeItemsCount));
            pillItemsBtn.revalidate();
            pillItemsBtn.repaint();
            applyPendingItemsFilter();
        } catch (Exception ignored) {}
    }

    private void applyPendingItemsFilter() {
        String kw = itemsSearchField != null ? itemsSearchField.getText().trim().toLowerCase() : "";
        List<LostItem> filtered = new ArrayList<>();
        for (LostItem item : allPendingItemsList) {
            if (!kw.isEmpty()) {
                boolean match = safeContains(item.getReferenceId(), kw)
                        || safeContains(item.getTitle(), kw)
                        || safeContains(item.getCategoryName(), kw)
                        || safeContains(item.getLocation(), kw)
                        || safeContains(item.getOwnerName(), kw)
                        || safeContains(item.getDescription(), kw);
                if (!match) continue;
            }
            filtered.add(item);
        }
        pendingItemsList = filtered;
        pendingItemsModel.setRowCount(0);
        for (LostItem item : pendingItemsList) {
            pendingItemsModel.addRow(new Object[]{
                    item.getReferenceId(), item.getTitle(), item.getCategoryName(),
                    item.getLocation(), item.getOwnerName(),
                    item.getSubmittedAt() != null ? item.getSubmittedAt().toLocalDate().toString() : "—"
            });
        }
        if (currentDetailLevel == DetailLevel.FULL) updateItemsInspector();
    }

    private void updateItemsInspector() {
        if (currentDetailLevel != DetailLevel.FULL) return;
        int sel = pendingItemsTable.getSelectedRow();
        if (sel < 0 || sel >= pendingItemsList.size()) {
            itemsInspector.showEmpty(
                    "Select a Pending Report",
                    "Inspect item description, private marks, and verification questions before publishing.",
                    UIUtils::renderSearchIcon
            );
            return;
        }
        LostItem brief = pendingItemsList.get(sel);
        LostItem full = itemCtrl.selectSubmission(brief.getReferenceId());
        if (full == null) full = brief;

        itemsInspector.beginDetail(full.getTitle(), full.getReferenceId(), UIUtils.getStatusBadge(full.getStatus().name()));
        itemsInspector.addMetaRow("Category", full.getCategoryName());
        itemsInspector.addMetaRow("Location", full.getLocation());
        itemsInspector.addMetaRow("Owner", full.getOwnerName());
        itemsInspector.addMetaRow("Owner Phone", full.getOwnerPhone());
        itemsInspector.addMetaRow("Submitted", full.getSubmittedAt() != null ? full.getSubmittedAt().toLocalDate().toString() : "—");
        itemsInspector.addMetaRow("Photos Attached", full.getImages().size() + " file(s)");
        itemsInspector.addSectionBox("Description", full.getDescription());

        if (full.getDistinguishingMarks() != null && !full.getDistinguishingMarks().trim().isEmpty()) {
            itemsInspector.addSectionBox("Distinguishing Marks", full.getDistinguishingMarks());
        }
        itemsInspector.addSectionHeader("Verification Questions (" + full.getVerificationQuestions().size() + ")");
        if (full.getVerificationQuestions().isEmpty()) {
            itemsInspector.addSubItemCard("No questions added", null, null);
        } else {
            for (VerificationQuestion q : full.getVerificationQuestions()) {
                itemsInspector.addSubItemCard(q.getQuestionText(), null, null);
            }
        }

        JButton rej = AppWidgets.createActionButton("Reject", ButtonVariant.DANGER_OUTLINE, null);
        rej.addActionListener(e -> rejectSelectedPendingItem());
        JButton app = AppWidgets.createActionButton("Approve", ButtonVariant.SUCCESS, UIUtils::renderCheckCircleIcon);
        app.addActionListener(e -> approveSelectedPendingItem());
        itemsInspector.setActions(rej, app);
        itemsInspector.finishDetail();
    }

    // -------------------------------------------------------------
    // TAB 2: UC5 - Verify Possession Claims
    // -------------------------------------------------------------
    private JPanel createVerifyClaimsTab() {
        JPanel p = new JPanel(new BorderLayout(14, 12));
        p.setOpaque(false);

        JPanel filterCard = AppWidgets.createSurfaceCard();
        filterCard.setLayout(new FlowLayout(FlowLayout.LEFT, 8, 2));
        claimsSearchField = new ModernTextField("Search claims, ref, or finder...", UIUtils::renderSearchIcon);
        claimsSearchField.setPreferredSize(new Dimension(255, 36));
        attachLiveSearch(claimsSearchField, this::applyPendingClaimsFilter);
        claimsSearchBtn = AppWidgets.createActionButton("Filter", ButtonVariant.SECONDARY, UIUtils::renderFilterIcon);
        claimsSearchBtn.addActionListener(e -> applyPendingClaimsFilter());
        claimsResetBtn = AppWidgets.createActionButton("Reset", ButtonVariant.SECONDARY, null);
        claimsResetBtn.addActionListener(e -> {
            claimsSearchField.setText("");
            applyPendingClaimsFilter();
        });
        filterCard.add(claimsSearchField);
        filterCard.add(claimsSearchBtn);
        filterCard.add(claimsResetBtn);
        p.add(filterCard, BorderLayout.NORTH);

        JPanel centerSplit = new JPanel(new BorderLayout(16, 0));
        centerSplit.setOpaque(false);

        JPanel tableCard = AppWidgets.createSurfaceCard();
        tableCard.setLayout(new BorderLayout());
        tableCard.setBorder(new EmptyBorder(10, 12, 10, 12));

        String[] cols = {"Claim ID", "Item Ref", "Finder Name", "Finder Phone", "Found Location", "Condition", "Status"};
        pendingClaimsModel = new DefaultTableModel(cols, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        pendingClaimsTable = new JTable(pendingClaimsModel);
        AppWidgets.styleModernTable(pendingClaimsTable);
        pendingClaimsHelper = new ResponsiveTableHelper(pendingClaimsTable, Arrays.asList(
                new ColumnSpec(0, DetailLevel.COMPACT, 85, 70, 110, null),
                new ColumnSpec(1, DetailLevel.COMPACT, 110, 90, 135, null),
                new ColumnSpec(2, DetailLevel.COMPACT, 155, 110, Integer.MAX_VALUE, null),
                new ColumnSpec(3, DetailLevel.MEDIUM, 130, 100, 165, null),
                new ColumnSpec(4, DetailLevel.MEDIUM, 145, 100, 200, null),
                new ColumnSpec(5, DetailLevel.MEDIUM, 125, 95, 175, null),
                new ColumnSpec(6, DetailLevel.COMPACT, 145, 125, 175, AppWidgets.statusBadgeRenderer())
        ));
        pendingClaimsTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) updateClaimsInspector();
        });

        tableCard.add(AppWidgets.styleScrollPane(new JScrollPane(pendingClaimsTable), false), BorderLayout.CENTER);
        centerSplit.add(tableCard, BorderLayout.CENTER);

        claimsInspector = new InspectorShell();
        centerSplit.add(claimsInspector, BorderLayout.EAST);
        p.add(centerSplit, BorderLayout.CENTER);

        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        bottom.setOpaque(false);

        JButton refreshBtn = AppWidgets.createActionButton("Refresh", ButtonVariant.SECONDARY, UIUtils::renderRefreshIcon);
        refreshBtn.addActionListener(e -> refreshPendingClaims());

        JButton viewEvidenceBtn = AppWidgets.createActionButton("Inspect Answers & Evidence", ButtonVariant.SECONDARY, UIUtils::renderDocumentIcon);
        viewEvidenceBtn.addActionListener(e -> openClaimEvidenceDialog());

        JButton rejectClaimBtn = AppWidgets.createActionButton("Reject Claim", ButtonVariant.DANGER, UIUtils::renderAlertIcon);
        rejectClaimBtn.addActionListener(e -> rejectSelectedClaim());

        JButton verifyBtn = AppWidgets.createActionButton("Verify Claim & Share Contacts", ButtonVariant.SUCCESS, UIUtils::renderCheckCircleIcon);
        verifyBtn.addActionListener(e -> verifySelectedClaim());

        bottom.add(refreshBtn);
        bottom.add(viewEvidenceBtn);
        bottom.add(rejectClaimBtn);
        bottom.add(verifyBtn);
        p.add(bottom, BorderLayout.SOUTH);
        return p;
    }

    private void verifySelectedClaim() {
        int sel = pendingClaimsTable.getSelectedRow();
        if (sel < 0 || sel >= pendingClaimsList.size()) {
            JOptionPane.showMessageDialog(this, "Select a claim first.");
            return;
        }
        Claim c = pendingClaimsList.get(sel);
        try {
            Map<String, Object> res = claimCtrl.verifyClaim(c.getId());
            JOptionPane.showMessageDialog(this, res.get("message"), "Claim Verified", JOptionPane.INFORMATION_MESSAGE);
            refreshPendingClaims();
            refreshAuditLogs();
            notifyChanged();
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void rejectSelectedClaim() {
        int sel = pendingClaimsTable.getSelectedRow();
        if (sel < 0 || sel >= pendingClaimsList.size()) {
            JOptionPane.showMessageDialog(this, "Select a claim first.");
            return;
        }
        Claim c = pendingClaimsList.get(sel);
        String r = AppWidgets.showStyledInputDialog(
                this,
                "Reject Possession Claim",
                "Claim #" + c.getId() + " on Item " + c.getLostItemReference(),
                "Enter reason for rejecting claim:",
                ""
        );
        if (r != null && !r.trim().isEmpty()) {
            try {
                Map<String, Object> res = claimCtrl.rejectClaim(c.getId(), r.trim());
                JOptionPane.showMessageDialog(this, res.get("message"), "Claim Rejected", JOptionPane.INFORMATION_MESSAGE);
                refreshPendingClaims();
                refreshAuditLogs();
                notifyChanged();
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void openClaimEvidenceDialog() {
        int sel = pendingClaimsTable.getSelectedRow();
        if (sel < 0 || sel >= pendingClaimsList.size()) {
            JOptionPane.showMessageDialog(this, "Select a claim first.");
            return;
        }
        Claim c = claimCtrl.selectClaim(pendingClaimsList.get(sel).getId());

        JDialog dlg = AppWidgets.createModalDialog(
                parentFrame,
                "Claim #" + c.getId() + " — Answers & Proof Evidence",
                "Item Reference: " + c.getLostItemReference() + "   |   Finder: " + c.getFinderName(),
                580, 520
        );

        JPanel content = new JPanel();
        content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
        content.setBorder(new EmptyBorder(16, 20, 16, 20));
        content.setBackground(UIUtils.bgCanvas());

        JPanel summaryCard = AppWidgets.createSurfaceCard();
        summaryCard.setLayout(new GridLayout(3, 1, 4, 4));
        summaryCard.setAlignmentX(Component.LEFT_ALIGNMENT);
        summaryCard.setMaximumSize(new Dimension(Integer.MAX_VALUE, 90));
        JLabel fLbl = new JLabel("Finder: " + c.getFinderName() + " (" + c.getFinderPhone() + ")");
        fLbl.setForeground(UIUtils.textPrimary());
        JLabel locLbl = new JLabel("Found Location: " + c.getFoundLocation() + "  |  Date: "
                + (c.getFoundDate() != null ? c.getFoundDate().toLocalDate().toString() : "—"));
        locLbl.setForeground(UIUtils.textPrimary());
        JLabel condLbl = new JLabel("Reported Condition: " + c.getItemCondition());
        condLbl.setForeground(UIUtils.textPrimary());
        summaryCard.add(fLbl);
        summaryCard.add(locLbl);
        summaryCard.add(condLbl);
        content.add(summaryCard);
        content.add(Box.createVerticalStrut(14));

        JLabel qHeader = AppWidgets.createFormLabel("Answers to Ownership Verification Questions");
        qHeader.setAlignmentX(Component.LEFT_ALIGNMENT);
        content.add(qHeader);
        content.add(Box.createVerticalStrut(6));

        if (c.getAnswers().isEmpty()) {
            JLabel emptyLbl = new JLabel("No question answers recorded.");
            emptyLbl.setForeground(UIUtils.textSecondary());
            emptyLbl.setAlignmentX(Component.LEFT_ALIGNMENT);
            content.add(emptyLbl);
        } else {
            for (ClaimAnswer a : c.getAnswers()) {
                JPanel qaCard = AppWidgets.createSurfaceCard();
                qaCard.setLayout(new BoxLayout(qaCard, BoxLayout.Y_AXIS));
                qaCard.setAlignmentX(Component.LEFT_ALIGNMENT);
                qaCard.setMaximumSize(new Dimension(Integer.MAX_VALUE, 80));
                JLabel qLbl = new JLabel("Q: " + a.getQuestionText());
                qLbl.setFont(UIUtils.FONT_SMALL);
                qLbl.setForeground(UIUtils.textSecondary());
                JLabel ansLbl = new JLabel("A: " + a.getAnswerText());
                ansLbl.setFont(UIUtils.FONT_BOLD);
                ansLbl.setForeground(UIUtils.textPrimary());
                qaCard.add(qLbl);
                qaCard.add(Box.createVerticalStrut(3));
                qaCard.add(ansLbl);
                content.add(qaCard);
                content.add(Box.createVerticalStrut(8));
            }
        }
        content.add(Box.createVerticalStrut(8));

        JLabel pHeader = AppWidgets.createFormLabel("Submitted Proof Photo Paths");
        pHeader.setAlignmentX(Component.LEFT_ALIGNMENT);
        content.add(pHeader);
        content.add(Box.createVerticalStrut(4));
        if (c.getProofs().isEmpty()) {
            JLabel noneLbl = new JLabel("No proof photos uploaded.");
            noneLbl.setForeground(UIUtils.textSecondary());
            noneLbl.setAlignmentX(Component.LEFT_ALIGNMENT);
            content.add(noneLbl);
        } else {
            for (ClaimProof cp : c.getProofs()) {
                JLabel pl = new JLabel("  " + cp.getFilePath());
                pl.setFont(UIUtils.FONT_SMALL);
                pl.setForeground(UIUtils.textPrimary());
                pl.setAlignmentX(Component.LEFT_ALIGNMENT);
                content.add(pl);
            }
        }

        JScrollPane contentScroll = AppWidgets.styleScrollPane(new JScrollPane(content), false);
        AppWidgets.refreshScrollPaneTheme(contentScroll, UIUtils.bgCanvas());
        dlg.add(contentScroll, BorderLayout.CENTER);
        JButton closeBtn = AppWidgets.createActionButton("Close", ButtonVariant.PRIMARY, null);
        closeBtn.addActionListener(e -> dlg.dispose());
        dlg.add(AppWidgets.createDialogFooter(closeBtn), BorderLayout.SOUTH);
        dlg.setVisible(true);
    }

    private void refreshPendingClaims() {
        try {
            allPendingClaimsList = claimCtrl.getPendingClaims();
            badgeClaimsCount = allPendingClaimsList.size();
            kpiClaimsVal.setText(String.valueOf(badgeClaimsCount));
            pillClaimsBtn.revalidate();
            pillClaimsBtn.repaint();
            applyPendingClaimsFilter();
        } catch (Exception ignored) {}
    }

    private void applyPendingClaimsFilter() {
        String kw = claimsSearchField != null ? claimsSearchField.getText().trim().toLowerCase() : "";
        List<Claim> filtered = new ArrayList<>();
        for (Claim c : allPendingClaimsList) {
            if (!kw.isEmpty()) {
                boolean match = safeContains("#" + c.getId(), kw)
                        || safeContains(c.getLostItemReference(), kw)
                        || safeContains(c.getFinderName(), kw)
                        || safeContains(c.getFinderPhone(), kw)
                        || safeContains(c.getFoundLocation(), kw)
                        || safeContains(c.getItemCondition(), kw)
                        || safeContains(c.getStatus() != null ? c.getStatus().name() : "", kw);
                if (!match) continue;
            }
            filtered.add(c);
        }
        pendingClaimsList = filtered;
        pendingClaimsModel.setRowCount(0);
        for (Claim c : pendingClaimsList) {
            pendingClaimsModel.addRow(new Object[]{
                    "#" + c.getId(), c.getLostItemReference(), c.getFinderName(),
                    c.getFinderPhone(), c.getFoundLocation(), c.getItemCondition(), c.getStatus().name()
            });
        }
        if (currentDetailLevel == DetailLevel.FULL) updateClaimsInspector();
    }

    private void updateClaimsInspector() {
        if (currentDetailLevel != DetailLevel.FULL) return;
        int sel = pendingClaimsTable.getSelectedRow();
        if (sel < 0 || sel >= pendingClaimsList.size()) {
            claimsInspector.showEmpty(
                    "Select a Claim",
                    "Review finder location, verification answers, and photo proofs before sharing contact details.",
                    UIUtils::renderCheckCircleIcon
            );
            return;
        }
        Claim c = claimCtrl.selectClaim(pendingClaimsList.get(sel).getId());
        if (c == null) c = pendingClaimsList.get(sel);

        claimsInspector.beginDetail("Claim for " + c.getLostItemReference(), "#" + c.getId(), UIUtils.getStatusBadge(c.getStatus().name()));
        claimsInspector.addMetaRow("Finder", c.getFinderName());
        claimsInspector.addMetaRow("Phone", c.getFinderPhone());
        claimsInspector.addMetaRow("Found Location", c.getFoundLocation());
        claimsInspector.addMetaRow("Found Date", c.getFoundDate() != null ? c.getFoundDate().toLocalDate().toString() : "—");
        claimsInspector.addMetaRow("Condition", c.getItemCondition());

        claimsInspector.addSectionHeader("Verification Answers (" + c.getAnswers().size() + ")");
        if (c.getAnswers().isEmpty()) {
            claimsInspector.addSubItemCard("No question answers recorded", null, null);
        } else {
            for (ClaimAnswer a : c.getAnswers()) {
                claimsInspector.addSubItemCard(a.getAnswerText(), "Q: " + a.getQuestionText(), null);
            }
        }

        claimsInspector.addSectionHeader("Proof Photos (" + c.getProofs().size() + ")");
        if (c.getProofs().isEmpty()) {
            claimsInspector.addSubItemCard("No proof files uploaded", null, null);
        } else {
            for (ClaimProof cp : c.getProofs()) {
                claimsInspector.addSubItemCard(cp.getFilePath(), null, null);
            }
        }

        JButton rej = AppWidgets.createActionButton("Reject", ButtonVariant.DANGER_OUTLINE, null);
        rej.addActionListener(e -> rejectSelectedClaim());
        JButton ver = AppWidgets.createActionButton("Verify Claim", ButtonVariant.SUCCESS, UIUtils::renderCheckCircleIcon);
        ver.addActionListener(e -> verifySelectedClaim());
        claimsInspector.setActions(rej, ver);
        claimsInspector.finishDetail();
    }

    // -------------------------------------------------------------
    // TAB 3: UC7 - Resolve Return Disputes
    // -------------------------------------------------------------
    private JPanel createDisputesTab() {
        JPanel p = new JPanel(new BorderLayout(14, 12));
        p.setOpaque(false);

        JPanel filterCard = AppWidgets.createSurfaceCard();
        filterCard.setLayout(new FlowLayout(FlowLayout.LEFT, 8, 2));
        disputesSearchField = new ModernTextField("Search disputes, ref, or reporter...", UIUtils::renderSearchIcon);
        disputesSearchField.setPreferredSize(new Dimension(265, 36));
        attachLiveSearch(disputesSearchField, this::applyDisputesFilter);
        disputesSearchBtn = AppWidgets.createActionButton("Filter", ButtonVariant.SECONDARY, UIUtils::renderFilterIcon);
        disputesSearchBtn.addActionListener(e -> applyDisputesFilter());
        disputesResetBtn = AppWidgets.createActionButton("Reset", ButtonVariant.SECONDARY, null);
        disputesResetBtn.addActionListener(e -> {
            disputesSearchField.setText("");
            applyDisputesFilter();
        });
        filterCard.add(disputesSearchField);
        filterCard.add(disputesSearchBtn);
        filterCard.add(disputesResetBtn);
        p.add(filterCard, BorderLayout.NORTH);

        JPanel centerSplit = new JPanel(new BorderLayout(16, 0));
        centerSplit.setOpaque(false);

        JPanel tableCard = AppWidgets.createSurfaceCard();
        tableCard.setLayout(new BorderLayout());
        tableCard.setBorder(new EmptyBorder(10, 12, 10, 12));

        String[] cols = {"Dispute ID", "Claim ID", "Item Ref", "Reporter", "Statement", "Status"};
        disputesModel = new DefaultTableModel(cols, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        disputesTable = new JTable(disputesModel);
        AppWidgets.styleModernTable(disputesTable);
        disputesHelper = new ResponsiveTableHelper(disputesTable, Arrays.asList(
                new ColumnSpec(0, DetailLevel.COMPACT, 90, 75, 115, null),
                new ColumnSpec(1, DetailLevel.COMPACT, 85, 70, 110, null),
                new ColumnSpec(2, DetailLevel.MEDIUM, 110, 90, 135, null),
                new ColumnSpec(3, DetailLevel.COMPACT, 145, 105, 195, null),
                new ColumnSpec(4, DetailLevel.MEDIUM, 250, 140, Integer.MAX_VALUE, null),
                new ColumnSpec(5, DetailLevel.COMPACT, 120, 100, 150, AppWidgets.statusBadgeRenderer())
        ));
        disputesTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) updateDisputesInspector();
        });

        tableCard.add(AppWidgets.styleScrollPane(new JScrollPane(disputesTable), false), BorderLayout.CENTER);
        centerSplit.add(tableCard, BorderLayout.CENTER);

        disputesInspector = new InspectorShell();
        centerSplit.add(disputesInspector, BorderLayout.EAST);
        p.add(centerSplit, BorderLayout.CENTER);

        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        bottom.setOpaque(false);

        JButton refreshBtn = AppWidgets.createActionButton("Refresh", ButtonVariant.SECONDARY, UIUtils::renderRefreshIcon);
        refreshBtn.addActionListener(e -> refreshDisputes());

        JButton upholdBtn = AppWidgets.createActionButton("Uphold Dispute (Cancel Claim)", ButtonVariant.DANGER, UIUtils::renderAlertIcon);
        upholdBtn.addActionListener(e -> resolveDisputeAction(DecisionType.DISPUTE_UPHELD));

        JButton dismissBtn = AppWidgets.createActionButton("Dismiss Dispute (Maintain Claim)", ButtonVariant.SUCCESS, UIUtils::renderCheckCircleIcon);
        dismissBtn.addActionListener(e -> resolveDisputeAction(DecisionType.DISPUTE_DISMISSED));

        bottom.add(refreshBtn);
        bottom.add(upholdBtn);
        bottom.add(dismissBtn);
        p.add(bottom, BorderLayout.SOUTH);
        return p;
    }

    private void resolveDisputeAction(DecisionType decision) {
        int sel = disputesTable.getSelectedRow();
        if (sel < 0 || sel >= disputesList.size()) {
            JOptionPane.showMessageDialog(this, "Select a dispute first.");
            return;
        }
        Dispute d = disputesList.get(sel);
        String reason = AppWidgets.showStyledInputDialog(
                this,
                "Mediate Dispute #" + d.getId(),
                "Decision: " + (decision == DecisionType.DISPUTE_UPHELD ? "Uphold Dispute & Cancel Claim" : "Dismiss Dispute & Maintain Claim"),
                "Enter dispute mediation resolution reason:",
                ""
        );
        if (reason != null && !reason.trim().isEmpty()) {
            try {
                Map<String, Object> res = claimCtrl.resolveDispute(d.getId(), d.getClaimId(), decision, reason.trim());
                JOptionPane.showMessageDialog(this, res.get("message"), "Dispute Resolved", JOptionPane.INFORMATION_MESSAGE);
                refreshDisputes();
                refreshAuditLogs();
                notifyChanged();
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void refreshDisputes() {
        try {
            allDisputesList = claimCtrl.getDisputedClaims();
            badgeDisputesCount = allDisputesList.size();
            kpiDisputesVal.setText(String.valueOf(badgeDisputesCount));
            pillDisputesBtn.revalidate();
            pillDisputesBtn.repaint();
            applyDisputesFilter();
        } catch (Exception ignored) {}
    }

    private void applyDisputesFilter() {
        String kw = disputesSearchField != null ? disputesSearchField.getText().trim().toLowerCase() : "";
        List<Dispute> filtered = new ArrayList<>();
        for (Dispute d : allDisputesList) {
            if (!kw.isEmpty()) {
                boolean match = safeContains("#" + d.getId(), kw)
                        || safeContains("#" + d.getClaimId(), kw)
                        || safeContains(d.getLostItemReference(), kw)
                        || safeContains(d.getReporterName(), kw)
                        || safeContains(d.getDescription(), kw)
                        || safeContains(d.getStatus() != null ? d.getStatus().name() : "", kw);
                if (!match) continue;
            }
            filtered.add(d);
        }
        disputesList = filtered;
        disputesModel.setRowCount(0);
        for (Dispute d : disputesList) {
            disputesModel.addRow(new Object[]{
                    "#" + d.getId(), "#" + d.getClaimId(), d.getLostItemReference(),
                    d.getReporterName(), d.getDescription(), d.getStatus().name()
            });
        }
        if (currentDetailLevel == DetailLevel.FULL) updateDisputesInspector();
    }

    private void updateDisputesInspector() {
        if (currentDetailLevel != DetailLevel.FULL) return;
        int sel = disputesTable.getSelectedRow();
        if (sel < 0 || sel >= disputesList.size()) {
            disputesInspector.showEmpty(
                    "Select a Dispute",
                    "Inspect full dispute statements and related claim/item references to mediate fairly.",
                    UIUtils::renderAlertIcon
            );
            return;
        }
        Dispute d = disputesList.get(sel);
        disputesInspector.beginDetail("Dispute on Claim #" + d.getClaimId(), "#" + d.getId(), UIUtils.getStatusBadge(d.getStatus().name()));
        disputesInspector.addMetaRow("Claim ID", "#" + d.getClaimId());
        disputesInspector.addMetaRow("Item Ref", d.getLostItemReference());
        disputesInspector.addMetaRow("Reporter", d.getReporterName());
        disputesInspector.addMetaRow("Reported At", d.getReportedAt() != null ? d.getReportedAt().toLocalDate().toString() : "—");
        disputesInspector.addSectionBox("Dispute Statement", d.getDescription());

        JButton uphold = AppWidgets.createActionButton("Uphold", ButtonVariant.DANGER, null);
        uphold.addActionListener(e -> resolveDisputeAction(DecisionType.DISPUTE_UPHELD));
        JButton dismiss = AppWidgets.createActionButton("Dismiss", ButtonVariant.SUCCESS, null);
        dismiss.addActionListener(e -> resolveDisputeAction(DecisionType.DISPUTE_DISMISSED));
        disputesInspector.setActions(uphold, dismiss);
        disputesInspector.finishDetail();
    }

    // -------------------------------------------------------------
    // TAB 4: UC8 - Audit Logs & Investigations
    // -------------------------------------------------------------
    private JPanel createAuditTab() {
        JPanel p = new JPanel(new BorderLayout(14, 12));
        p.setOpaque(false);

        JPanel filterCard = AppWidgets.createSurfaceCard();
        filterCard.setLayout(new FlowLayout(FlowLayout.LEFT, 10, 2));

        ModernTextField scopeField = new ModernTextField("Search scope, action, or user...", UIUtils::renderSearchIcon);
        scopeField.setPreferredSize(new Dimension(260, 36));
        Runnable doSearch = () -> {
            String q = scopeField.getText().trim();
            auditList = investigationCtrl.searchAuditLog(q.isEmpty() ? "ALL" : q);
            populateAuditTable();
        };
        scopeField.addActionListener(e -> doSearch.run());

        auditSearchBtn = AppWidgets.createActionButton("Search Activity Logs", ButtonVariant.PRIMARY, UIUtils::renderSearchIcon);
        auditSearchBtn.addActionListener(e -> doSearch.run());

        auditResetBtn = AppWidgets.createActionButton("Show All", ButtonVariant.SECONDARY, null);
        auditResetBtn.addActionListener(e -> {
            scopeField.setText("");
            refreshAuditLogs();
        });

        filterCard.add(scopeField);
        filterCard.add(auditSearchBtn);
        filterCard.add(auditResetBtn);
        p.add(filterCard, BorderLayout.NORTH);

        JPanel centerSplit = new JPanel(new BorderLayout(16, 0));
        centerSplit.setOpaque(false);

        JPanel tableCard = AppWidgets.createSurfaceCard();
        tableCard.setLayout(new BorderLayout());
        tableCard.setBorder(new EmptyBorder(10, 12, 10, 12));

        String[] cols = {"Log ID", "User", "Action", "Target Type", "Target ID", "Reason / Notes", "Timestamp"};
        auditModel = new DefaultTableModel(cols, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        auditTable = new JTable(auditModel);
        AppWidgets.styleModernTable(auditTable);
        auditHelper = new ResponsiveTableHelper(auditTable, Arrays.asList(
                new ColumnSpec(0, DetailLevel.COMPACT, 72, 60, 95, null),
                new ColumnSpec(1, DetailLevel.COMPACT, 155, 110, 210, null),
                new ColumnSpec(2, DetailLevel.COMPACT, 145, 110, Integer.MAX_VALUE, null),
                new ColumnSpec(3, DetailLevel.MEDIUM, 105, 85, 145, null),
                new ColumnSpec(4, DetailLevel.MEDIUM, 90, 75, 120, null),
                new ColumnSpec(5, DetailLevel.MEDIUM, 210, 120, Integer.MAX_VALUE, null),
                new ColumnSpec(6, DetailLevel.MEDIUM, 145, 120, 175, null)
        ));
        auditTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) updateAuditInspector();
        });

        tableCard.add(AppWidgets.styleScrollPane(new JScrollPane(auditTable), false), BorderLayout.CENTER);
        centerSplit.add(tableCard, BorderLayout.CENTER);

        auditInspector = new InspectorShell();
        centerSplit.add(auditInspector, BorderLayout.EAST);
        p.add(centerSplit, BorderLayout.CENTER);

        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        bottom.setOpaque(false);

        JButton flagUserBtn = AppWidgets.createActionButton("Flag Account for Review", ButtonVariant.DANGER, UIUtils::renderAlertIcon);
        flagUserBtn.addActionListener(e -> openFlagAccountDialog());

        JButton invBtn = AppWidgets.createActionButton("Record Formal Investigation Case", ButtonVariant.PRIMARY, UIUtils::renderShieldIcon);
        invBtn.addActionListener(e -> openRecordInvestigationDialog());

        bottom.add(flagUserBtn);
        bottom.add(invBtn);
        p.add(bottom, BorderLayout.SOUTH);
        return p;
    }

    private void openFlagAccountDialog() {
        JDialog dlg = AppWidgets.createModalDialog(parentFrame, "Flag User Account", "Record a security flag and notify the account owner.", 460, 340);
        JPanel body = new JPanel();
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        body.setBackground(UIUtils.bgCanvas());
        body.setBorder(new EmptyBorder(16, 22, 16, 22));

        JLabel uidLbl = AppWidgets.createFormLabel("Database User ID *");
        uidLbl.setAlignmentX(Component.LEFT_ALIGNMENT);
        body.add(uidLbl);
        body.add(Box.createVerticalStrut(4));
        ModernTextField uidF = new ModernTextField("Numeric User ID (e.g., 2)", UIUtils::renderUserIcon);
        uidF.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        uidF.setAlignmentX(Component.LEFT_ALIGNMENT);
        body.add(uidF);
        body.add(Box.createVerticalStrut(12));

        JLabel findLbl = AppWidgets.createFormLabel("Investigative Findings / Flag Reason *");
        findLbl.setAlignmentX(Component.LEFT_ALIGNMENT);
        body.add(findLbl);
        body.add(Box.createVerticalStrut(4));
        JTextArea findingsA = new JTextArea(4, 24);
        AppWidgets.styleTextArea(findingsA);
        JScrollPane sp = AppWidgets.styleScrollPane(new JScrollPane(findingsA), true);
        sp.setAlignmentX(Component.LEFT_ALIGNMENT);
        body.add(sp);
        dlg.add(body, BorderLayout.CENTER);

        JButton cancelBtn = AppWidgets.createActionButton("Cancel", ButtonVariant.SECONDARY, null);
        cancelBtn.addActionListener(e -> dlg.dispose());
        JButton submitBtn = AppWidgets.createActionButton("Flag Account", ButtonVariant.DANGER, UIUtils::renderAlertIcon);
        submitBtn.addActionListener(e -> {
            try {
                int uid = Integer.parseInt(uidF.getText().trim());
                String findings = findingsA.getText().trim();
                if (findings.isEmpty()) throw new IllegalArgumentException("Please enter findings.");
                Map<String, Object> res = investigationCtrl.flagAccount(uid, findings);
                JOptionPane.showMessageDialog(dlg, res.get("message"), "User Flagged", JOptionPane.INFORMATION_MESSAGE);
                dlg.dispose();
                refreshAuditLogs();
                refreshUsers();
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(dlg, ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
            }
        });
        dlg.add(AppWidgets.createDialogFooter(cancelBtn, submitBtn), BorderLayout.SOUTH);
        dlg.setVisible(true);
    }

    private void openRecordInvestigationDialog() {
        JDialog dlg = AppWidgets.createModalDialog(parentFrame, "Record Formal Investigation", "Log a moderation or fraud investigation into the system audit trail.", 480, 360);
        JPanel body = new JPanel();
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        body.setBackground(UIUtils.bgCanvas());
        body.setBorder(new EmptyBorder(16, 22, 16, 22));

        JLabel scLbl = AppWidgets.createFormLabel("Investigation Scope *");
        scLbl.setAlignmentX(Component.LEFT_ALIGNMENT);
        body.add(scLbl);
        body.add(Box.createVerticalStrut(4));
        ModernTextField scopeF = new ModernTextField("e.g., Multiple false claims on electronics", UIUtils::renderShieldIcon);
        scopeF.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        scopeF.setAlignmentX(Component.LEFT_ALIGNMENT);
        body.add(scopeF);
        body.add(Box.createVerticalStrut(12));

        JLabel findLbl = AppWidgets.createFormLabel("Findings & Evidence Summary *");
        findLbl.setAlignmentX(Component.LEFT_ALIGNMENT);
        body.add(findLbl);
        body.add(Box.createVerticalStrut(4));
        JTextArea findingsA = new JTextArea(4, 24);
        AppWidgets.styleTextArea(findingsA);
        JScrollPane sp = AppWidgets.styleScrollPane(new JScrollPane(findingsA), true);
        sp.setAlignmentX(Component.LEFT_ALIGNMENT);
        body.add(sp);
        dlg.add(body, BorderLayout.CENTER);

        JButton cancelBtn = AppWidgets.createActionButton("Cancel", ButtonVariant.SECONDARY, null);
        cancelBtn.addActionListener(e -> dlg.dispose());
        JButton submitBtn = AppWidgets.createActionButton("Save Case", ButtonVariant.PRIMARY, UIUtils::renderCheckCircleIcon);
        submitBtn.addActionListener(e -> {
            String sc = scopeF.getText().trim();
            if (sc.isEmpty()) {
                JOptionPane.showMessageDialog(dlg, "Investigation scope is required.", "Validation", JOptionPane.WARNING_MESSAGE);
                return;
            }
            investigationCtrl.startInvestigation(sc, findingsA.getText().trim(), InvestigationOutcome.ACTION_TAKEN);
            JOptionPane.showMessageDialog(dlg, "Investigation case recorded.", "Success", JOptionPane.INFORMATION_MESSAGE);
            dlg.dispose();
            refreshAuditLogs();
        });
        dlg.add(AppWidgets.createDialogFooter(cancelBtn, submitBtn), BorderLayout.SOUTH);
        dlg.setVisible(true);
    }

    private void refreshAuditLogs() {
        try {
            auditList = investigationCtrl.searchAuditLog("ALL");
            populateAuditTable();
        } catch (Exception ignored) {}
    }

    private void populateAuditTable() {
        auditModel.setRowCount(0);
        if (auditList != null) {
            for (AuditLogEntry entry : auditList) {
                auditModel.addRow(new Object[]{
                        entry.getId(), entry.getUserName(), entry.getAction(),
                        entry.getTargetType(), entry.getTargetId(), entry.getReason(),
                        entry.getTimestamp().toString().replace('T', ' ')
                });
            }
        }
        if (currentDetailLevel == DetailLevel.FULL) updateAuditInspector();
    }

    private void updateAuditInspector() {
        if (currentDetailLevel != DetailLevel.FULL) return;
        int sel = auditTable.getSelectedRow();
        if (sel < 0 || auditList == null || sel >= auditList.size()) {
            auditInspector.showEmpty(
                    "Select an Audit Entry",
                    "Inspect full security log metadata, target references, and moderation notes.",
                    UIUtils::renderShieldIcon
            );
            return;
        }
        AuditLogEntry e = auditList.get(sel);
        auditInspector.beginDetail(e.getAction(), "LOG #" + e.getId());
        auditInspector.addMetaRow("Actor", e.getUserName() + " (ID " + e.getUserId() + ")");
        auditInspector.addMetaRow("Target Type", e.getTargetType());
        auditInspector.addMetaRow("Target ID", e.getTargetId());
        auditInspector.addMetaRow("Timestamp", e.getTimestamp().toString().replace('T', ' '));
        auditInspector.addSectionBox("Reason / Audit Notes", e.getReason());
        auditInspector.setActions();
        auditInspector.finishDetail();
    }

    // -------------------------------------------------------------
    // TAB 5: UC12 - Manage User Accounts
    // -------------------------------------------------------------
    private JPanel createManageUsersTab() {
        JPanel p = new JPanel(new BorderLayout(14, 12));
        p.setOpaque(false);

        JPanel filterCard = AppWidgets.createSurfaceCard();
        filterCard.setLayout(new FlowLayout(FlowLayout.LEFT, 8, 2));

        usersSearchField = new ModernTextField("Search name, email, or code...", UIUtils::renderSearchIcon);
        usersSearchField.setPreferredSize(new Dimension(245, 36));
        attachLiveSearch(usersSearchField, this::applyUsersFilter);
        filterCard.add(usersSearchField);

        usersFiltersWrap = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        usersFiltersWrap.setOpaque(false);
        usersRoleCombo = new JComboBox<>(new String[]{"All Roles", "USER", "ADMIN"});
        AppWidgets.styleComboBox(usersRoleCombo);
        usersRoleCombo.setPreferredSize(new Dimension(115, 36));
        usersRoleCombo.addActionListener(e -> applyUsersFilter());
        usersFiltersWrap.add(usersRoleCombo);

        usersStatusCombo = new JComboBox<>(new String[]{"All Statuses", "ACTIVE", "SUSPENDED"});
        AppWidgets.styleComboBox(usersStatusCombo);
        usersStatusCombo.setPreferredSize(new Dimension(128, 36));
        usersStatusCombo.addActionListener(e -> applyUsersFilter());
        usersFiltersWrap.add(usersStatusCombo);
        filterCard.add(usersFiltersWrap);

        usersSearchBtn = AppWidgets.createActionButton("Filter", ButtonVariant.SECONDARY, UIUtils::renderFilterIcon);
        usersSearchBtn.addActionListener(e -> applyUsersFilter());
        usersResetBtn = AppWidgets.createActionButton("Reset", ButtonVariant.SECONDARY, null);
        usersResetBtn.addActionListener(e -> resetUsersFilters());
        filterCard.add(usersSearchBtn);
        filterCard.add(usersResetBtn);
        p.add(filterCard, BorderLayout.NORTH);

        JPanel centerSplit = new JPanel(new BorderLayout(16, 0));
        centerSplit.setOpaque(false);

        JPanel tableCard = AppWidgets.createSurfaceCard();
        tableCard.setLayout(new BorderLayout());
        tableCard.setBorder(new EmptyBorder(10, 12, 10, 12));

        String[] cols = {"Account Code", "Database ID", "Name", "Email", "Phone", "Role", "Status", "Security Flags"};
        usersModel = new DefaultTableModel(cols, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        usersTable = new JTable(usersModel);
        AppWidgets.styleModernTable(usersTable);
        usersHelper = new ResponsiveTableHelper(usersTable, Arrays.asList(
                new ColumnSpec(0, DetailLevel.COMPACT, 110, 95, 135, null),
                new ColumnSpec(1, DetailLevel.MEDIUM, 85, 70, 105, null),
                new ColumnSpec(2, DetailLevel.COMPACT, 165, 115, Integer.MAX_VALUE, null),
                new ColumnSpec(3, DetailLevel.MEDIUM, 180, 130, 240, null),
                new ColumnSpec(4, DetailLevel.MEDIUM, 130, 100, 160, null),
                new ColumnSpec(5, DetailLevel.COMPACT, 95, 80, 115, AppWidgets.roleBadgeRenderer()),
                new ColumnSpec(6, DetailLevel.COMPACT, 105, 90, 130, AppWidgets.statusBadgeRenderer()),
                new ColumnSpec(7, DetailLevel.MEDIUM, 110, 90, 135, AppWidgets.securityFlagRenderer())
        ));
        usersTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) updateUsersInspector();
        });

        tableCard.add(AppWidgets.styleScrollPane(new JScrollPane(usersTable), false), BorderLayout.CENTER);
        centerSplit.add(tableCard, BorderLayout.CENTER);

        usersInspector = new InspectorShell();
        centerSplit.add(usersInspector, BorderLayout.EAST);
        p.add(centerSplit, BorderLayout.CENTER);

        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        bottom.setOpaque(false);

        JButton refreshBtn = AppWidgets.createActionButton("Refresh", ButtonVariant.SECONDARY, UIUtils::renderRefreshIcon);
        refreshBtn.addActionListener(e -> refreshUsers());

        promoteBtn = AppWidgets.createActionButton("Promote to Admin", ButtonVariant.PRIMARY, UIUtils::renderShieldIcon);
        promoteBtn.addActionListener(e -> promoteSelectedUser());

        demoteBtn = AppWidgets.createActionButton("Demote to User", ButtonVariant.SECONDARY, UIUtils::renderUserIcon);
        demoteBtn.addActionListener(e -> demoteSelectedUser());

        suspendBtn = AppWidgets.createActionButton("Suspend Account", ButtonVariant.DANGER, UIUtils::renderAlertIcon);
        suspendBtn.addActionListener(e -> suspendSelectedUser());

        activateBtn = AppWidgets.createActionButton("Reactivate Account", ButtonVariant.SUCCESS, UIUtils::renderCheckCircleIcon);
        activateBtn.addActionListener(e -> reactivateSelectedUser());

        resetPasswordBtn = AppWidgets.createActionButton("Reset Password", ButtonVariant.SECONDARY, UIUtils::renderLockIcon);
        resetPasswordBtn.addActionListener(e -> resetSelectedUserPassword());

        boolean isAdmin = SessionContext.isAdmin();
        promoteBtn.setVisible(isAdmin);
        demoteBtn.setVisible(isAdmin);
        suspendBtn.setVisible(isAdmin);
        activateBtn.setVisible(isAdmin);
        resetPasswordBtn.setVisible(isAdmin);

        bottom.add(refreshBtn);
        bottom.add(promoteBtn);
        bottom.add(demoteBtn);
        bottom.add(resetPasswordBtn);
        bottom.add(suspendBtn);
        bottom.add(activateBtn);
        p.add(bottom, BorderLayout.SOUTH);
        return p;
    }

    private void promoteSelectedUser() {
        if (!SessionContext.isAdmin()) {
            JOptionPane.showMessageDialog(this, "Access Denied: Only administrator accounts can promote users.", "Unauthorized", JOptionPane.ERROR_MESSAGE);
            return;
        }
        int sel = usersTable.getSelectedRow();
        if (sel < 0 || sel >= usersList.size()) {
            JOptionPane.showMessageDialog(this, "Select a user first.");
            return;
        }
        User u = usersList.get(sel);
        if (u.isAdmin()) {
            JOptionPane.showMessageDialog(this, u.getName() + " is already an Administrator.", "Info", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        String r = AppWidgets.showStyledInputDialog(
                this,
                "Promote User to Administrator",
                "User: " + u.getName() + " (" + u.getAccountCode() + ")",
                "Enter administrative justification / reason:",
                "Appointed as campus lost & found administrator"
        );
        if (r != null && !r.trim().isEmpty()) {
            try {
                Map<String, Object> res = accountCtrl.promoteToAdmin(u.getId(), r.trim());
                JOptionPane.showMessageDialog(this, res.get("message"), "User Promoted", JOptionPane.INFORMATION_MESSAGE);
                refreshUsers();
                refreshAuditLogs();
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void demoteSelectedUser() {
        if (!SessionContext.isAdmin()) {
            JOptionPane.showMessageDialog(this, "Access Denied: Only administrator accounts can manage roles.", "Unauthorized", JOptionPane.ERROR_MESSAGE);
            return;
        }
        int sel = usersTable.getSelectedRow();
        if (sel < 0 || sel >= usersList.size()) {
            JOptionPane.showMessageDialog(this, "Select a user first.");
            return;
        }
        User u = usersList.get(sel);
        if (!u.isAdmin()) {
            JOptionPane.showMessageDialog(this, u.getName() + " is not an Administrator.", "Info", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        String r = AppWidgets.showStyledInputDialog(
                this,
                "Revoke Administrator Privileges",
                "Admin: " + u.getName() + " (" + u.getAccountCode() + ")",
                "Enter reason for role reassignment:",
                "Administrative term concluded"
        );
        if (r != null && !r.trim().isEmpty()) {
            try {
                Map<String, Object> res = accountCtrl.demoteToUser(u.getId(), r.trim());
                JOptionPane.showMessageDialog(this, res.get("message"), "Role Updated", JOptionPane.INFORMATION_MESSAGE);
                refreshUsers();
                refreshAuditLogs();
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void suspendSelectedUser() {
        if (!SessionContext.isAdmin()) {
            JOptionPane.showMessageDialog(this, "Access Denied: Only administrator accounts can suspend users.", "Unauthorized", JOptionPane.ERROR_MESSAGE);
            return;
        }
        int sel = usersTable.getSelectedRow();
        if (sel < 0 || sel >= usersList.size()) {
            JOptionPane.showMessageDialog(this, "Select a user first.");
            return;
        }
        User u = usersList.get(sel);
        String r = AppWidgets.showStyledInputDialog(
                this,
                "Suspend User Account",
                "User: " + u.getName() + " (" + u.getAccountCode() + ")",
                "Enter reason for suspension:",
                ""
        );
        if (r != null && !r.trim().isEmpty()) {
            try {
                Map<String, Object> res = accountCtrl.suspendAccount(u.getId(), r.trim());
                JOptionPane.showMessageDialog(this, res.get("message"), "Account Suspended", JOptionPane.INFORMATION_MESSAGE);
                refreshUsers();
                refreshAuditLogs();
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void reactivateSelectedUser() {
        if (!SessionContext.isAdmin()) {
            JOptionPane.showMessageDialog(this, "Access Denied: Only administrator accounts can manage user access.", "Unauthorized", JOptionPane.ERROR_MESSAGE);
            return;
        }
        int sel = usersTable.getSelectedRow();
        if (sel < 0 || sel >= usersList.size()) {
            JOptionPane.showMessageDialog(this, "Select a user first.");
            return;
        }
        User u = usersList.get(sel);
        try {
            Map<String, Object> res = accountCtrl.activateAccount(u.getId());
            JOptionPane.showMessageDialog(this, res.get("message"), "Account Reactivated", JOptionPane.INFORMATION_MESSAGE);
            refreshUsers();
            refreshAuditLogs();
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private static final String TEMP_PASS_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

    private static String generateTemporaryPassword() {
        SecureRandom rng = new SecureRandom();
        StringBuilder sb = new StringBuilder("FY-");
        for (int i = 0; i < 6; i++) {
            sb.append(TEMP_PASS_CHARS.charAt(rng.nextInt(TEMP_PASS_CHARS.length())));
        }
        return sb.toString();
    }

    /**
     * Option B Admin Completion: Resets a user's password via existing UserRepository +
     * SimplePasswordHasher + AuditLogger + SystemNotifier without modifying any base code.
     */
    public static String performAdminPasswordReset(User admin, int targetUserId, String tempPassword, String reason) {
        if (admin == null || !admin.isAdmin()) {
            throw new IllegalStateException("Access Denied: Only administrator accounts can reset user passwords.");
        }
        String pass = tempPassword != null ? tempPassword.trim() : "";
        if (pass.length() < 6) {
            throw new IllegalArgumentException("Temporary password must be at least 6 characters.");
        }
        String rsn = (reason != null && !reason.trim().isEmpty())
                ? reason.trim()
                : "Administrative password recovery clearance.";

        UserRepository repo = new UserRepository();
        User target = repo.findById(targetUserId);
        if (target == null) {
            throw new IllegalArgumentException("User not found: " + targetUserId);
        }

        target.setPasswordHash(new SimplePasswordHasher().hash(pass));
        repo.save(target);

        AuditLogger.log(admin, "ADMIN_PASSWORD_RESET", "User", String.valueOf(targetUserId), rsn);
        new SystemNotifier().notify(targetUserId,
                "An administrator has reset your FoundYa password (Reason: " + rsn
                        + "). Please sign in with your temporary password and update it in Profile -> Account Settings.");

        return "Temporary password issued for " + target.getName() + " (" + target.getAccountCode() + ").";
    }

    private void resetSelectedUserPassword() {
        if (!SessionContext.isAdmin()) {
            JOptionPane.showMessageDialog(this, "Access Denied: Only administrator accounts can reset user passwords.", "Unauthorized", JOptionPane.ERROR_MESSAGE);
            return;
        }
        int sel = usersTable.getSelectedRow();
        if (sel < 0 || sel >= usersList.size()) {
            JOptionPane.showMessageDialog(this, "Select a user first.");
            return;
        }
        User u = usersList.get(sel);

        JDialog dlg = AppWidgets.createModalDialog(
                parentFrame,
                "Administrative Password Reset",
                "Issue a temporary password for " + u.getName() + " (" + u.getAccountCode() + ")",
                520, 420
        );

        JPanel body = new JPanel(new GridBagLayout());
        body.setBackground(UIUtils.bgCanvas());
        body.setBorder(new EmptyBorder(16, 22, 16, 22));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        gbc.insets = new Insets(4, 0, 4, 0);

        JPanel summary = AppWidgets.createSurfaceCard();
        summary.setLayout(new GridLayout(2, 1, 0, 4));
        JLabel sName = new JLabel("Target User: " + u.getName() + "  (" + u.getAccountCode() + ")");
        sName.setFont(UIUtils.FONT_BOLD);
        sName.setForeground(UIUtils.textPrimary());
        JLabel sEmail = new JLabel("Registered Email: " + u.getEmail());
        sEmail.setFont(UIUtils.FONT_SMALL);
        sEmail.setForeground(UIUtils.textSecondary());
        summary.add(sName);
        summary.add(sEmail);

        ModernTextField passField = new ModernTextField("Minimum 6 characters", UIUtils::renderLockIcon);
        passField.setText(generateTemporaryPassword());

        JButton genBtn = AppWidgets.createActionButton("Generate", ButtonVariant.SECONDARY, UIUtils::renderRefreshIcon);
        genBtn.addActionListener(e -> passField.setText(generateTemporaryPassword()));

        JPanel passRow = new JPanel(new BorderLayout(8, 0));
        passRow.setOpaque(false);
        passRow.add(passField, BorderLayout.CENTER);
        passRow.add(genBtn, BorderLayout.EAST);

        ModernTextField reasonField = new ModernTextField("Audit log reason", UIUtils::renderDocumentIcon);
        reasonField.setText("Administrative password recovery clearance");

        int r = 0;
        gbc.gridy = r++; gbc.insets = new Insets(0, 0, 10, 0); body.add(summary, gbc);
        gbc.insets = new Insets(4, 0, 3, 0);
        gbc.gridy = r++; body.add(AppWidgets.createFormLabel("Temporary Password *"), gbc);
        gbc.gridy = r++; body.add(passRow, gbc);
        gbc.gridy = r++; gbc.insets = new Insets(8, 0, 3, 0);
        body.add(AppWidgets.createFormLabel("Clearance Reason (Audit Trail) *"), gbc);
        gbc.gridy = r++; gbc.insets = new Insets(2, 0, 4, 0); body.add(reasonField, gbc);

        dlg.add(body, BorderLayout.CENTER);

        JButton cancelBtn = AppWidgets.createActionButton("Cancel", ButtonVariant.SECONDARY, null);
        cancelBtn.addActionListener(e -> dlg.dispose());

        JButton applyBtn = AppWidgets.createActionButton("Apply Password Reset", ButtonVariant.PRIMARY, UIUtils::renderCheckCircleIcon);
        applyBtn.addActionListener(e -> {
            String tempPass = passField.getText().trim();
            String reason = reasonField.getText().trim();
            if (tempPass.length() < 6) {
                JOptionPane.showMessageDialog(dlg, "Temporary password must be at least 6 characters.", "Invalid Password", JOptionPane.WARNING_MESSAGE);
                return;
            }
            if (reason.isEmpty()) {
                JOptionPane.showMessageDialog(dlg, "Please enter an audit reason.", "Reason Required", JOptionPane.WARNING_MESSAGE);
                return;
            }
            try {
                String msg = performAdminPasswordReset(SessionContext.getCurrentUser(), u.getId(), tempPass, reason);
                dlg.dispose();
                showResetConfirmationDialog(u, tempPass, msg);
                refreshUsers();
                refreshAuditLogs();
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(dlg, ex.getMessage(), "Reset Failed", JOptionPane.ERROR_MESSAGE);
            }
        });

        dlg.add(AppWidgets.createDialogFooter(cancelBtn, applyBtn), BorderLayout.SOUTH);
        dlg.setVisible(true);
    }

    private void showResetConfirmationDialog(User target, String tempPass, String summaryMsg) {
        JDialog okDlg = AppWidgets.createModalDialog(
                parentFrame,
                "Temporary Password Issued",
                summaryMsg,
                470, 270
        );
        JPanel body = new JPanel(new BorderLayout(0, 10));
        body.setBackground(UIUtils.bgCanvas());
        body.setBorder(new EmptyBorder(16, 22, 16, 22));

        JPanel card = AppWidgets.createSurfaceCard();
        card.setLayout(new GridLayout(2, 1, 0, 6));
        JLabel l1 = new JLabel("Share this temporary password securely with " + target.getName() + ":");
        l1.setFont(UIUtils.FONT_SMALL);
        l1.setForeground(UIUtils.textSecondary());
        JLabel l2 = new JLabel(tempPass);
        l2.setFont(new Font("Consolas", Font.BOLD, 18));
        l2.setForeground(UIUtils.textAccent());
        card.add(l1);
        card.add(l2);
        body.add(card, BorderLayout.CENTER);
        okDlg.add(body, BorderLayout.CENTER);

        JButton copyBtn = AppWidgets.createActionButton("Copy Password", ButtonVariant.SECONDARY, UIUtils::renderClipboardIcon);
        copyBtn.addActionListener(e -> {
            Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(tempPass), null);
            copyBtn.setText("Copied");
        });
        JButton doneBtn = AppWidgets.createActionButton("Done", ButtonVariant.PRIMARY, UIUtils::renderCheckCircleIcon);
        doneBtn.addActionListener(e -> okDlg.dispose());

        okDlg.add(AppWidgets.createDialogFooter(copyBtn, doneBtn), BorderLayout.SOUTH);
        okDlg.setVisible(true);
    }

    private void refreshUsers() {
        try {
            boolean isAdmin = SessionContext.isAdmin();
            if (promoteBtn != null) promoteBtn.setVisible(isAdmin);
            if (demoteBtn != null) demoteBtn.setVisible(isAdmin);
            if (suspendBtn != null) suspendBtn.setVisible(isAdmin);
            if (activateBtn != null) activateBtn.setVisible(isAdmin);
            if (resetPasswordBtn != null) resetPasswordBtn.setVisible(isAdmin);

            allUsersList = accountCtrl.getUsers();
            userFlagCountCache.clear();
            for (User u : allUsersList) {
                userFlagCountCache.put(u.getId(), Integer.valueOf(accountCtrl.getUserFlagCount(u.getId())));
            }
            kpiUsersVal.setText(String.valueOf(allUsersList.size()));
            applyUsersFilter();
        } catch (Exception ignored) {}
    }

    private void applyUsersFilter() {
        String kw = usersSearchField != null ? usersSearchField.getText().trim().toLowerCase() : "";
        String selRole = usersRoleCombo != null && usersRoleCombo.getSelectedItem() != null
                ? usersRoleCombo.getSelectedItem().toString()
                : "All Roles";
        String selStatus = usersStatusCombo != null && usersStatusCombo.getSelectedItem() != null
                ? usersStatusCombo.getSelectedItem().toString()
                : "All Statuses";

        List<User> filtered = new ArrayList<>();
        for (User u : allUsersList) {
            if (!"All Roles".equalsIgnoreCase(selRole)) {
                if (u.getRole() == null || !u.getRole().name().equalsIgnoreCase(selRole)) continue;
            }
            if (!"All Statuses".equalsIgnoreCase(selStatus)) {
                if (u.getStatus() == null || !u.getStatus().name().equalsIgnoreCase(selStatus)) continue;
            }
            if (!kw.isEmpty()) {
                boolean match = safeContains(u.getAccountCode(), kw)
                        || safeContains(String.valueOf(u.getId()), kw)
                        || safeContains(u.getName(), kw)
                        || safeContains(u.getEmail(), kw)
                        || safeContains(u.getPhone(), kw);
                if (!match) continue;
            }
            filtered.add(u);
        }

        usersList = filtered;
        usersModel.setRowCount(0);
        for (User u : usersList) {
            Integer flags = userFlagCountCache.getOrDefault(u.getId(), Integer.valueOf(0));
            usersModel.addRow(new Object[]{
                    u.getAccountCode(), u.getId(), u.getName(), u.getEmail(), u.getPhone(),
                    u.getRole().name(), u.getStatus().name(), flags
            });
        }
        if (currentDetailLevel == DetailLevel.FULL) updateUsersInspector();
    }

    private void updateUsersInspector() {
        if (currentDetailLevel != DetailLevel.FULL) return;
        int sel = usersTable.getSelectedRow();
        if (sel < 0 || sel >= usersList.size()) {
            usersInspector.showEmpty(
                    "Select a User Account",
                    "Inspect member contact details, role, security flags, and access controls.",
                    UIUtils::renderUserIcon
            );
            return;
        }
        User u = usersList.get(sel);
        JLabel roleLbl = u.isAdmin()
                ? UIUtils.createBadge("ADMIN", UIUtils.badgeYellowBg(), UIUtils.badgeYellowText())
                : UIUtils.createBadge(u.getRole().name(), UIUtils.badgeBlueBg(), UIUtils.badgeBlueText());

        usersInspector.beginDetail(u.getName(), u.getAccountCode(), roleLbl, UIUtils.getStatusBadge(u.getStatus().name()));
        usersInspector.addMetaRow("Database ID", "#" + u.getId());
        usersInspector.addMetaRow("Email", u.getEmail());
        usersInspector.addMetaRow("Phone", u.getPhone());
        usersInspector.addMetaRow("Member Since", u.getCreatedAt() != null ? u.getCreatedAt().toLocalDate().toString() : "—");

        if (SessionContext.isAdmin()) {
            List<AccountFlag> flags = investigationCtrl.getUserFlags(u.getId());
            usersInspector.addSectionHeader("Security Flags (" + flags.size() + ")");
            if (flags.isEmpty()) {
                usersInspector.addSubItemCard("Account standing is clean", "No moderation flags recorded.", null);
            } else {
                for (AccountFlag f : flags) {
                    usersInspector.addSubItemCard(f.getReason(),
                            "Flagged by " + f.getAdminName() + " on " + (f.getFlaggedAt() != null ? f.getFlaggedAt().toLocalDate() : ""),
                            null);
                }
            }

            JButton rst = AppWidgets.createActionButton("Reset Password", ButtonVariant.SECONDARY, UIUtils::renderLockIcon);
            rst.addActionListener(e -> resetSelectedUserPassword());
            JButton susp = AppWidgets.createActionButton("Suspend", ButtonVariant.DANGER_OUTLINE, null);
            susp.addActionListener(e -> suspendSelectedUser());
            JButton act = AppWidgets.createActionButton("Reactivate", ButtonVariant.SUCCESS, null);
            act.addActionListener(e -> reactivateSelectedUser());
            usersInspector.setActions(rst, susp, act);
        } else {
            usersInspector.setActions();
        }
        usersInspector.finishDetail();
    }
}
