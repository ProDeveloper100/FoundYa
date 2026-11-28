package foundya.ui;

import foundya.controller.*;
import foundya.model.User;
import foundya.repository.CatalogRepository;
import foundya.service.SessionContext;
import foundya.ui.AppWidgets.ActionButton;
import foundya.ui.AppWidgets.ButtonVariant;
import foundya.ui.AppWidgets.DetailLevel;

import javax.swing.*;
import javax.swing.border.CompoundBorder;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import javax.swing.plaf.basic.BasicPopupMenuUI;
import java.awt.*;
import java.awt.event.*;
import java.awt.font.TextAttribute;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;

/**
 * Main post-login desktop workspace for FoundYa.
 * Unified single Deep-Navy header navigation (no sidebar), zero-overlap HeaderLayout,
 * symbols-only COMPACT mode, progressive detail scaling up to edge-to-edge maximized view,
 * clickable Profile/Settings dropdown, and immediate return to LoginRegisterFrame on Sign Out.
 */
@SuppressWarnings("serial")
public class MainFrame extends JFrame {
    public static final String TAB_LOST_FOUND = "LOST_FOUND";
    public static final String TAB_REQUEST_BOARD = "REQUEST_BOARD";
    public static final String TAB_ADMIN = "ADMIN";

    private final AccountController accountCtrl;
    private final LostItemController itemCtrl;
    private final ClaimController claimCtrl;
    private final InvestigationController investigationCtrl;
    private final RequestBoardController requestCtrl;
    private final CatalogRepository catalogRepo;

    // Header Components
    private BufferedImage logoEmblem;
    private BufferedImage cachedAvatar;
    private int unreadCount = 0;

    private JLabel brandWordmark;
    private JPanel brandTagPanel;
    private NavPillButton navLostFoundBtn;
    private NavPillButton navRequestBoardBtn;
    private NavPillButton navAdminBtn;
    private ProfileChipButton profileBtn;
    private JButton themeToggleBtn;
    private JButton notifBtn;
    private ActionButton authBtn;

    // Workspace State
    private String activeTab = TAB_LOST_FOUND;
    private DetailLevel currentDetailLevel = DetailLevel.COMPACT;
    private CardLayout contentCards;
    private JPanel contentDeck;
    private LostAndFoundPanel lostAndFoundPanel;
    private RequestBoardPanel requestBoardPanel;
    private AdminPanel adminPanel;

    public MainFrame(AccountController accountCtrl, LostItemController itemCtrl,
                     ClaimController claimCtrl, InvestigationController investigationCtrl,
                     RequestBoardController requestCtrl, CatalogRepository catalogRepo) {
        super("FoundYa: Item Matching & Detection System");
        this.accountCtrl = accountCtrl;
        this.itemCtrl = itemCtrl;
        this.claimCtrl = claimCtrl;
        this.investigationCtrl = investigationCtrl;
        this.requestCtrl = requestCtrl;
        this.catalogRepo = catalogRepo;

        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1040, 680);
        setMinimumSize(new Dimension(860, 580));
        setLocationRelativeTo(null);
        setLayout(new BorderLayout());
        getContentPane().setBackground(UIUtils.bgCanvas());

        Image appIcon = UIUtils.loadImage("resources/FoundYa_Design_Assets/FoundYa_App_Icon_512.png");
        if (appIcon != null) setIconImage(appIcon);

        // Always load the exact metallic FY transparent logo supplied by the user
        logoEmblem = UIUtils.loadImage("resources/FoundYa_Design_Assets/FoundYa_FY_Logo_Transparent.png");

        initUI();
        installResponsiveListeners();
        updateSessionUI();
        applyDetailLevel(computeDetailLevel());
        applyTheme();
    }

    private void initUI() {
        JPanel headerPanel = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int w = getWidth(), h = getHeight();
                g2.setPaint(new GradientPaint(0, 0, UIUtils.DEEP_NAVY, w, 0, UIUtils.SECONDARY_NAVY));
                g2.fillRect(0, 0, w, h - 2);
                g2.setColor(UIUtils.CHAMPAGNE_GOLD);
                g2.fillRect(0, h - 2, w, 2);
                g2.dispose();
            }
        };
        headerPanel.setOpaque(false);
        headerPanel.setPreferredSize(new Dimension(1040, 66));

        // -----------------------------------------------------------------
        // WEST: Crisp Metallic FY Emblem + Progressive Wordmark / Caption
        // -----------------------------------------------------------------
        JPanel brandBox = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 4));
        brandBox.setOpaque(false);

        if (logoEmblem != null) {
            JComponent emblemView = new JComponent() {
                private BufferedImage cachedScaled;
                private int lastW = -1, lastH = -1;

                @Override
                protected void paintComponent(Graphics g) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    double scaleX = Math.max(1.0, g2.getTransform().getScaleX());
                    int targetH = 30;
                    int targetW = Math.max(30, (int) Math.round((double) logoEmblem.getWidth() * targetH / logoEmblem.getHeight()));
                    int dw = (int) Math.round(targetW * scaleX);
                    int dh = (int) Math.round(targetH * scaleX);
                    if (cachedScaled == null || lastW != dw || lastH != dh) {
                        cachedScaled = UIUtils.smoothScale(logoEmblem, dw, dh);
                        lastW = dw;
                        lastH = dh;
                    }
                    g2.drawImage(cachedScaled, 0, (getHeight() - targetH) / 2, targetW, targetH, null);
                    g2.dispose();
                }

                @Override
                public Dimension getPreferredSize() {
                    int targetH = 30;
                    int targetW = Math.max(30, (int) Math.round((double) logoEmblem.getWidth() * targetH / logoEmblem.getHeight()));
                    return new Dimension(targetW, 34);
                }
            };
            brandBox.add(emblemView);
        }

        Map<TextAttribute, Object> tracking = new HashMap<>();
        tracking.put(TextAttribute.TRACKING, 0.16f);
        brandWordmark = new JLabel("FOUNDYA");
        brandWordmark.setFont(new Font("Georgia", Font.BOLD, 17).deriveFont(tracking));
        brandWordmark.setForeground(Color.WHITE);
        brandWordmark.setVisible(false);
        brandBox.add(brandWordmark);

        brandTagPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
        brandTagPanel.setOpaque(false);
        JComponent vertGold = new JComponent() {
            @Override
            protected void paintComponent(Graphics g) {
                g.setColor(new Color(0xD6, 0xAD, 0x61, 175));
                g.fillRect(0, 0, 1, getHeight());
            }
        };
        vertGold.setPreferredSize(new Dimension(1, 18));
        JLabel captionLbl = new JLabel("Item Matching & Detection");
        captionLbl.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        captionLbl.setForeground(new Color(0xC2, 0xD3, 0xE8));
        brandTagPanel.add(vertGold);
        brandTagPanel.add(captionLbl);
        brandTagPanel.setVisible(false);
        brandBox.add(brandTagPanel);

        // -----------------------------------------------------------------
        // CENTER: Capsule Navigation Bar (Symbols-Only in COMPACT)
        // -----------------------------------------------------------------
        JPanel capsule = new JPanel(new FlowLayout(FlowLayout.CENTER, 4, 4)) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
                int w = getWidth(), h = getHeight();
                g2.setColor(new Color(0x05, 0x13, 0x28, 195));
                g2.fill(new RoundRectangle2D.Double(0.5, 0.5, w - 1.0, h - 1.0, h, h));
                g2.setStroke(new BasicStroke(1.1f));
                g2.setColor(new Color(0x2B, 0x4C, 0x74));
                g2.draw(new RoundRectangle2D.Double(0.75, 0.75, w - 1.5, h - 1.5, h, h));
                g2.dispose();
            }
        };
        capsule.setOpaque(false);
        capsule.setBorder(new EmptyBorder(0, 3, 0, 3));

        navLostFoundBtn = new NavPillButton("Lost & Found", TAB_LOST_FOUND, UIUtils::renderSearchIcon);
        navRequestBoardBtn = new NavPillButton("Request Board", TAB_REQUEST_BOARD, UIUtils::renderClipboardIcon);
        navAdminBtn = new NavPillButton("Admin Center", TAB_ADMIN, UIUtils::renderShieldIcon);
        navAdminBtn.setVisible(false);

        capsule.add(navLostFoundBtn);
        capsule.add(navRequestBoardBtn);
        capsule.add(navAdminBtn);

        // -----------------------------------------------------------------
        // EAST: Clickable Profile Dropdown + Bell Superscript + Sign Out
        // -----------------------------------------------------------------
        JPanel rightBox = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        rightBox.setOpaque(false);

        profileBtn = new ProfileChipButton();
        profileBtn.addActionListener(e -> showProfileMenu());

        themeToggleBtn = createThemeToggleButton();
        themeToggleBtn.addActionListener(e -> toggleTheme());

        notifBtn = createNotificationButton();
        notifBtn.addActionListener(e -> openNotifications());

        authBtn = AppWidgets.createActionButton("Sign Out", ButtonVariant.GHOST_DARK, UIUtils::renderLogoutIcon);
        authBtn.addActionListener(e -> {
            if (SessionContext.isLoggedIn()) {
                handleLogout();
            } else {
                openLoginDialog();
            }
        });

        rightBox.add(profileBtn);
        rightBox.add(themeToggleBtn);
        rightBox.add(notifBtn);
        rightBox.add(authBtn);

        headerPanel.setLayout(new HeaderLayout(brandBox, capsule, rightBox));
        headerPanel.add(brandBox);
        headerPanel.add(capsule);
        headerPanel.add(rightBox);
        add(headerPanel, BorderLayout.NORTH);

        // -----------------------------------------------------------------
        // WORKSPACE CONTENT DECK
        // -----------------------------------------------------------------
        contentCards = new CardLayout();
        contentDeck = new JPanel(contentCards);
        contentDeck.setBackground(UIUtils.IVORY_WHITE);

        lostAndFoundPanel = new LostAndFoundPanel(this, itemCtrl, claimCtrl, catalogRepo, this::refreshNotificationCounterOnly);
        requestBoardPanel = new RequestBoardPanel(this, requestCtrl, catalogRepo, this::refreshNotificationCounterOnly);
        adminPanel = new AdminPanel(this, itemCtrl, claimCtrl, investigationCtrl, accountCtrl, this::refreshCrossPanelState);

        contentDeck.add(lostAndFoundPanel, TAB_LOST_FOUND);
        contentDeck.add(requestBoardPanel, TAB_REQUEST_BOARD);
        contentDeck.add(adminPanel, TAB_ADMIN);

        add(contentDeck, BorderLayout.CENTER);
    }

    /** Custom 3-zone header layout that guarantees zero overlap between West, Center, and East. */
    private static final class HeaderLayout implements LayoutManager {
        private final Component west, center, east;

        HeaderLayout(Component west, Component center, Component east) {
            this.west = west;
            this.center = center;
            this.east = east;
        }

        @Override public void addLayoutComponent(String name, Component comp) {}
        @Override public void removeLayoutComponent(Component comp) {}
        @Override public Dimension preferredLayoutSize(Container p) { return new Dimension(1040, 66); }
        @Override public Dimension minimumLayoutSize(Container p) { return new Dimension(680, 66); }

        @Override
        public void layoutContainer(Container p) {
            int w = p.getWidth();
            int h = p.getHeight() - 2; // 2px bottom gold divider
            int padX = 16;

            Dimension wd = west.getPreferredSize();
            Dimension cd = center.getPreferredSize();
            Dimension ed = east.getPreferredSize();

            int wy = (h - wd.height) / 2;
            west.setBounds(padX, wy, wd.width, wd.height);

            int eastX = Math.max(padX + wd.width + 8, w - padX - ed.width);
            int ey = (h - ed.height) / 2;
            east.setBounds(eastX, ey, ed.width, ed.height);

            int minCenterX = padX + wd.width + 10;
            int maxCenterRight = eastX - 10;
            int availW = Math.max(0, maxCenterRight - minCenterX);
            int cw = Math.min(cd.width, availW);
            int idealX = (w - cw) / 2;
            int cx = Math.max(minCenterX, Math.min(maxCenterRight - cw, idealX));
            int cy = (h - cd.height) / 2;
            center.setBounds(cx, cy, cw, cd.height);
        }
    }

    private final class NavPillButton extends JButton {
        private final String baseText;
        private final String tabKey;
        private final UIUtils.IconPainter iconPainter;
        private boolean iconOnly = false;

        NavPillButton(String text, String tabKey, UIUtils.IconPainter iconPainter) {
            super(text);
            this.baseText = text;
            this.tabKey = tabKey;
            this.iconPainter = iconPainter;
            setFont(new Font("Segoe UI", Font.BOLD, 12));
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setOpaque(false);
            setCursor(new Cursor(Cursor.HAND_CURSOR));
            setToolTipText(text);
            addActionListener(e -> switchSection(tabKey));
        }

        void setIconOnly(boolean iconOnly) {
            this.iconOnly = iconOnly;
            revalidate();
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);

            int w = getWidth(), h = getHeight();
            boolean active = tabKey.equals(activeTab);
            boolean hover = getModel().isRollover();

            if (active) {
                g2.setPaint(new GradientPaint(0, 0, new Color(0x1D, 0x45, 0x78), 0, h, new Color(0x13, 0x32, 0x5C)));
                g2.fill(new RoundRectangle2D.Double(0.5, 0.5, w - 1.0, h - 1.0, h, h));
                g2.setStroke(new BasicStroke(1.2f));
                g2.setColor(UIUtils.CHAMPAGNE_GOLD);
                g2.draw(new RoundRectangle2D.Double(0.75, 0.75, w - 1.5, h - 1.5, h, h));
            } else if (hover) {
                g2.setColor(new Color(0x14, 0x33, 0x5A));
                g2.fill(new RoundRectangle2D.Double(0.5, 0.5, w - 1.0, h - 1.0, h, h));
            }

            Color fg = active ? Color.WHITE : new Color(0xBA, 0xCD, 0xE3);
            Color iconCol = active ? UIUtils.CHAMPAGNE_GOLD : fg;

            if (iconOnly) {
                int iconSize = 16;
                iconPainter.paint(g2, (w - iconSize) / 2, (h - iconSize) / 2, iconSize, iconCol);
            } else {
                g2.setFont(getFont());
                FontMetrics fm = g2.getFontMetrics();
                int iconSize = 15, gap = 7;
                int total = iconSize + gap + fm.stringWidth(baseText);
                int sx = (w - total) / 2;
                iconPainter.paint(g2, sx, (h - iconSize) / 2, iconSize, iconCol);
                g2.setColor(fg);
                g2.drawString(baseText, sx + iconSize + gap, (h - fm.getHeight()) / 2 + fm.getAscent());
            }
            g2.dispose();
        }

        @Override
        public Dimension getPreferredSize() {
            if (iconOnly) return new Dimension(42, 34);
            FontMetrics fm = getFontMetrics(getFont());
            return new Dimension(fm.stringWidth(baseText) + 46, 34);
        }

        @Override
        public Dimension getMinimumSize() {
            return getPreferredSize();
        }
    }

    private final class ProfileChipButton extends JButton {
        private DetailLevel level = DetailLevel.COMPACT;

        ProfileChipButton() {
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setOpaque(false);
            setCursor(new Cursor(Cursor.HAND_CURSOR));
        }

        void setDetailLevel(DetailLevel level) {
            this.level = level;
            revalidate();
            repaint();
        }

        private String ellipsize(FontMetrics fm, String s, int maxW) {
            if (s == null) return "";
            if (fm.stringWidth(s) <= maxW) return s;
            String ell = "...";
            int len = s.length();
            while (len > 1 && fm.stringWidth(s.substring(0, len) + ell) > maxW) {
                len--;
            }
            return s.substring(0, len) + ell;
        }

        @Override
        public Dimension getPreferredSize() {
            User u = SessionContext.getCurrentUser();
            if (level == DetailLevel.COMPACT || u == null) {
                return new Dimension(56, 36);
            }
            FontMetrics nameFm = getFontMetrics(new Font("Segoe UI", Font.BOLD, 12));
            String nameStr = ellipsize(nameFm, u.getName(), 145);
            int w = 8 + 24 + 8 + nameFm.stringWidth(nameStr);
            if (level == DetailLevel.FULL) {
                FontMetrics codeFm = getFontMetrics(new Font("Segoe UI", Font.PLAIN, 11));
                w += 6 + codeFm.stringWidth("(" + u.getAccountCode() + ")");
            }
            String roleStr = u.isAdmin() ? "ADMIN" : "USER";
            FontMetrics roleFm = getFontMetrics(new Font("Segoe UI", Font.BOLD, 10));
            w += 8 + (roleFm.stringWidth(roleStr) + 14) + 6 + 14 + 8;
            return new Dimension(w, 36);
        }

        @Override
        public Dimension getMinimumSize() {
            return getPreferredSize();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);

            int w = getWidth(), h = getHeight();
            ButtonModel m = getModel();
            boolean hover = m.isRollover();
            boolean pressed = m.isPressed();

            g2.setColor(pressed ? new Color(0x18, 0x3B, 0x67) : hover ? new Color(0x14, 0x33, 0x5B) : new Color(0x0B, 0x22, 0x40));
            g2.fill(new RoundRectangle2D.Double(0.5, 0.5, w - 1.0, h - 1.0, 10, 10));
            g2.setStroke(new BasicStroke(1.1f));
            g2.setColor(hover ? UIUtils.CHAMPAGNE_GOLD : new Color(0x2F, 0x52, 0x7C));
            g2.draw(new RoundRectangle2D.Double(0.75, 0.75, w - 1.5, h - 1.5, 10, 10));

            User u = SessionContext.getCurrentUser();
            AppWidgets.paintCircularAvatar(g2, 7, 6, 24, u, cachedAvatar, UIUtils.CHAMPAGNE_GOLD);

            if (level == DetailLevel.COMPACT || u == null) {
                UIUtils.renderChevronDownIcon(g2, w - 19, (h - 12) / 2, 12,
                        hover ? UIUtils.CHAMPAGNE_GOLD : new Color(0xC2, 0xD3, 0xE8));
                g2.dispose();
                return;
            }

            int x = 39;
            Font nameFont = new Font("Segoe UI", Font.BOLD, 12);
            g2.setFont(nameFont);
            FontMetrics nfm = g2.getFontMetrics();
            String dispName = ellipsize(nfm, u.getName(), 145);
            g2.setColor(Color.WHITE);
            g2.drawString(dispName, x, (h - nfm.getHeight()) / 2 + nfm.getAscent());
            x += nfm.stringWidth(dispName);

            if (level == DetailLevel.FULL) {
                x += 6;
                Font codeFont = new Font("Segoe UI", Font.PLAIN, 11);
                g2.setFont(codeFont);
                FontMetrics cfm = g2.getFontMetrics();
                String code = "(" + u.getAccountCode() + ")";
                g2.setColor(new Color(0xB8, 0xCC, 0xE2));
                g2.drawString(code, x, (h - cfm.getHeight()) / 2 + cfm.getAscent());
                x += cfm.stringWidth(code);
            }

            x += 8;
            String roleStr = u.isAdmin() ? "ADMIN" : "USER";
            Font roleFont = new Font("Segoe UI", Font.BOLD, 10);
            g2.setFont(roleFont);
            FontMetrics rfm = g2.getFontMetrics();
            int rw = rfm.stringWidth(roleStr) + 14;
            int rh = 19;
            int ry = (h - rh) / 2;
            g2.setColor(u.isAdmin() ? UIUtils.CHAMPAGNE_GOLD : new Color(0x2B, 0x5B, 0x94));
            g2.fill(new RoundRectangle2D.Double(x, ry, rw, rh, 8, 8));
            g2.setColor(u.isAdmin() ? UIUtils.DEEP_NAVY : Color.WHITE);
            g2.drawString(roleStr, x + 7, ry + (rh - rfm.getHeight()) / 2 + rfm.getAscent());

            UIUtils.renderChevronDownIcon(g2, w - 20, (h - 12) / 2, 12,
                    hover ? UIUtils.CHAMPAGNE_GOLD : new Color(0xC2, 0xD3, 0xE8));
            g2.dispose();
        }
    }

    private JButton createNotificationButton() {
        JButton btn = new JButton() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);

                int w = getWidth(), h = getHeight();
                ButtonModel m = getModel();
                boolean enabled = isEnabled();
                boolean hover = enabled && m.isRollover();
                boolean pressed = enabled && m.isPressed();

                Color bg = pressed ? new Color(0x1E, 0x45, 0x76)
                        : hover ? new Color(0x1A, 0x3D, 0x6A)
                        : new Color(0x11, 0x2B, 0x4E);
                g2.setColor(bg);
                g2.fill(new RoundRectangle2D.Double(0.5, 0.5, w - 1.0, h - 1.0, 10, 10));
                g2.setStroke(new BasicStroke(1.1f));
                g2.setColor(hover ? UIUtils.CHAMPAGNE_GOLD : new Color(0x3B, 0x59, 0x82));
                g2.draw(new RoundRectangle2D.Double(0.75, 0.75, w - 1.5, h - 1.5, 10, 10));

                // Draw crisp Bell centered slightly left-down if unread pill is present
                int iconSize = 18;
                int bx = unreadCount > 0 ? (w - iconSize) / 2 - 4 : (w - iconSize) / 2;
                int by = (h - iconSize) / 2 + (unreadCount > 0 ? 1 : 0);
                UIUtils.renderBellIcon(g2, bx, by, iconSize, enabled ? Color.WHITE : new Color(0x94, 0xA3, 0xB8));

                if (unreadCount > 0 && enabled) {
                    String txt = unreadCount > 99 ? "99+" : String.valueOf(unreadCount);
                    g2.setFont(new Font("Segoe UI", Font.BOLD, 10));
                    FontMetrics fm = g2.getFontMetrics();
                    int pw = Math.max(16, fm.stringWidth(txt) + 8);
                    int ph = 15;
                    int px = w - pw - 4;
                    int py = 4;

                    g2.setColor(bg);
                    g2.fill(new RoundRectangle2D.Double(px - 1.5, py - 1.5, pw + 3.0, ph + 3.0, ph + 3.0, ph + 3.0));
                    g2.setColor(UIUtils.CHAMPAGNE_GOLD);
                    g2.fill(new RoundRectangle2D.Double(px, py, pw, ph, ph, ph));
                    g2.setColor(UIUtils.DEEP_NAVY);
                    g2.drawString(txt, px + (pw - fm.stringWidth(txt)) / 2, py + (ph - fm.getHeight()) / 2 + fm.getAscent());
                }
                g2.dispose();
            }

            @Override
            public Dimension getPreferredSize() {
                return new Dimension(unreadCount > 9 ? 50 : 44, 36);
            }

            @Override
            public Dimension getMinimumSize() {
                return getPreferredSize();
            }
        };
        btn.setContentAreaFilled(false);
        btn.setBorderPainted(false);
        btn.setFocusPainted(false);
        btn.setOpaque(false);
        btn.setCursor(new Cursor(Cursor.HAND_CURSOR));
        return btn;
    }

    private JButton createThemeToggleButton() {
        JButton btn = new JButton() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
                int w = getWidth(), h = getHeight();
                ButtonModel m = getModel();
                boolean hover = m.isRollover();
                boolean pressed = m.isPressed();
                boolean dark = UIUtils.isDarkMode();

                Color bg = pressed ? new Color(0x1E, 0x45, 0x76)
                        : hover ? new Color(0x1A, 0x3D, 0x6A)
                        : new Color(0x11, 0x2B, 0x4E);
                g2.setColor(bg);
                g2.fill(new RoundRectangle2D.Double(0.5, 0.5, w - 1.0, h - 1.0, 10, 10));
                g2.setStroke(new BasicStroke(1.1f));
                g2.setColor(hover ? UIUtils.CHAMPAGNE_GOLD : new Color(0x3B, 0x59, 0x82));
                g2.draw(new RoundRectangle2D.Double(0.75, 0.75, w - 1.5, h - 1.5, 10, 10));

                int iconSize = 17;
                int ix = (w - iconSize) / 2;
                int iy = (h - iconSize) / 2;
                Color iconCol = dark ? UIUtils.CHAMPAGNE_GOLD : (hover ? UIUtils.CHAMPAGNE_GOLD : Color.WHITE);
                if (dark) {
                    UIUtils.renderSunIcon(g2, ix, iy, iconSize, iconCol);
                } else {
                    UIUtils.renderMoonIcon(g2, ix, iy, iconSize, iconCol);
                }
                g2.dispose();
            }

            @Override public Dimension getPreferredSize() { return new Dimension(38, 36); }
            @Override public Dimension getMinimumSize() { return getPreferredSize(); }
        };
        btn.setContentAreaFilled(false);
        btn.setBorderPainted(false);
        btn.setFocusPainted(false);
        btn.setOpaque(false);
        btn.setCursor(new Cursor(Cursor.HAND_CURSOR));
        btn.setToolTipText(UIUtils.isDarkMode() ? "Switch to Light Mode" : "Switch to Dark Mode");
        return btn;
    }

    public void toggleTheme() {
        UIUtils.toggleDarkMode();
        applyTheme();
    }

    public void applyTheme() {
        getContentPane().setBackground(UIUtils.bgCanvas());
        if (contentDeck != null) {
            contentDeck.setBackground(UIUtils.bgCanvas());
        }
        if (themeToggleBtn != null) {
            themeToggleBtn.setToolTipText(UIUtils.isDarkMode() ? "Switch to Light Mode" : "Switch to Dark Mode");
            themeToggleBtn.repaint();
        }
        if (lostAndFoundPanel != null) lostAndFoundPanel.applyTheme();
        if (requestBoardPanel != null) requestBoardPanel.applyTheme();
        if (adminPanel != null) adminPanel.applyTheme();
        revalidate();
        repaint();
    }

    private void showProfileMenu() {
        User u = SessionContext.getCurrentUser();
        if (u == null) {
            openLoginDialog();
            return;
        }

        JPopupMenu menu = buildProfileMenu(u);
        int popupW = Math.max(profileBtn.getWidth(), 262);
        int showX = Math.min(0, profileBtn.getWidth() - popupW);
        menu.show(profileBtn, showX, profileBtn.getHeight() + 6);
    }

    public JPopupMenu buildProfileMenu(User u) {
        Color surfBg = UIUtils.bgSurface();
        JPopupMenu menu = new JPopupMenu();
        menu.setUI(new BasicPopupMenuUI());
        menu.setOpaque(true);
        menu.setBackground(surfBg);
        Color outerBorder = UIUtils.isDarkMode() ? new Color(0x2B, 0x4C, 0x73) : UIUtils.borderCard();
        menu.setBorder(new LineBorder(outerBorder, 1, false));

        JPanel container = new JPanel();
        container.setLayout(new BoxLayout(container, BoxLayout.Y_AXIS));
        container.setOpaque(true);
        container.setBackground(surfBg);
        container.setBorder(new EmptyBorder(8, 8, 8, 8));

        // Non-clickable rich identity summary card
        JPanel miniCard = new JPanel(new BorderLayout(10, 2));
        miniCard.setOpaque(true);
        miniCard.setBackground(UIUtils.bgSurfaceSubtle());
        miniCard.setBorder(new CompoundBorder(
                new LineBorder(UIUtils.borderDivider(), 1, true),
                new EmptyBorder(8, 10, 8, 12)
        ));
        miniCard.setAlignmentX(Component.LEFT_ALIGNMENT);
        miniCard.setMaximumSize(new Dimension(Integer.MAX_VALUE, 58));

        JComponent miniAvatar = new JComponent() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                AppWidgets.paintCircularAvatar(g2, 0, 0, 34, u, cachedAvatar, UIUtils.CHAMPAGNE_GOLD);
                g2.dispose();
            }
        };
        miniAvatar.setPreferredSize(new Dimension(34, 34));
        miniCard.add(miniAvatar, BorderLayout.WEST);

        JPanel infoCol = new JPanel();
        infoCol.setLayout(new BoxLayout(infoCol, BoxLayout.Y_AXIS));
        infoCol.setOpaque(false);
        JLabel nm = new JLabel(u.getName());
        nm.setFont(new Font("Segoe UI", Font.BOLD, 12));
        nm.setForeground(UIUtils.textPrimary());
        JLabel em = new JLabel(u.getEmail() + "  •  " + u.getAccountCode());
        em.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        em.setForeground(UIUtils.textSecondary());
        infoCol.add(nm);
        infoCol.add(em);
        miniCard.add(infoCol, BorderLayout.CENTER);

        container.add(miniCard);
        container.add(Box.createVerticalStrut(6));

        Color itemFg = UIUtils.textAccent();
        container.add(createPopupActionRow(menu, "My Profile", UIUtils::renderUserIcon, itemFg, () -> openProfileDialog(0)));
        container.add(createPopupActionRow(menu, "Activity History", UIUtils::renderClipboardIcon, itemFg, () -> openProfileDialog(1)));
        container.add(createPopupActionRow(menu, "Account Settings", UIUtils::renderSettingsIcon, itemFg, () -> openProfileDialog(2)));

        boolean dark = UIUtils.isDarkMode();
        container.add(createPopupActionRow(
                menu,
                dark ? "Switch to Light Mode" : "Switch to Dark Mode",
                dark ? UIUtils::renderSunIcon : UIUtils::renderMoonIcon,
                itemFg,
                this::toggleTheme
        ));

        JPanel dividerWrap = new JPanel(new BorderLayout());
        dividerWrap.setOpaque(true);
        dividerWrap.setBackground(surfBg);
        dividerWrap.setBorder(new EmptyBorder(5, 4, 5, 4));
        dividerWrap.setAlignmentX(Component.LEFT_ALIGNMENT);
        dividerWrap.setMaximumSize(new Dimension(Integer.MAX_VALUE, 11));
        JPanel line = new JPanel();
        line.setPreferredSize(new Dimension(1, 1));
        line.setOpaque(true);
        line.setBackground(UIUtils.borderDivider());
        dividerWrap.add(line, BorderLayout.CENTER);
        container.add(dividerWrap);

        Color dangerRed = UIUtils.isDarkMode() ? UIUtils.badgeRedText() : new Color(0xB9, 0x1C, 0x1C);
        container.add(createPopupActionRow(menu, "Sign Out", UIUtils::renderLogoutIcon, dangerRed, this::handleLogout));

        menu.add(container);
        return menu;
    }

    private static JButton createPopupActionRow(JPopupMenu menu, String text, UIUtils.IconPainter iconPainter, Color fg, Runnable onClick) {
        JButton row = new JButton(text) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                int w = getWidth(), h = getHeight();
                ButtonModel m = getModel();
                if (m.isRollover() || m.isPressed()) {
                    g2.setColor(UIUtils.bgPillHover());
                    g2.fill(new RoundRectangle2D.Double(0, 0, w, h, 8, 8));
                }
                if (iconPainter != null) {
                    iconPainter.paint(g2, 12, (h - 15) / 2, 15, fg);
                }
                g2.setFont(getFont());
                FontMetrics fm = g2.getFontMetrics();
                g2.setColor(fg);
                g2.drawString(getText(), 37, (h - fm.getHeight()) / 2 + fm.getAscent());
                g2.dispose();
            }
        };
        row.setFont(new Font("Segoe UI", Font.BOLD, 12));
        row.setForeground(fg);
        row.setContentAreaFilled(false);
        row.setBorderPainted(false);
        row.setFocusPainted(false);
        row.setOpaque(false);
        row.setHorizontalAlignment(SwingConstants.LEFT);
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        row.setPreferredSize(new Dimension(246, 36));
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        row.setCursor(new Cursor(Cursor.HAND_CURSOR));
        row.addActionListener(e -> {
            if (menu != null) menu.setVisible(false);
            if (onClick != null) onClick.run();
        });
        return row;
    }

    private void openProfileDialog(int initialTabIndex) {
        if (!SessionContext.isLoggedIn()) return;
        ProfileSettingsDialog dlg = new ProfileSettingsDialog(
                this,
                accountCtrl,
                itemCtrl,
                catalogRepo,
                initialTabIndex,
                this::refreshUserAvatarAndSession
        );
        dlg.setVisible(true);
    }

    private void refreshUserAvatarAndSession() {
        User u = SessionContext.getCurrentUser();
        cachedAvatar = (u != null) ? AppWidgets.loadUserAvatar(u.getId()) : null;
        updateSessionUI();
    }

    private void installResponsiveListeners() {
        addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                syncDetailLevel();
            }
        });
        addWindowStateListener(e -> SwingUtilities.invokeLater(this::syncDetailLevel));
    }

    public DetailLevel computeDetailLevel() {
        boolean maximized = (getExtendedState() & Frame.MAXIMIZED_BOTH) == Frame.MAXIMIZED_BOTH;
        int w = getWidth();
        if (maximized || w >= 1380) return DetailLevel.FULL;
        if (w >= 1180) return DetailLevel.MEDIUM;
        return DetailLevel.COMPACT;
    }

    public void syncDetailLevel() {
        applyDetailLevel(computeDetailLevel());
    }

    public void applyDetailLevel(DetailLevel level) {
        if (level == null) return;
        this.currentDetailLevel = level;
        boolean compact = (level == DetailLevel.COMPACT);
        boolean showTagline = (level == DetailLevel.FULL && getWidth() >= 1460);

        brandWordmark.setVisible(!compact);
        brandTagPanel.setVisible(showTagline);

        navLostFoundBtn.setIconOnly(compact);
        navRequestBoardBtn.setIconOnly(compact);
        navAdminBtn.setIconOnly(compact);

        profileBtn.setDetailLevel(level);
        authBtn.setIconOnly(compact);

        if (lostAndFoundPanel != null) lostAndFoundPanel.applyDetailLevel(level);
        if (requestBoardPanel != null) requestBoardPanel.applyDetailLevel(level);
        if (adminPanel != null) adminPanel.applyDetailLevel(level);

        revalidate();
        repaint();
    }

    public DetailLevel getCurrentDetailLevel() {
        return currentDetailLevel;
    }

    public void switchSection(String tabKey) {
        if (TAB_ADMIN.equals(tabKey) && !SessionContext.isAdmin()) {
            tabKey = TAB_LOST_FOUND;
        }
        this.activeTab = tabKey;
        contentCards.show(contentDeck, tabKey);
        navLostFoundBtn.repaint();
        navRequestBoardBtn.repaint();
        navAdminBtn.repaint();
    }

    public void updateSessionUI() {
        User u = SessionContext.getCurrentUser();
        if (u != null) {
            cachedAvatar = AppWidgets.loadUserAvatar(u.getId());
            profileBtn.setToolTipText(u.getName() + " (" + u.getAccountCode() + ") — Click for Profile & Settings");
            navAdminBtn.setVisible(u.isAdmin());
            if (!u.isAdmin() && TAB_ADMIN.equals(activeTab)) {
                switchSection(TAB_LOST_FOUND);
            }
            authBtn.setText("Sign Out");
            refreshNotificationCounterOnly();
        } else {
            cachedAvatar = null;
            profileBtn.setToolTipText("Guest Session");
            navAdminBtn.setVisible(false);
            if (TAB_ADMIN.equals(activeTab)) {
                switchSection(TAB_LOST_FOUND);
            }
            authBtn.setText("Sign In");
            unreadCount = 0;
            notifBtn.setEnabled(false);
            notifBtn.repaint();
        }

        profileBtn.revalidate();
        profileBtn.repaint();
        lostAndFoundPanel.refreshItems();
        requestBoardPanel.refreshRequests();
        adminPanel.refreshAll();
        applyDetailLevel(computeDetailLevel());
    }

    private void refreshNotificationCounterOnly() {
        User u = SessionContext.getCurrentUser();
        if (u == null) return;
        try {
            unreadCount = catalogRepo.getUnreadNotificationCount(u.getId());
            notifBtn.setEnabled(true);
            notifBtn.setToolTipText(unreadCount + " unread notification(s)");
            notifBtn.revalidate();
            notifBtn.repaint();
        } catch (Exception ignored) {}
    }

    private void refreshCrossPanelState() {
        lostAndFoundPanel.refreshItems();
        requestBoardPanel.refreshRequests();
        refreshNotificationCounterOnly();
    }

    private void handleLogout() {
        accountCtrl.logout();
        switchSection(TAB_LOST_FOUND);
        openLoginDialog();
    }

    private void openLoginDialog() {
        this.setEnabled(false);
        this.setVisible(false);
        try {
            LoginRegisterFrame win = new LoginRegisterFrame(accountCtrl, null);
            win.showAndWait();
            if (!win.isAuthenticated() || !SessionContext.isLoggedIn()) {
                dispose();
                System.exit(0);
            }
            updateSessionUI();
        } finally {
            if (SessionContext.isLoggedIn()) {
                this.setEnabled(true);
                this.setVisible(true);
                this.toFront();
                this.requestFocus();
                syncDetailLevel();
            }
        }
    }

    private void openNotifications() {
        if (!SessionContext.isLoggedIn()) return;
        NotificationDialog dlg = new NotificationDialog(this, catalogRepo, this::refreshNotificationCounterOnly);
        dlg.setVisible(true);
    }
}
