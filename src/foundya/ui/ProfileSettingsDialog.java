package foundya.ui;

import foundya.controller.AccountController;
import foundya.controller.LostItemController;
import foundya.model.*;
import foundya.repository.CatalogRepository;
import foundya.repository.ClaimRepository;
import foundya.repository.LostItemRepository;
import foundya.repository.RequestRepository;
import foundya.service.SessionContext;
import foundya.ui.AppWidgets.ActionButton;
import foundya.ui.AppWidgets.ButtonVariant;
import foundya.ui.AppWidgets.ModernTextField;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableCellRenderer;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.awt.image.ConvolveOp;
import java.awt.image.Kernel;
import java.io.File;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Luxury Gaussian-bokeh framed Profile Overview & Account Settings modal dialog.
 * Allows users to inspect account identity, upload/remove a local profile photo,
 * and update full name, connected email, phone number, and password via AccountController.
 */
@SuppressWarnings("serial")
public class ProfileSettingsDialog extends JDialog {
    private static final int CARD_MAX_W = 980;
    private static final int CARD_MAX_H = 680;
    private static final int CARD_MARGIN = 22;
    private static final int CARD_RADIUS = 24;

    private static BufferedImage sharedBackdrop;

    private final AccountController accountCtrl;
    private final LostItemController itemCtrl;
    private final CatalogRepository catalogRepo;
    private final Runnable onProfileUpdated;

    private User currentUser;
    private BufferedImage avatarImage;
    private BufferedImage bgLeftArtwork;
    private BufferedImage metallicLogo;

    private int activeTabIndex = 0;
    private boolean expanded = false;
    private Rectangle normalBounds;
    private JButton expandBtn;
    private JButton tabProfileBtn;
    private JButton tabHistoryBtn;
    private JButton tabSettingsBtn;
    private CardLayout rightCardLayout;
    private JPanel rightCardStack;

    // Left identity widgets
    private JComponent avatarView;
    private ActionButton removePhotoBtn;
    private JLabel leftNameLabel;
    private JLabel leftCodeBadge;

    // Profile overview labels
    private JLabel ovNameVal;
    private JLabel ovEmailVal;
    private JLabel ovPhoneVal;
    private JLabel ovCodeVal;
    private JLabel ovRoleVal;
    private JLabel ovMemberSinceVal;
    private JLabel ovReportsCountVal;
    private JLabel ovActivityCountVal;
    private JLabel ovAlertsCountVal;

    // Activity history widgets
    private JComboBox<String> historyFilterCombo;
    private ModernTextField historySearchField;
    private JLabel historyCountLbl;
    private DefaultTableModel historyModel;
    private JTable historyTable;
    private JScrollPane historyScroll;
    private final List<HistoryEntry> allHistoryEntries = new ArrayList<>();

    // Account settings form controls
    private JLabel settingsFeedbackLbl;
    private ModernTextField setNameField;
    private ModernTextField setEmailField;
    private ModernTextField setPhoneField;
    private RoundedPassField setCurPassField;
    private RoundedPassField setNewPassField;
    private RoundedPassField setConfPassField;

    public ProfileSettingsDialog(Frame owner,
                                 AccountController accountCtrl,
                                 LostItemController itemCtrl,
                                 CatalogRepository catalogRepo,
                                 boolean openOnSettingsTab,
                                 Runnable onProfileUpdated) {
        this(owner, accountCtrl, itemCtrl, catalogRepo, openOnSettingsTab ? 2 : 0, onProfileUpdated);
    }

    public ProfileSettingsDialog(Frame owner,
                                 AccountController accountCtrl,
                                 LostItemController itemCtrl,
                                 CatalogRepository catalogRepo,
                                 int initialTabIndex,
                                 Runnable onProfileUpdated) {
        super(owner, "FoundYa — Profile & Account Settings", true);
        this.accountCtrl = accountCtrl;
        this.itemCtrl = itemCtrl;
        this.catalogRepo = catalogRepo;
        this.onProfileUpdated = onProfileUpdated;
        this.currentUser = SessionContext.getCurrentUser();
        this.activeTabIndex = (initialTabIndex >= 0 && initialTabIndex <= 2) ? initialTabIndex : 0;

        if (sharedBackdrop == null) {
            sharedBackdrop = buildAmbientBackdrop(1280, 720);
        }
        bgLeftArtwork = UIUtils.loadImage("resources/FoundYa_Design_Assets/FoundYa_Left_Panel_Background.png");
        metallicLogo = UIUtils.loadImage("resources/FoundYa_Design_Assets/FoundYa_FY_Logo_Transparent.png");
        if (currentUser != null) {
            avatarImage = AppWidgets.loadUserAvatar(currentUser.getId());
        }

        Image appIcon = UIUtils.loadImage("resources/FoundYa_Design_Assets/FoundYa_App_Icon_512.png");
        if (appIcon != null) setIconImage(appIcon);

        Rectangle maxB = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        int initW = Math.max(840, Math.min(1020, (int) Math.round(maxB.width * 0.90)));
        int initH = Math.max(580, Math.min(720, (int) Math.round(maxB.height * 0.90)));
        setSize(initW, initH);
        setMinimumSize(new Dimension(800, 560));
        setResizable(true);
        setLocationRelativeTo(owner);

        initUI();
        populateUserData();
        selectTab(this.activeTabIndex);

        addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                if (rightCardStack != null) {
                    rightCardStack.revalidate();
                    rightCardStack.repaint();
                }
            }
        });
    }

    private void initUI() {
        JPanel backdropRoot = new JPanel() {
            private JPanel cardRef;

            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                int w = getWidth(), h = getHeight();
                g2.setColor(UIUtils.DEEP_NAVY);
                g2.fillRect(0, 0, w, h);

                if (w > 0 && h > 0 && sharedBackdrop != null) {
                    g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                    g2.drawImage(sharedBackdrop, 0, 0, w, h, null);

                    float r = (float) (Math.max(w, h) * 0.72);
                    g2.setPaint(new RadialGradientPaint(new Point2D.Float(w / 2f, h / 2f), r,
                            new float[]{0.45f, 1f},
                            new Color[]{new Color(0, 0, 0, 0), new Color(0, 6, 16, 145)}));
                    g2.fillRect(0, 0, w, h);
                }

                if (cardRef != null) {
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    Rectangle b = cardRef.getBounds();
                    for (int i = 20; i >= 4; i -= 4) {
                        g2.setColor(new Color(0, 4, 12, 18));
                        g2.fillRoundRect(b.x - i, b.y - i + 10, b.width + 2 * i, b.height + 2 * i,
                                CARD_RADIUS + 2 * i, CARD_RADIUS + 2 * i);
                    }
                }
                g2.dispose();
            }

            @Override
            public Component add(Component comp) {
                if (comp instanceof JPanel && cardRef == null) cardRef = (JPanel) comp;
                return super.add(comp);
            }
        };

        JPanel floatingCard = new JPanel() {
            @Override
            public void paint(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
                int w = getWidth(), h = getHeight();
                Shape clip = new RoundRectangle2D.Double(0, 0, w, h, CARD_RADIUS, CARD_RADIUS);
                g2.clip(clip);
                super.paint(g2);
                g2.setClip(null);
                g2.setStroke(new BasicStroke(1.6f));
                g2.setColor(new Color(0xD6, 0xAD, 0x61, 200));
                g2.draw(new RoundRectangle2D.Double(0.8, 0.8, w - 1.6, h - 1.6, CARD_RADIUS, CARD_RADIUS));
                g2.dispose();
            }
        };
        floatingCard.setOpaque(false);

        backdropRoot.setLayout(new LayoutManager() {
            @Override public void addLayoutComponent(String name, Component comp) {}
            @Override public void removeLayoutComponent(Component comp) {}
            @Override public Dimension preferredLayoutSize(Container p) { return new Dimension(920, 630); }
            @Override public Dimension minimumLayoutSize(Container p) { return new Dimension(760, 520); }

            @Override
            public void layoutContainer(Container p) {
                int w = p.getWidth(), h = p.getHeight();
                int cw = Math.min(CARD_MAX_W, Math.max(700, w - 2 * CARD_MARGIN));
                int ch = Math.min(CARD_MAX_H, Math.max(480, h - 2 * CARD_MARGIN));
                cw = Math.min(cw, w - 16);
                ch = Math.min(ch, h - 16);
                floatingCard.setBounds((w - cw) / 2, (h - ch) / 2, cw, ch);
            }
        });

        JPanel leftPanel = createLeftIdentityPanel();
        JPanel rightPanel = createRightContentPanel();

        floatingCard.setLayout(new LayoutManager() {
            @Override public void addLayoutComponent(String name, Component comp) {}
            @Override public void removeLayoutComponent(Component comp) {}
            @Override public Dimension preferredLayoutSize(Container p) { return new Dimension(CARD_MAX_W, CARD_MAX_H); }
            @Override public Dimension minimumLayoutSize(Container p) { return new Dimension(700, 480); }

            @Override
            public void layoutContainer(Container p) {
                int w = p.getWidth(), h = p.getHeight();
                int lw = (int) Math.round(Math.max(250, Math.min(315, w * 0.34)));
                leftPanel.setBounds(0, 0, lw, h);
                rightPanel.setBounds(lw, 0, w - lw, h);
            }
        });

        floatingCard.add(leftPanel);
        floatingCard.add(rightPanel);
        backdropRoot.add(floatingCard);
        setContentPane(backdropRoot);
    }

    private JPanel createLeftIdentityPanel() {
        JPanel panel = new JPanel(new GridBagLayout()) {
            private BufferedImage artCache;
            private int artW = -1, artH = -1;

            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                int w = getWidth(), h = getHeight();
                g2.setPaint(new GradientPaint(0, 0, UIUtils.DEEP_NAVY, w, h, UIUtils.SECONDARY_NAVY));
                g2.fillRect(0, 0, w, h);

                if (bgLeftArtwork != null && w > 0 && h > 0) {
                    double s = Math.max(1.0, g2.getTransform().getScaleX());
                    int dw = (int) Math.round(w * s), dh = (int) Math.round(h * s);
                    if (artCache == null || artW != dw || artH != dh) {
                        artCache = coverCrop(bgLeftArtwork, dw, dh);
                        artW = dw;
                        artH = dh;
                    }
                    g2.drawImage(artCache, 0, 0, w, h, null);
                }

                // Soft dark scrim so avatar & name remain effortlessly legible
                g2.setPaint(new GradientPaint(0, 0, new Color(0x06, 0x16, 0x2C, 120), 0, h, new Color(0x06, 0x16, 0x2C, 175)));
                g2.fillRect(0, 0, w, h);

                // Seam shadow against right panel
                g2.setPaint(new GradientPaint(w - 14, 0, new Color(0, 0, 0, 0), w, 0, new Color(0, 0, 0, 85)));
                g2.fillRect(w - 14, 0, 14, h);
                g2.dispose();
            }
        };
        panel.setOpaque(true);

        JPanel stack = new JPanel();
        stack.setLayout(new BoxLayout(stack, BoxLayout.Y_AXIS));
        stack.setOpaque(false);
        stack.setBorder(new EmptyBorder(24, 22, 22, 22));

        // Avatar circle (116 x 116)
        avatarView = new JComponent() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                AppWidgets.paintCircularAvatar(g2, 2, 2, 112, currentUser, avatarImage, UIUtils.CHAMPAGNE_GOLD);
                g2.dispose();
            }
        };
        avatarView.setPreferredSize(new Dimension(116, 116));
        avatarView.setMaximumSize(new Dimension(116, 116));
        avatarView.setMinimumSize(new Dimension(116, 116));
        avatarView.setAlignmentX(Component.CENTER_ALIGNMENT);
        stack.add(avatarView);
        stack.add(Box.createVerticalStrut(12));

        // Photo action buttons
        JPanel photoBtnRow = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 0));
        photoBtnRow.setOpaque(false);
        photoBtnRow.setAlignmentX(Component.CENTER_ALIGNMENT);
        ActionButton uploadBtn = AppWidgets.createActionButton("Upload Photo", ButtonVariant.GHOST_DARK, UIUtils::renderCameraIcon);
        uploadBtn.addActionListener(e -> handleUploadAvatar());
        photoBtnRow.add(uploadBtn);

        removePhotoBtn = AppWidgets.createActionButton("Remove", ButtonVariant.GHOST_DARK, null);
        removePhotoBtn.addActionListener(e -> handleRemoveAvatar());
        photoBtnRow.add(removePhotoBtn);

        stack.add(photoBtnRow);
        stack.add(Box.createVerticalStrut(18));

        // User Name (centered, wraps cleanly across 2 lines without clipping)
        leftNameLabel = new JLabel("", SwingConstants.CENTER);
        leftNameLabel.setFont(new Font("Georgia", Font.BOLD, 18));
        leftNameLabel.setForeground(Color.WHITE);
        leftNameLabel.setMaximumSize(new Dimension(250, 74));
        leftNameLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
        stack.add(leftNameLabel);
        stack.add(Box.createVerticalStrut(10));

        leftCodeBadge = UIUtils.createBadge("FY-26-00000", new Color(0x0B, 0x24, 0x44), UIUtils.CHAMPAGNE_GOLD);
        leftCodeBadge.setAlignmentX(Component.CENTER_ALIGNMENT);
        stack.add(leftCodeBadge);
        stack.add(Box.createVerticalStrut(18));

        // Gold diamond divider matching LoginRegisterFrame
        JComponent diamondDiv = new JComponent() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int w = getWidth(), cy = getHeight() / 2, cx = w / 2;
                g2.setPaint(new LinearGradientPaint(0, cy, cx - 10, cy,
                        new float[]{0f, 1f}, new Color[]{new Color(0xD6, 0xAD, 0x61, 0), UIUtils.CHAMPAGNE_GOLD}));
                g2.drawLine(0, cy, cx - 10, cy);
                g2.setPaint(new LinearGradientPaint(cx + 10, cy, w, cy,
                        new float[]{0f, 1f}, new Color[]{UIUtils.CHAMPAGNE_GOLD, new Color(0xD6, 0xAD, 0x61, 0)}));
                g2.drawLine(cx + 10, cy, w, cy);
                Path2D diamond = new Path2D.Double();
                diamond.moveTo(cx, cy - 5);
                diamond.lineTo(cx + 5, cy);
                diamond.lineTo(cx, cy + 5);
                diamond.lineTo(cx - 5, cy);
                diamond.closePath();
                g2.setColor(UIUtils.CHAMPAGNE_GOLD);
                g2.fill(diamond);
                g2.dispose();
            }
        };
        diamondDiv.setPreferredSize(new Dimension(210, 14));
        diamondDiv.setMaximumSize(new Dimension(210, 14));
        diamondDiv.setAlignmentX(Component.CENTER_ALIGNMENT);
        stack.add(diamondDiv);
        stack.add(Box.createVerticalStrut(16));

        // Subtle metallic FY brand footer mark
        if (metallicLogo != null) {
            JComponent brandMark = new JComponent() {
                private BufferedImage cached;
                @Override
                protected void paintComponent(Graphics g) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    int th = 36;
                    int tw = Math.max(48, (int) Math.round((double) metallicLogo.getWidth() * th / metallicLogo.getHeight()));
                    if (cached == null) {
                        cached = UIUtils.smoothScale(metallicLogo, tw * 2, th * 2);
                    }
                    g2.drawImage(cached, (getWidth() - tw) / 2, 0, tw, th, null);
                    g2.dispose();
                }
            };
            brandMark.setPreferredSize(new Dimension(140, 38));
            brandMark.setMaximumSize(new Dimension(140, 38));
            brandMark.setAlignmentX(Component.CENTER_ALIGNMENT);
            stack.add(brandMark);
        }

        panel.add(stack);
        return panel;
    }

    private JPanel createRightContentPanel() {
        JPanel panel = new JPanel(new BorderLayout()) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int w = getWidth(), h = getHeight();
                g2.setColor(UIUtils.bgCanvas());
                g2.fillRect(0, 0, w, h);

                Path2D sweep = new Path2D.Double();
                sweep.moveTo(w * 0.55, h);
                sweep.curveTo(w * 0.80, h, w * 0.96, h * 0.91, w, h * 0.80);
                sweep.lineTo(w, h);
                sweep.closePath();
                g2.setColor(UIUtils.isDarkMode() ? new Color(0x16, 0x35, 0x5E, 60) : new Color(0x1B, 0x3F, 0x72, 24));
                g2.fill(sweep);

                Path2D ribbon = new Path2D.Double();
                ribbon.moveTo(w * 0.60, h + 2);
                ribbon.curveTo(w * 0.82, h, w * 0.96, h * 0.93, w, h * 0.85);
                g2.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2.setPaint(new GradientPaint(w * 0.60f, h, new Color(0xD6, 0xAD, 0x61, 0),
                        w, h * 0.85f, new Color(0xD6, 0xAD, 0x61, 220)));
                g2.draw(ribbon);
                g2.dispose();
            }
        };
        panel.setOpaque(true);
        panel.setBorder(new EmptyBorder(20, 24, 18, 24));

        // Top Capsule Tab Switcher + Expand Toggle
        JPanel topWrap = new JPanel(new BorderLayout(10, 0));
        topWrap.setOpaque(false);
        topWrap.setBorder(new EmptyBorder(0, 0, 14, 0));

        JPanel pill = new JPanel(new GridLayout(1, 3, 4, 0)) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
                int w = getWidth(), h = getHeight();
                g2.setColor(UIUtils.bgPillTrack());
                g2.fill(new RoundRectangle2D.Double(0.5, 0.5, w - 1.0, h - 1.0, h, h));
                g2.setColor(UIUtils.borderInput());
                g2.draw(new RoundRectangle2D.Double(0.75, 0.75, w - 1.5, h - 1.5, h, h));
                g2.dispose();
            }
        };
        pill.setOpaque(false);
        pill.setPreferredSize(new Dimension(350, 40));
        pill.setBorder(new EmptyBorder(3, 3, 3, 3));

        tabProfileBtn = createCapsuleTabBtn("Overview", 0, UIUtils::renderUserIcon);
        tabHistoryBtn = createCapsuleTabBtn("History", 1, UIUtils::renderClipboardIcon);
        tabSettingsBtn = createCapsuleTabBtn("Settings", 2, UIUtils::renderSettingsIcon);
        tabProfileBtn.addActionListener(e -> selectTab(0));
        tabHistoryBtn.addActionListener(e -> selectTab(1));
        tabSettingsBtn.addActionListener(e -> selectTab(2));
        pill.add(tabProfileBtn);
        pill.add(tabHistoryBtn);
        pill.add(tabSettingsBtn);

        JPanel pillHolder = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        pillHolder.setOpaque(false);
        pillHolder.add(pill);
        topWrap.add(pillHolder, BorderLayout.CENTER);

        expandBtn = createExpandButton();
        JPanel expandHolder = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 4));
        expandHolder.setOpaque(false);
        expandHolder.add(expandBtn);
        topWrap.add(expandHolder, BorderLayout.EAST);

        panel.add(topWrap, BorderLayout.NORTH);

        rightCardLayout = new CardLayout();
        rightCardStack = new JPanel(rightCardLayout);
        rightCardStack.setOpaque(false);
        rightCardStack.add(createProfileOverviewCard(), "OVERVIEW");
        rightCardStack.add(createActivityHistoryCard(), "HISTORY");
        rightCardStack.add(createAccountSettingsCard(), "SETTINGS");
        panel.add(rightCardStack, BorderLayout.CENTER);

        return panel;
    }

    private JButton createExpandButton() {
        JButton btn = new JButton() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
                int w = getWidth(), h = getHeight();
                ButtonModel m = getModel();
                boolean hover = m.isRollover() || m.isPressed();
                g2.setColor(hover ? UIUtils.bgPillHover() : UIUtils.bgPillTrack());
                g2.fill(new RoundRectangle2D.Double(0.5, 0.5, w - 1.0, h - 1.0, 9, 9));
                g2.setStroke(new BasicStroke(1.0f));
                g2.setColor(hover ? UIUtils.borderFocus() : UIUtils.borderInput());
                g2.draw(new RoundRectangle2D.Double(0.5, 0.5, w - 1.0, h - 1.0, 9, 9));

                g2.setColor(hover ? UIUtils.textAccent() : UIUtils.textPrimary());
                g2.setStroke(new BasicStroke(1.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                int cx = w / 2, cy = h / 2;
                if (!expanded) {
                    g2.drawRect(cx - 5, cy - 5, 10, 10);
                    g2.drawLine(cx - 2, cy + 2, cx - 5, cy + 5);
                    g2.drawLine(cx + 2, cy - 2, cx + 5, cy - 5);
                } else {
                    g2.drawRect(cx - 5, cy - 3, 7, 7);
                    g2.drawLine(cx - 2, cy - 5, cx + 5, cy - 5);
                    g2.drawLine(cx + 5, cy - 5, cx + 5, cy + 2);
                }
                g2.dispose();
            }

            @Override public Dimension getPreferredSize() { return new Dimension(32, 32); }
            @Override public Dimension getMinimumSize() { return getPreferredSize(); }
        };
        btn.setContentAreaFilled(false);
        btn.setBorderPainted(false);
        btn.setFocusPainted(false);
        btn.setOpaque(false);
        btn.setCursor(new Cursor(Cursor.HAND_CURSOR));
        btn.setToolTipText("Expand Window");
        btn.addActionListener(e -> toggleExpand());
        return btn;
    }

    private void toggleExpand() {
        if (!expanded) {
            normalBounds = getBounds();
            Rectangle maxB = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
            int ew = Math.min(1260, (int) Math.round(maxB.width * 0.90));
            int eh = Math.min(820, (int) Math.round(maxB.height * 0.90));
            ew = Math.max(ew, 900);
            eh = Math.max(eh, 640);
            int ex = maxB.x + (maxB.width - ew) / 2;
            int ey = maxB.y + (maxB.height - eh) / 2;
            expanded = true;
            setBounds(ex, ey, ew, eh);
            expandBtn.setToolTipText("Restore Window Size");
        } else {
            expanded = false;
            if (normalBounds != null) {
                setBounds(normalBounds);
            } else {
                setSize(980, 680);
                setLocationRelativeTo(getOwner());
            }
            expandBtn.setToolTipText("Expand Window");
        }
        expandBtn.repaint();
        if (rightCardStack != null) {
            rightCardStack.revalidate();
            rightCardStack.repaint();
        }
    }

    private JButton createCapsuleTabBtn(String text, int tabIndex, UIUtils.IconPainter iconPainter) {
        JButton btn = new JButton(text) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                boolean active = (tabIndex == activeTabIndex);
                int w = getWidth(), h = getHeight();
                if (active) {
                    g2.setPaint(new GradientPaint(0, 0, UIUtils.SECONDARY_NAVY, 0, h, UIUtils.DEEP_NAVY));
                    g2.fill(new RoundRectangle2D.Double(0, 0, w, h, h, h));
                } else if (getModel().isRollover()) {
                    g2.setColor(UIUtils.bgPillHover());
                    g2.fill(new RoundRectangle2D.Double(0, 0, w, h, h, h));
                }
                Color fg = active ? Color.WHITE : UIUtils.textAccent();
                g2.setFont(getFont());
                FontMetrics fm = g2.getFontMetrics();
                int iconSize = 14, gap = 6;
                int total = iconSize + gap + fm.stringWidth(text);
                int sx = Math.max(6, (w - total) / 2);
                iconPainter.paint(g2, sx, (h - iconSize) / 2, iconSize, active ? UIUtils.CHAMPAGNE_GOLD : fg);
                g2.setColor(fg);
                g2.drawString(text, sx + iconSize + gap, (h - fm.getHeight()) / 2 + fm.getAscent());
                g2.dispose();
            }
        };
        btn.setFont(new Font("Segoe UI", Font.BOLD, 12));
        btn.setContentAreaFilled(false);
        btn.setFocusPainted(false);
        btn.setBorder(null);
        btn.setCursor(new Cursor(Cursor.HAND_CURSOR));
        return btn;
    }

    private JPanel createProfileOverviewCard() {
        JPanel wrap = new JPanel(new BorderLayout(0, 12));
        wrap.setOpaque(false);

        JPanel body = new JPanel();
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        body.setOpaque(false);

        JLabel head = new JLabel("My Profile");
        head.setFont(new Font("Georgia", Font.BOLD, 24));
        head.setForeground(UIUtils.textPrimary());
        head.setMaximumSize(new Dimension(Integer.MAX_VALUE, 32));
        head.setAlignmentX(Component.LEFT_ALIGNMENT);
        body.add(head);
        body.add(Box.createVerticalStrut(3));

        JLabel sub = new JLabel("<html>Your verified FoundYa account identity and activity summary.</html>");
        sub.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        sub.setForeground(UIUtils.textSecondary());
        JPanel subWrap = new JPanel(new BorderLayout());
        subWrap.setOpaque(false);
        subWrap.setAlignmentX(Component.LEFT_ALIGNMENT);
        subWrap.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        subWrap.add(sub, BorderLayout.CENTER);
        body.add(subWrap);
        body.add(Box.createVerticalStrut(10));
        body.add(AppWidgets.createGoldDivider());
        body.add(Box.createVerticalStrut(14));

        // Details Surface Card
        JPanel infoCard = AppWidgets.createSurfaceCard();
        infoCard.setLayout(new GridBagLayout());
        infoCard.setAlignmentX(Component.LEFT_ALIGNMENT);
        infoCard.setMaximumSize(new Dimension(Integer.MAX_VALUE, 235));

        ovNameVal = new JLabel();
        ovEmailVal = new JLabel();
        ovPhoneVal = new JLabel();
        ovCodeVal = new JLabel();
        ovRoleVal = new JLabel();
        ovMemberSinceVal = new JLabel();

        addOverviewRow(infoCard, 0, "Full Name", ovNameVal);
        addOverviewRow(infoCard, 1, "Connected Email", ovEmailVal);
        addOverviewRow(infoCard, 2, "Phone Number", ovPhoneVal);
        addOverviewRow(infoCard, 3, "Account Code", ovCodeVal);
        addOverviewRow(infoCard, 4, "Account Role", ovRoleVal);
        addOverviewRow(infoCard, 5, "Member Since", ovMemberSinceVal);

        body.add(infoCard);
        body.add(Box.createVerticalStrut(14));

        // Activity Metric Strip (Lost Reports, Claims & Trades, Unread Alerts)
        JPanel metrics = new JPanel(new GridLayout(1, 3, 10, 0));
        metrics.setOpaque(false);
        metrics.setAlignmentX(Component.LEFT_ALIGNMENT);
        metrics.setMaximumSize(new Dimension(Integer.MAX_VALUE, 70));

        ovReportsCountVal = new JLabel("0");
        ovActivityCountVal = new JLabel("0");
        ovAlertsCountVal = new JLabel("0");
        metrics.add(AppWidgets.createMetricCard("Reports", ovReportsCountVal, UIUtils.SECONDARY_NAVY, UIUtils::renderDocumentIcon));
        metrics.add(AppWidgets.createMetricCard("Activity", ovActivityCountVal, UIUtils.GREEN_TEXT, UIUtils::renderClipboardIcon));
        metrics.add(AppWidgets.createMetricCard("Alerts", ovAlertsCountVal, UIUtils.CHAMPAGNE_GOLD, UIUtils::renderBellIcon));
        body.add(metrics);

        wrap.add(body, BorderLayout.CENTER);

        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        footer.setOpaque(false);
        ActionButton closeBtn = AppWidgets.createActionButton("Close", ButtonVariant.SECONDARY, null);
        closeBtn.addActionListener(e -> dispose());
        ActionButton historyBtn = AppWidgets.createActionButton("View Activity History", ButtonVariant.SECONDARY, UIUtils::renderClipboardIcon);
        historyBtn.addActionListener(e -> selectTab(1));
        ActionButton editBtn = AppWidgets.createActionButton("Edit Account Settings", ButtonVariant.PRIMARY, UIUtils::renderSettingsIcon);
        editBtn.addActionListener(e -> selectTab(2));
        footer.add(closeBtn);
        footer.add(historyBtn);
        footer.add(editBtn);
        wrap.add(footer, BorderLayout.SOUTH);

        return wrap;
    }

    private static final class HistoryEntry {
        final String type;
        final String ref;
        final String itemTitle;
        final String details;
        final String status;
        final LocalDateTime timestamp;
        final String dateDisplay;

        HistoryEntry(String type, String ref, String itemTitle, String details, String status, LocalDateTime ts) {
            this.type = type;
            this.ref = ref;
            this.itemTitle = itemTitle != null ? itemTitle : "—";
            this.details = details != null ? details : "—";
            this.status = status != null ? status : "—";
            this.timestamp = ts;
            this.dateDisplay = ts != null ? ts.toLocalDate().toString() : "—";
        }
    }

    private JPanel createActivityHistoryCard() {
        JPanel wrap = new JPanel(new BorderLayout(0, 10));
        wrap.setOpaque(false);

        JPanel headBox = new JPanel();
        headBox.setLayout(new BoxLayout(headBox, BoxLayout.Y_AXIS));
        headBox.setOpaque(false);

        JLabel head = new JLabel("Activity History");
        head.setFont(new Font("Georgia", Font.BOLD, 24));
        head.setForeground(UIUtils.textPrimary());
        head.setMaximumSize(new Dimension(Integer.MAX_VALUE, 32));
        head.setAlignmentX(Component.LEFT_ALIGNMENT);
        headBox.add(head);
        headBox.add(Box.createVerticalStrut(2));

        JLabel sub = new JLabel("<html>Your lost item reports, possession claims, community requests, and trade offers.</html>");
        sub.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        sub.setForeground(UIUtils.textSecondary());
        JPanel subWrap = new JPanel(new BorderLayout());
        subWrap.setOpaque(false);
        subWrap.setAlignmentX(Component.LEFT_ALIGNMENT);
        subWrap.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        subWrap.add(sub, BorderLayout.CENTER);
        headBox.add(subWrap);
        headBox.add(Box.createVerticalStrut(8));
        headBox.add(AppWidgets.createGoldDivider());
        headBox.add(Box.createVerticalStrut(10));

        JPanel filterRow = new JPanel(new BorderLayout(8, 0));
        filterRow.setOpaque(false);
        filterRow.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPanel leftControls = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        leftControls.setOpaque(false);

        historyFilterCombo = new JComboBox<>(new String[]{"All Activity", "Lost Reports", "Claims", "Requests", "Offers & Trades"});
        AppWidgets.styleComboBox(historyFilterCombo);
        historyFilterCombo.setPreferredSize(new Dimension(145, 34));
        historyFilterCombo.addActionListener(e -> applyHistoryFilter());
        leftControls.add(historyFilterCombo);

        historySearchField = new ModernTextField("Filter history...", UIUtils::renderSearchIcon);
        historySearchField.setPreferredSize(new Dimension(190, 34));
        historySearchField.addActionListener(e -> applyHistoryFilter());
        historySearchField.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { applyHistoryFilter(); }
            @Override public void removeUpdate(DocumentEvent e) { applyHistoryFilter(); }
            @Override public void changedUpdate(DocumentEvent e) { applyHistoryFilter(); }
        });
        leftControls.add(historySearchField);

        historyCountLbl = new JLabel("0 records");
        historyCountLbl.setFont(UIUtils.FONT_SMALL);
        historyCountLbl.setForeground(UIUtils.textSecondary());

        filterRow.add(leftControls, BorderLayout.CENTER);
        filterRow.add(historyCountLbl, BorderLayout.EAST);
        headBox.add(filterRow);
        wrap.add(headBox, BorderLayout.NORTH);

        JPanel tableCard = AppWidgets.createSurfaceCard();
        tableCard.setLayout(new BorderLayout());
        tableCard.setBorder(new EmptyBorder(8, 10, 8, 10));

        String[] cols = {"Type", "Ref", "Item / Title", "Details", "Status", "Date"};
        historyModel = new DefaultTableModel(cols, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        historyTable = new JTable(historyModel);
        AppWidgets.styleModernTable(historyTable);
        javax.swing.table.TableColumnModel tcm = historyTable.getColumnModel();
        javax.swing.table.DefaultTableCellRenderer compactCell = new javax.swing.table.DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable tbl, Object val, boolean isSelected, boolean hasFocus, int row, int col) {
                JLabel lbl = (JLabel) super.getTableCellRendererComponent(tbl, val, isSelected, false, row, col);
                lbl.setFont(col == 1 ? new Font("Segoe UI", Font.BOLD, 12) : UIUtils.FONT_REGULAR);
                lbl.setForeground(col == 1 ? UIUtils.textAccent() : UIUtils.textPrimary());
                lbl.setBackground(isSelected ? UIUtils.bgTableSelect() : (row % 2 == 0 ? UIUtils.bgSurface() : UIUtils.bgTableAlt()));
                lbl.setBorder(new EmptyBorder(0, 7, 0, 7));
                lbl.setOpaque(true);
                lbl.setToolTipText(val != null ? val.toString() : null);
                return lbl;
            }
        };
        tcm.getColumn(0).setCellRenderer(historyTypeBadgeRenderer());
        tcm.getColumn(0).setMinWidth(74);
        tcm.getColumn(0).setPreferredWidth(78);
        tcm.getColumn(0).setMaxWidth(90);

        tcm.getColumn(1).setCellRenderer(compactCell);
        tcm.getColumn(1).setMinWidth(82);
        tcm.getColumn(1).setPreferredWidth(86);
        tcm.getColumn(1).setMaxWidth(100);

        tcm.getColumn(2).setCellRenderer(compactCell);
        tcm.getColumn(2).setMinWidth(105);
        tcm.getColumn(2).setPreferredWidth(145);

        tcm.getColumn(3).setCellRenderer(compactCell);
        tcm.getColumn(3).setMinWidth(105);
        tcm.getColumn(3).setPreferredWidth(145);

        tcm.getColumn(4).setCellRenderer(AppWidgets.statusBadgeRenderer());
        tcm.getColumn(4).setMinWidth(116);
        tcm.getColumn(4).setPreferredWidth(122);
        tcm.getColumn(4).setMaxWidth(142);

        tcm.getColumn(5).setCellRenderer(compactCell);
        tcm.getColumn(5).setMinWidth(88);
        tcm.getColumn(5).setPreferredWidth(90);
        tcm.getColumn(5).setMaxWidth(98);

        historyScroll = AppWidgets.styleScrollPane(new JScrollPane(historyTable), false);
        AppWidgets.refreshScrollPaneTheme(historyScroll, UIUtils.bgSurface());
        tableCard.add(historyScroll, BorderLayout.CENTER);
        wrap.add(tableCard, BorderLayout.CENTER);

        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        footer.setOpaque(false);
        ActionButton refreshBtn = AppWidgets.createActionButton("Refresh", ButtonVariant.SECONDARY, UIUtils::renderRefreshIcon);
        refreshBtn.addActionListener(e -> loadActivityHistory());
        ActionButton closeBtn = AppWidgets.createActionButton("Close", ButtonVariant.PRIMARY, null);
        closeBtn.addActionListener(e -> dispose());
        footer.add(refreshBtn);
        footer.add(closeBtn);
        wrap.add(footer, BorderLayout.SOUTH);

        return wrap;
    }

    private static TableCellRenderer historyTypeBadgeRenderer() {
        return (table, value, isSelected, hasFocus, row, col) -> {
            String t = value != null ? value.toString().toUpperCase() : "";
            Color bg, fg;
            switch (t) {
                case "CLAIM":
                    bg = UIUtils.badgePurpleBg();
                    fg = UIUtils.badgePurpleText();
                    break;
                case "REQUEST":
                    bg = UIUtils.badgeYellowBg();
                    fg = UIUtils.badgeYellowText();
                    break;
                case "OFFER":
                    bg = UIUtils.badgeGreenBg();
                    fg = UIUtils.badgeGreenText();
                    break;
                case "LOST":
                case "LOST REPORT":
                default:
                    bg = UIUtils.badgeBlueBg();
                    fg = UIUtils.badgeBlueText();
                    break;
            }
            JComponent cell = new JComponent() {
                @Override
                protected void paintComponent(Graphics g) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                    int w = getWidth(), h = getHeight();
                    Color rowBg = isSelected ? UIUtils.bgTableSelect() : (row % 2 == 0 ? UIUtils.bgSurface() : UIUtils.bgTableAlt());
                    g2.setColor(rowBg);
                    g2.fillRect(0, 0, w, h);
                    g2.setFont(new Font("Segoe UI", Font.BOLD, 10));
                    FontMetrics fm = g2.getFontMetrics();
                    int pw = Math.min(w - 10, fm.stringWidth(t) + 14);
                    int ph = 22;
                    int px = Math.max(5, (w - pw) / 2);
                    int py = (h - ph) / 2;
                    g2.setColor(bg);
                    g2.fill(new RoundRectangle2D.Double(px, py, pw, ph, 10, 10));
                    g2.setColor(fg);
                    g2.drawString(t, px + Math.max(4, (pw - fm.stringWidth(t)) / 2), py + (ph - fm.getHeight()) / 2 + fm.getAscent());
                    g2.dispose();
                }
            };
            return cell;
        };
    }

    private void loadActivityHistory() {
        allHistoryEntries.clear();
        if (currentUser == null) return;
        int uid = currentUser.getId();
        int claimsAndTrades = 0;

        try {
            LostItemRepository itemRepo = new LostItemRepository();
            Map<String, String> itemTitles = new HashMap<>();
            for (LostItem allIt : itemRepo.findAll()) {
                itemTitles.put(allIt.getReferenceId(), allIt.getTitle());
            }

            List<LostItem> myItems = itemRepo.findByOwner(uid);
            for (LostItem it : myItems) {
                String details = (it.getLocation() != null ? it.getLocation() : "—")
                        + (it.getCategoryName() != null ? " (" + it.getCategoryName() + ")" : "");
                allHistoryEntries.add(new HistoryEntry(
                        "LOST",
                        it.getReferenceId(),
                        it.getTitle(),
                        details,
                        it.getStatus() != null ? it.getStatus().name() : "",
                        it.getSubmittedAt()
                ));
            }

            ClaimRepository claimRepo = new ClaimRepository();
            for (Claim c : claimRepo.findAll()) {
                if (c.getFinderId() == uid) {
                    claimsAndTrades++;
                    String title = itemTitles.getOrDefault(c.getLostItemReference(), "Item " + c.getLostItemReference());
                    String details = "Found at " + (c.getFoundLocation() != null ? c.getFoundLocation() : "—");
                    if (c.getFinderRating() != null) {
                        details += " • Rated " + c.getFinderRating() + "/5";
                    }
                    allHistoryEntries.add(new HistoryEntry(
                            "CLAIM",
                            "CLM #" + c.getId(),
                            title,
                            details,
                            c.getStatus() != null ? c.getStatus().name() : "",
                            c.getSubmittedAt()
                    ));
                }
            }

            RequestRepository reqRepo = new RequestRepository();
            for (ItemRequest r : reqRepo.findAll()) {
                if (r.getRequesterId() == uid) {
                    claimsAndTrades++;
                    String arr = r.getArrangement() != null ? r.getArrangement().name() : "";
                    String details = arr;
                    if (r.getBudgetMin() != null || r.getBudgetMax() != null) {
                        int mn = r.getBudgetMin() != null ? r.getBudgetMin().intValue() : 0;
                        int mx = r.getBudgetMax() != null ? r.getBudgetMax().intValue() : 0;
                        details += " • PKR " + mn + "-" + mx;
                    } else if (r.getTradeItem() != null && !r.getTradeItem().trim().isEmpty()) {
                        details += " • Trade: " + r.getTradeItem();
                    }
                    allHistoryEntries.add(new HistoryEntry(
                            "REQUEST",
                            "REQ #" + r.getId(),
                            r.getTitle(),
                            details,
                            r.getStatus() != null ? r.getStatus().name() : "",
                            r.getCreatedAt()
                    ));
                }
                if (r.getOffers() != null) {
                    for (Offer o : r.getOffers()) {
                        if (o.getOfferorId() == uid) {
                            claimsAndTrades++;
                            StringBuilder det = new StringBuilder(o.getOfferType() != null ? o.getOfferType().name() : "OFFER");
                            if (o.getOfferType() == OfferType.SALE && o.getPrice() != null) {
                                det.append(" PKR ").append(o.getPrice().intValue());
                            } else if (o.getTradeItem() != null && !o.getTradeItem().trim().isEmpty()) {
                                det.append(" • ").append(o.getTradeItem());
                            }
                            if (o.getItemCondition() != null && !o.getItemCondition().trim().isEmpty()) {
                                det.append(" (").append(o.getItemCondition()).append(")");
                            }
                            allHistoryEntries.add(new HistoryEntry(
                                    "OFFER",
                                    "OFF #" + o.getId(),
                                    r.getTitle(),
                                    det.toString(),
                                    o.getStatus() != null ? o.getStatus().name() : "",
                                    o.getSubmittedAt()
                            ));
                        }
                    }
                }
            }
        } catch (Exception ignored) {}

        allHistoryEntries.sort(Comparator.comparing(
                (HistoryEntry h) -> h.timestamp != null ? h.timestamp : LocalDateTime.MIN).reversed());

        if (ovActivityCountVal != null) {
            ovActivityCountVal.setText(String.valueOf(claimsAndTrades));
        }
        applyHistoryFilter();
    }

    public void setHistoryFilter(String category) {
        if (historyFilterCombo != null && category != null) {
            historyFilterCombo.setSelectedItem(category);
            applyHistoryFilter();
        }
    }

    public int getHistoryRowCount() {
        return historyModel != null ? historyModel.getRowCount() : 0;
    }

    private void applyHistoryFilter() {
        if (historyModel == null) return;
        String selCat = historyFilterCombo != null && historyFilterCombo.getSelectedItem() != null
                ? historyFilterCombo.getSelectedItem().toString()
                : "All Activity";
        String kw = historySearchField != null ? historySearchField.getText().trim().toLowerCase() : "";

        historyModel.setRowCount(0);
        int shown = 0;
        for (HistoryEntry h : allHistoryEntries) {
            if ("Lost Reports".equals(selCat) && !"LOST".equals(h.type)) continue;
            if ("Claims".equals(selCat) && !"CLAIM".equals(h.type)) continue;
            if ("Requests".equals(selCat) && !"REQUEST".equals(h.type)) continue;
            if ("Offers & Trades".equals(selCat) && !"OFFER".equals(h.type)) continue;

            if (!kw.isEmpty()) {
                boolean match = h.type.toLowerCase().contains(kw)
                        || h.ref.toLowerCase().contains(kw)
                        || h.itemTitle.toLowerCase().contains(kw)
                        || h.details.toLowerCase().contains(kw)
                        || h.status.toLowerCase().contains(kw);
                if (!match) continue;
            }
            historyModel.addRow(new Object[]{h.type, h.ref, h.itemTitle, h.details, h.status, h.dateDisplay});
            shown++;
        }
        if (historyCountLbl != null) {
            historyCountLbl.setText(shown + (shown == 1 ? " record" : " records"));
        }
    }

    private static void addOverviewRow(JPanel card, int rowIdx, String key, JLabel valLbl) {
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridy = rowIdx;
        gbc.insets = new Insets(5, 2, 5, 6);
        gbc.anchor = GridBagConstraints.WEST;

        JLabel k = new JLabel(key);
        k.setFont(new Font("Segoe UI", Font.BOLD, 12));
        k.setForeground(UIUtils.textSecondary());
        gbc.gridx = 0;
        gbc.weightx = 0;
        gbc.fill = GridBagConstraints.NONE;
        card.add(k, gbc);

        valLbl.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        valLbl.setForeground(UIUtils.textPrimary());
        valLbl.setHorizontalAlignment(SwingConstants.RIGHT);
        valLbl.setBorder(new EmptyBorder(0, 8, 0, 8));
        gbc.gridx = 1;
        gbc.weightx = 1.0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        card.add(valLbl, gbc);
    }

    private JPanel createAccountSettingsCard() {
        JPanel wrap = new JPanel(new BorderLayout(0, 10));
        wrap.setOpaque(false);

        JPanel headBox = new JPanel();
        headBox.setLayout(new BoxLayout(headBox, BoxLayout.Y_AXIS));
        headBox.setOpaque(false);

        JLabel head = new JLabel("Account Settings");
        head.setFont(new Font("Georgia", Font.BOLD, 24));
        head.setForeground(UIUtils.textPrimary());
        head.setMaximumSize(new Dimension(Integer.MAX_VALUE, 32));
        head.setAlignmentX(Component.LEFT_ALIGNMENT);
        headBox.add(head);
        headBox.add(Box.createVerticalStrut(2));

        JLabel sub = new JLabel("<html>Update your name, connected email, phone number, or password.</html>");
        sub.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        sub.setForeground(UIUtils.textSecondary());
        JPanel subWrap = new JPanel(new BorderLayout());
        subWrap.setOpaque(false);
        subWrap.setAlignmentX(Component.LEFT_ALIGNMENT);
        subWrap.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        subWrap.add(sub, BorderLayout.CENTER);
        headBox.add(subWrap);
        headBox.add(Box.createVerticalStrut(8));
        headBox.add(AppWidgets.createGoldDivider());
        headBox.add(Box.createVerticalStrut(6));

        settingsFeedbackLbl = new JLabel(" ");
        settingsFeedbackLbl.setFont(new Font("Segoe UI", Font.BOLD, 12));
        settingsFeedbackLbl.setForeground(UIUtils.badgeRedText());
        settingsFeedbackLbl.setMaximumSize(new Dimension(Integer.MAX_VALUE, 20));
        settingsFeedbackLbl.setAlignmentX(Component.LEFT_ALIGNMENT);
        headBox.add(settingsFeedbackLbl);
        wrap.add(headBox, BorderLayout.NORTH);

        ScrollableFormPanel form = new ScrollableFormPanel();
        form.setBorder(new EmptyBorder(4, 2, 12, 14));

        setNameField = new ModernTextField("Enter full name", UIUtils::renderUserIcon);
        setEmailField = new ModernTextField("Enter connected email address", UIUtils::renderEmailIcon);
        setPhoneField = new ModernTextField("e.g. +92-300-1234567", UIUtils::renderPhoneIcon);

        addLabeledField(form, "Full Name", setNameField);
        addLabeledField(form, "Connected Email Address", setEmailField);
        addLabeledField(form, "Phone Number", setPhoneField);

        form.add(Box.createVerticalStrut(6));
        JLabel secLbl = new JLabel("Change Password (Leave blank to keep current password)");
        secLbl.setFont(new Font("Segoe UI", Font.BOLD, 12));
        secLbl.setForeground(UIUtils.textAccent());
        secLbl.setAlignmentX(Component.LEFT_ALIGNMENT);
        form.add(secLbl);
        form.add(Box.createVerticalStrut(8));

        setCurPassField = new RoundedPassField("Current password");
        setNewPassField = new RoundedPassField("New password (minimum 6 characters)");
        setConfPassField = new RoundedPassField("Confirm new password");

        addLabeledField(form, "Current Password", setCurPassField);
        addLabeledField(form, "New Password", setNewPassField);
        addLabeledField(form, "Confirm New Password", setConfPassField);

        JScrollPane scroll = AppWidgets.styleScrollPane(new JScrollPane(form,
                ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER), false);
        AppWidgets.refreshScrollPaneTheme(scroll, UIUtils.bgCanvas());
        wrap.add(scroll, BorderLayout.CENTER);

        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        footer.setOpaque(false);
        ActionButton cancelBtn = AppWidgets.createActionButton("Cancel", ButtonVariant.SECONDARY, null);
        cancelBtn.addActionListener(e -> dispose());
        ActionButton saveBtn = AppWidgets.createActionButton("Save Changes", ButtonVariant.PRIMARY, UIUtils::renderCheckCircleIcon);
        saveBtn.addActionListener(e -> handleSaveSettings());
        footer.add(cancelBtn);
        footer.add(saveBtn);
        wrap.add(footer, BorderLayout.SOUTH);

        return wrap;
    }

    private static final class ScrollableFormPanel extends JPanel implements Scrollable {
        ScrollableFormPanel() {
            setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
            setOpaque(true);
        }

        @Override public Color getBackground() { return UIUtils.bgCanvas(); }
        @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        @Override public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return 16; }
        @Override public int getScrollableBlockIncrement(Rectangle r, int o, int d) { return 72; }
        @Override public boolean getScrollableTracksViewportWidth() { return true; }
        @Override public boolean getScrollableTracksViewportHeight() { return false; }
    }

    private static void addLabeledField(JPanel form, String label, JComponent field) {
        JLabel lbl = AppWidgets.createFormLabel(label);
        lbl.setAlignmentX(Component.LEFT_ALIGNMENT);
        form.add(lbl);
        form.add(Box.createVerticalStrut(4));
        field.setAlignmentX(Component.LEFT_ALIGNMENT);
        field.setPreferredSize(new Dimension(10, 38));
        field.setMinimumSize(new Dimension(10, 38));
        field.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        form.add(field);
        form.add(Box.createVerticalStrut(10));
    }

    public void switchTab(boolean toSettings) {
        selectTab(toSettings ? 2 : 0);
    }

    public void selectTab(int tabIndex) {
        this.activeTabIndex = (tabIndex >= 0 && tabIndex <= 2) ? tabIndex : 0;
        String cardName = this.activeTabIndex == 1 ? "HISTORY" : this.activeTabIndex == 2 ? "SETTINGS" : "OVERVIEW";
        rightCardLayout.show(rightCardStack, cardName);
        tabProfileBtn.repaint();
        if (tabHistoryBtn != null) tabHistoryBtn.repaint();
        tabSettingsBtn.repaint();
    }

    public boolean isSettingsTabActive() {
        return activeTabIndex == 2;
    }

    private void populateUserData() {
        currentUser = SessionContext.getCurrentUser();
        if (currentUser == null) return;
        avatarImage = AppWidgets.loadUserAvatar(currentUser.getId());

        leftNameLabel.setText("<html><div style='text-align:center; width:210px;'>"
                + AppWidgets.escapeHtml(currentUser.getName()) + "</div></html>");
        leftCodeBadge.setText(currentUser.getAccountCode());
        removePhotoBtn.setVisible(AppWidgets.hasCustomAvatar(currentUser.getId()));
        avatarView.repaint();

        ovNameVal.setText(currentUser.getName());
        ovEmailVal.setText(currentUser.getEmail());
        ovPhoneVal.setText(currentUser.getPhone());
        ovCodeVal.setText(currentUser.getAccountCode());
        ovRoleVal.setText(currentUser.getRole().name());
        ovMemberSinceVal.setText(currentUser.getCreatedAt() != null ? currentUser.getCreatedAt().toLocalDate().toString() : "—");
        try {
            ovReportsCountVal.setText(String.valueOf(itemCtrl.getMyListings().size()));
            ovAlertsCountVal.setText(String.valueOf(catalogRepo.getUnreadNotificationCount(currentUser.getId())));
        } catch (Exception ignored) {}

        setNameField.setText(currentUser.getName());
        setEmailField.setText(currentUser.getEmail());
        setPhoneField.setText(currentUser.getPhone());

        loadActivityHistory();
    }

    private void handleUploadAvatar() {
        if (currentUser == null) return;
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Choose Profile Picture");
        chooser.setFileFilter(new FileNameExtensionFilter("Image Files (PNG, JPG, JPEG, GIF)", "png", "jpg", "jpeg", "gif"));
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            File file = chooser.getSelectedFile();
            try {
                avatarImage = AppWidgets.saveUserAvatar(currentUser.getId(), file);
                removePhotoBtn.setVisible(true);
                avatarView.repaint();
                if (onProfileUpdated != null) onProfileUpdated.run();
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, "Could not load selected image: " + ex.getMessage(),
                        "Image Upload Error", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void handleRemoveAvatar() {
        if (currentUser == null) return;
        AppWidgets.deleteUserAvatar(currentUser.getId());
        avatarImage = null;
        removePhotoBtn.setVisible(false);
        avatarView.repaint();
        if (onProfileUpdated != null) onProfileUpdated.run();
    }

    private void handleSaveSettings() {
        if (currentUser == null) return;
        String name = setNameField.getText().trim();
        String email = setEmailField.getText().trim();
        String phone = setPhoneField.getText().trim();
        String curPass = new String(setCurPassField.getPassword());
        String newPass = new String(setNewPassField.getPassword());
        String confPass = new String(setConfPassField.getPassword());

        if (name.isEmpty()) {
            showSettingsMessage("Full name cannot be empty.", true);
            setNameField.requestFocus();
            return;
        }
        if (email.isEmpty()) {
            showSettingsMessage("Connected email address cannot be empty.", true);
            setEmailField.requestFocus();
            return;
        }
        if (phone.isEmpty()) {
            showSettingsMessage("Phone number cannot be empty.", true);
            setPhoneField.requestFocus();
            return;
        }
        if (!newPass.isEmpty() || !confPass.isEmpty()) {
            if (!newPass.equals(confPass)) {
                showSettingsMessage("New passwords do not match.", true);
                setConfPassField.requestFocus();
                return;
            }
        }

        try {
            accountCtrl.updateProfile(
                    currentUser.getId(),
                    name,
                    email,
                    phone,
                    curPass.isEmpty() ? null : curPass,
                    newPass.isEmpty() ? null : newPass
            );
            setCurPassField.setText("");
            setNewPassField.setText("");
            setConfPassField.setText("");
            populateUserData();
            showSettingsMessage("Profile and contact settings updated successfully.", false);
            if (onProfileUpdated != null) onProfileUpdated.run();
        } catch (Exception ex) {
            showSettingsMessage(ex.getMessage(), true);
        }
    }

    private void showSettingsMessage(String msg, boolean isError) {
        settingsFeedbackLbl.setForeground(isError ? UIUtils.badgeRedText() : UIUtils.badgeGreenText());
        settingsFeedbackLbl.setText(msg);
    }

    // =========================================================================================
    // PASSWORD FIELD WITH EYE TOGGLE & GAUSSIAN BACKDROP HELPERS
    // =========================================================================================

    private static final class RoundedPassField extends JPanel {
        private final JPasswordField pf = new JPasswordField();
        private final String placeholder;
        private final char defaultEcho;
        private boolean visible = false;
        private boolean focused = false;

        RoundedPassField(String placeholder) {
            super(new BorderLayout());
            this.placeholder = placeholder;
            this.defaultEcho = pf.getEchoChar();
            setOpaque(false);

            pf.setOpaque(false);
            pf.setBorder(new EmptyBorder(6, 34, 6, 4));
            pf.setFont(new Font("Segoe UI", Font.PLAIN, 13));
            pf.setForeground(UIUtils.textPrimary());
            pf.setCaretColor(UIUtils.borderFocus());
            pf.addFocusListener(new FocusAdapter() {
                @Override public void focusGained(FocusEvent e) { focused = true; repaint(); }
                @Override public void focusLost(FocusEvent e) { focused = false; repaint(); }
            });
            add(pf, BorderLayout.CENTER);

            JButton eyeBtn = new JButton() {
                @Override
                protected void paintComponent(Graphics g) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    UIUtils.renderEyeIcon(g2, (getWidth() - 17) / 2, (getHeight() - 17) / 2, 17,
                            getModel().isRollover() ? UIUtils.textAccent() : UIUtils.textSecondary(), visible);
                    g2.dispose();
                }
            };
            eyeBtn.setPreferredSize(new Dimension(36, 36));
            eyeBtn.setContentAreaFilled(false);
            eyeBtn.setBorderPainted(false);
            eyeBtn.setFocusPainted(false);
            eyeBtn.setCursor(new Cursor(Cursor.HAND_CURSOR));
            eyeBtn.addActionListener(e -> {
                visible = !visible;
                pf.setEchoChar(visible ? (char) 0 : defaultEcho);
                eyeBtn.repaint();
            });
            add(eyeBtn, BorderLayout.EAST);
        }

        char[] getPassword() { return pf.getPassword(); }
        void setText(String s) { pf.setText(s); }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            int w = getWidth(), h = getHeight();
            g2.setColor(UIUtils.bgInput());
            g2.fill(new RoundRectangle2D.Double(1.0, 1.0, w - 2.0, h - 2.0, 10, 10));
            UIUtils.renderLockIcon(g2, 10, (h - 16) / 2, 16, focused ? UIUtils.textAccent() : UIUtils.textSecondary());
            g2.setStroke(new BasicStroke(focused ? 1.5f : 1.1f));
            g2.setColor(focused ? UIUtils.borderFocus() : UIUtils.borderInput());
            g2.draw(new RoundRectangle2D.Double(1.0, 1.0, w - 2.0, h - 2.0, 10, 10));
            g2.dispose();

            super.paintComponent(g);

            if (pf.getPassword().length == 0) {
                Graphics2D gp = (Graphics2D) g.create();
                gp.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                gp.setFont(pf.getFont());
                gp.setColor(UIUtils.textPlaceholder());
                FontMetrics fm = gp.getFontMetrics();
                gp.drawString(placeholder, 34, (h - fm.getHeight()) / 2 + fm.getAscent());
                gp.dispose();
            }
        }
    }

    private static BufferedImage coverCrop(BufferedImage src, int devW, int devH) {
        double scale = Math.max((double) devW / src.getWidth(), (double) devH / src.getHeight());
        int sw = (int) Math.ceil(src.getWidth() * scale);
        int sh = (int) Math.ceil(src.getHeight() * scale);
        BufferedImage scaled = UIUtils.smoothScale(src, sw, sh);
        int x = Math.max(0, (sw - devW) / 2);
        int y = Math.max(0, (sh - devH) / 2);
        return scaled.getSubimage(x, y, Math.min(devW, sw - x), Math.min(devH, sh - y));
    }

    private static BufferedImage buildAmbientBackdrop(int w, int h) {
        final int scale = 4;
        final int pad = 24;
        int sw = Math.max(16, w / scale);
        int sh = Math.max(16, h / scale);
        int iw = sw + 2 * pad, ih = sh + 2 * pad;

        BufferedImage img = new BufferedImage(iw, ih, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        g.setPaint(new GradientPaint(0, 0, new Color(0x03, 0x0F, 0x22), iw, ih, new Color(0x0C, 0x27, 0x4A)));
        g.fillRect(0, 0, iw, ih);

        glow(g, iw * 0.14, ih * 0.20, iw * 0.55, new Color(0x2E, 0x6F, 0xBA, 95));
        glow(g, iw * 0.74, ih * 0.08, iw * 0.35, new Color(0x1B, 0x4F, 0x8F, 80));
        glow(g, iw * 0.90, ih * 0.96, iw * 0.42, new Color(0xE0, 0xA1, 0x3A, 56));

        Path2D s1 = new Path2D.Double();
        s1.moveTo(0, ih * 0.88);
        s1.curveTo(iw * 0.35, ih * 0.52, iw * 0.66, ih * 1.08, iw, ih * 0.62);
        g.setStroke(new BasicStroke(8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(new Color(0xD6, 0xAD, 0x61, 40));
        g.draw(s1);
        g.setStroke(new BasicStroke(2.0f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(new Color(0xE9, 0xC9, 0x84, 145));
        g.draw(s1);

        Random rnd = new Random(17);
        for (int i = 0; i < 28; i++) {
            double x = rnd.nextDouble() * iw;
            double y = rnd.nextDouble() * ih;
            double r = 5 + Math.pow(rnd.nextDouble(), 1.6) * 22;
            boolean gold = rnd.nextDouble() < 0.55;
            int alpha = 22 + rnd.nextInt(44);
            Color fill = gold ? new Color(0xF0, 0xBE, 0x5A, alpha) : new Color(0x5E, 0x9B, 0xEA, (int) (alpha * 0.8));
            Ellipse2D disc = new Ellipse2D.Double(x - r, y - r, 2 * r, 2 * r);
            g.setColor(fill);
            g.fill(disc);
        }
        g.dispose();

        BufferedImage blurred = gaussianBlur(img, 4);
        return blurred.getSubimage(pad, pad, sw, sh);
    }

    private static void glow(Graphics2D g, double cx, double cy, double radius, Color c) {
        Color transparent = new Color(c.getRed(), c.getGreen(), c.getBlue(), 0);
        g.setPaint(new RadialGradientPaint(new Point2D.Double(cx, cy), (float) radius,
                new float[]{0f, 1f}, new Color[]{c, transparent}));
        g.fillRect(0, 0, 1200, 1200);
    }

    private static BufferedImage gaussianBlur(BufferedImage src, int radius) {
        int size = radius * 2 + 1;
        float sigma = Math.max(0.5f, radius / 2f);
        float[] k = new float[size];
        float sum = 0;
        for (int i = 0; i < size; i++) {
            int x = i - radius;
            k[i] = (float) Math.exp(-(x * x) / (2 * sigma * sigma));
            sum += k[i];
        }
        for (int i = 0; i < size; i++) k[i] /= sum;
        BufferedImage tmp = new ConvolveOp(new Kernel(size, 1, k), ConvolveOp.EDGE_NO_OP, null).filter(src, null);
        return new ConvolveOp(new Kernel(1, size, k), ConvolveOp.EDGE_NO_OP, null).filter(tmp, null);
    }
}
