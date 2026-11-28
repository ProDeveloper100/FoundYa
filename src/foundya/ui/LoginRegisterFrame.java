package foundya.ui;

import foundya.controller.AccountController;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.plaf.basic.BasicScrollBarUI;
import java.awt.*;
import java.awt.event.*;
import java.awt.font.TextAttribute;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.awt.image.ConvolveOp;
import java.awt.image.Kernel;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.CountDownLatch;
import java.util.prefs.Preferences;

/**
 * FoundYa sign-in / create-account window.
 *
 * It is a JFrame (not a JDialog) so Windows gives it the native Minimize / Maximize / Close
 * buttons. The split card is never stretched past MAX_CARD_W x MAX_CARD_H. When the window is
 * larger than that (e.g. maximized) the card stays crisp and centered over a soft bokeh /
 * Gaussian-blur navy-and-gold backdrop, so no artwork is ever blown up into visible pixels.
 */
@SuppressWarnings("serial")
public class LoginRegisterFrame extends JFrame {

    // ---- Sizing ---------------------------------------------------------------------------
    public static final int BASE_W = 1080;      // card size at the default window size
    public static final int BASE_H = 740;
    private static final int MAX_CARD_W = 1240; // card never grows beyond this
    private static final int MAX_CARD_H = 800;
    private static final int FRAME_MARGIN = 48; // min gap around the card in "framed" mode
    private static final int FORM_MAX_W = 450;  // widest the form column ever gets
    private static final int CARD_RADIUS = 28;

    private static final String PREF_EMAIL = "rememberedEmail";

    private final AccountController accountCtrl;
    private final Runnable onLoginSuccess;
    private boolean authenticated = false;

    // Layout state
    private boolean framed = false; // true when the window is bigger than the card
    private BackdropPanel root;
    private CardPanel card;
    private JPanel leftBrandPanel;
    private JPanel rightFormPanel;
    private JPanel formStack;       // holds SIGN_IN / CREATE_ACCOUNT cards
    private CardLayout formCardLayout;

    // Assets
    private BufferedImage bgLeftArtwork;
    private BufferedImage logoEmblem;
    private Image appIconImage;
    private BufferedImage backdropCache;
    private int backdropW = -1, backdropH = -1;

    // Tab state
    private boolean isSignInActive = true;
    private JButton tabSignInBtn;
    private JButton tabCreateBtn;

    // Sign In controls
    private RoundedInputField loginEmailField;
    private RoundedPasswordField loginPassField;
    private JCheckBox rememberMeCheck;
    private JLabel loginErrorLabel;

    // Register controls
    private RoundedInputField regNameField;
    private RoundedInputField regEmailField;
    private RoundedInputField regPhoneField;
    private RoundedPasswordField regPassField;
    private RoundedPasswordField regConfirmPassField;
    private JLabel regErrorLabel;

    // showAndWait support
    private SecondaryLoop secondaryLoop;
    private final CountDownLatch closedLatch = new CountDownLatch(1);

    public LoginRegisterFrame(AccountController accountCtrl, Runnable onLoginSuccess) {
        super("FoundYa");
        this.accountCtrl = accountCtrl;
        this.onLoginSuccess = onLoginSuccess;

        loadBrandAssets();

        // Pre-build ambient backdrop once at startup so resize/maximize is instantaneous (zero glitch)
        backdropCache = buildBackdrop(1920, 1080);

        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setResizable(true); // native minimize / maximize / close buttons
        if (appIconImage != null) setIconImage(appIconImage);

        initUI();

        Rectangle maxB = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        int initW = Math.min(BASE_W, (int) Math.round(maxB.width * 0.92));
        int initH = Math.min(BASE_H, (int) Math.round(maxB.height * 0.92));
        getContentPane().setPreferredSize(new Dimension(initW, initH));
        pack();
        setMinimumSize(new Dimension(Math.min(900, getWidth()), Math.min(640, getHeight())));
        setLocationRelativeTo(null);

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                closedLatch.countDown();
                if (secondaryLoop != null) secondaryLoop.exit();
            }
        });

        // Pre-fill remembered email
        try {
            String saved = Preferences.userNodeForPackage(LoginRegisterFrame.class).get(PREF_EMAIL, "");
            if (!saved.isEmpty()) {
                loginEmailField.setText(saved);
                rememberMeCheck.setSelected(true);
            }
        } catch (Exception ignored) {}

        SwingUtilities.invokeLater(() -> {
            JComponent target = loginEmailField.getText().isEmpty() ? loginEmailField : loginPassField;
            target.requestFocusInWindow();
        });
    }

    /** Shows the window and blocks the caller (while still pumping events) until it is closed. */
    public void showAndWait() {
        if (EventQueue.isDispatchThread()) {
            secondaryLoop = Toolkit.getDefaultToolkit().getSystemEventQueue().createSecondaryLoop();
            setVisible(true);
            if (isDisplayable()) secondaryLoop.enter();
        } else {
            setVisible(true);
            try { closedLatch.await(); } catch (InterruptedException ignored) {}
        }
    }

    public boolean isAuthenticated() {
        return authenticated;
    }

    // =========================================================================================
    // ASSETS
    // =========================================================================================
    private void loadBrandAssets() {
        bgLeftArtwork = UIUtils.loadImage("resources/FoundYa_Design_Assets/FoundYa_Left_Panel_Background.png");
        logoEmblem = UIUtils.loadImage("resources/FoundYa_Design_Assets/FoundYa_FY_Logo_Transparent.png");
        appIconImage = UIUtils.loadImage("resources/FoundYa_Design_Assets/FoundYa_App_Icon_512.png");
    }

    /** High quality downscale (progressive halving + bicubic) so logos/art stay crisp. */
    private static BufferedImage smoothScale(BufferedImage src, int targetW, int targetH) {
        targetW = Math.max(1, targetW);
        targetH = Math.max(1, targetH);
        BufferedImage cur = src;
        int w = src.getWidth(), h = src.getHeight();
        while (w / 2 >= targetW && h / 2 >= targetH) {
            w /= 2;
            h /= 2;
            cur = resizeStep(cur, w, h, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        }
        return resizeStep(cur, targetW, targetH, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
    }

    private static BufferedImage resizeStep(BufferedImage src, int w, int h, Object interp) {
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, interp);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.drawImage(src, 0, 0, w, h, null);
        g.dispose();
        return out;
    }

    // =========================================================================================
    // UI ASSEMBLY
    // =========================================================================================
    private void initUI() {
        root = new BackdropPanel();
        root.setLayout(new RootLayout());
        setContentPane(root);

        card = new CardPanel();
        card.setLayout(new SplitLayout());
        leftBrandPanel = createLeftBrandPanel();
        rightFormPanel = createRightFormPanel();
        card.add(leftBrandPanel);
        card.add(rightFormPanel);
        root.add(card);
    }

    // ---- Root: places the card (fills the window, or floats centered over the backdrop) ----
    private class RootLayout implements LayoutManager {
        @Override public void addLayoutComponent(String name, Component comp) {}
        @Override public void removeLayoutComponent(Component comp) {}
        @Override public Dimension preferredLayoutSize(Container p) { return new Dimension(BASE_W, BASE_H); }
        @Override public Dimension minimumLayoutSize(Container p) { return new Dimension(900, 620); }

        @Override
        public void layoutContainer(Container p) {
            int w = p.getWidth(), h = p.getHeight();
            boolean wasFramed = framed;
            framed = w > BASE_W + 2 * FRAME_MARGIN || h > BASE_H + 2 * FRAME_MARGIN;
            if (!framed) {
                card.setBounds(0, 0, w, h);
            } else {
                int cw = Math.min(MAX_CARD_W, w - 2 * FRAME_MARGIN);
                int ch = Math.min(MAX_CARD_H, h - 2 * FRAME_MARGIN);
                cw = Math.max(cw, Math.min(w, 900));
                ch = Math.max(ch, Math.min(h, 620));
                card.setBounds((w - cw) / 2, (h - ch) / 2, cw, ch);
            }
            if (wasFramed != framed) p.repaint();
        }
    }

    // ---- Card: left brand + right form, exact proportions, rounded in framed mode ----------
    private class SplitLayout implements LayoutManager {
        @Override public void addLayoutComponent(String name, Component comp) {}
        @Override public void removeLayoutComponent(Component comp) {}
        @Override public Dimension preferredLayoutSize(Container p) { return new Dimension(BASE_W, BASE_H); }
        @Override public Dimension minimumLayoutSize(Container p) { return new Dimension(900, 620); }

        @Override
        public void layoutContainer(Container p) {
            int w = p.getWidth(), h = p.getHeight();
            int leftW = (int) Math.round(Math.max(330, Math.min(460, w * 0.38)));
            leftBrandPanel.setBounds(0, 0, leftW, h);
            rightFormPanel.setBounds(leftW, 0, w - leftW, h);
        }
    }

    private class CardPanel extends JPanel {
        CardPanel() {
            setOpaque(false);
        }

        @Override
        public void paint(Graphics g) {
            if (!framed) {
                super.paint(g);
                return;
            }
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            Shape clip = new RoundRectangle2D.Double(0, 0, getWidth(), getHeight(), CARD_RADIUS, CARD_RADIUS);
            g2.clip(clip);
            super.paint(g2);
            g2.setClip(null);
            // crisp anti-aliased gold hairline hides the clip's hard edge
            g2.setStroke(new BasicStroke(1.6f));
            g2.setColor(new Color(0xD6, 0xAD, 0x61, 190));
            g2.draw(new RoundRectangle2D.Double(0.8, 0.8, getWidth() - 1.6, getHeight() - 1.6,
                    CARD_RADIUS, CARD_RADIUS));
            g2.dispose();
        }
    }

    // =========================================================================================
    // BACKDROP (bokeh / Gaussian blur) - only visible when the window is larger than the card
    // =========================================================================================
    private class BackdropPanel extends JPanel {
        BackdropPanel() {
            setOpaque(true);
            setBackground(UIUtils.DEEP_NAVY);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            int w = getWidth(), h = getHeight();
            g2.setColor(UIUtils.DEEP_NAVY);
            g2.fillRect(0, 0, w, h);

            if (framed && w > 0 && h > 0) {
                if (backdropCache == null) {
                    backdropCache = buildBackdrop(1920, 1080);
                }
                g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                g2.drawImage(backdropCache, 0, 0, w, h, null);

                // soft vignette
                float r = (float) (Math.max(w, h) * 0.72);
                g2.setPaint(new RadialGradientPaint(new Point2D.Float(w / 2f, h / 2f), r,
                        new float[]{0.45f, 1f},
                        new Color[]{new Color(0, 0, 0, 0), new Color(0, 6, 16, 140)}));
                g2.fillRect(0, 0, w, h);

                // card drop shadow (optimized 8-step soft falloff)
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                Rectangle b = card.getBounds();
                for (int i = 24; i >= 3; i -= 3) {
                    g2.setColor(new Color(0, 4, 12, 14));
                    g2.fillRoundRect(b.x - i, b.y - i + 14, b.width + 2 * i, b.height + 2 * i,
                            CARD_RADIUS + 2 * i, CARD_RADIUS + 2 * i);
                }
            }
            g2.dispose();
        }
    }

    /**
     * Builds the blurred backdrop at 1/4 resolution (so the Gaussian blur is cheap and the
     * result upscales without any visible pixel structure).
     */
    private BufferedImage buildBackdrop(int w, int h) {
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

        glow(g, iw * 0.12, ih * 0.18, iw * 0.55, new Color(0x2E, 0x6F, 0xBA, 95));
        glow(g, iw * 0.72, ih * 0.05, iw * 0.35, new Color(0x1B, 0x4F, 0x8F, 80));
        glow(g, iw * 0.92, ih * 1.0, iw * 0.42, new Color(0xE0, 0xA1, 0x3A, 52));

        // flowing gold light streaks (echo the artwork's gold swooshes)
        Path2D s1 = new Path2D.Double();
        s1.moveTo(0, ih * 0.88);
        s1.curveTo(iw * 0.35, ih * 0.52, iw * 0.66, ih * 1.08, iw, ih * 0.62);
        g.setStroke(new BasicStroke(9f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(new Color(0xD6, 0xAD, 0x61, 38));
        g.draw(s1);
        g.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(new Color(0xE9, 0xC9, 0x84, 150));
        g.draw(s1);

        Path2D s2 = new Path2D.Double();
        s2.moveTo(0, ih * 0.28);
        s2.curveTo(iw * 0.30, -ih * 0.05, iw * 0.62, ih * 0.50, iw, ih * 0.14);
        g.setStroke(new BasicStroke(7f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(new Color(0x4A, 0x86, 0xD0, 34));
        g.draw(s2);
        g.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(new Color(0xD6, 0xAD, 0x61, 110));
        g.draw(s2);

        // bokeh discs (deterministic so the look doesn't flicker on resize)
        Random rnd = new Random(11);
        int count = 30;
        for (int i = 0; i < count; i++) {
            double x = rnd.nextDouble() * iw;
            double y = rnd.nextDouble() * ih;
            double r = 5 + Math.pow(rnd.nextDouble(), 1.6) * 24;
            boolean gold = rnd.nextDouble() < 0.55;
            int alpha = 22 + rnd.nextInt(46);
            Color fill = gold ? new Color(0xF0, 0xBE, 0x5A, alpha) : new Color(0x5E, 0x9B, 0xEA, (int) (alpha * 0.8));
            Ellipse2D disc = new Ellipse2D.Double(x - r, y - r, 2 * r, 2 * r);
            g.setColor(fill);
            g.fill(disc);
            g.setStroke(new BasicStroke(1.1f));
            g.setColor(new Color(fill.getRed(), fill.getGreen(), fill.getBlue(), Math.min(255, alpha + 30)));
            g.draw(disc);
        }
        g.dispose();

        BufferedImage blurred = gaussianBlur(img, 4);
        return blurred.getSubimage(pad, pad, sw, sh);
    }

    private static void glow(Graphics2D g, double cx, double cy, double radius, Color c) {
        Color transparent = new Color(c.getRed(), c.getGreen(), c.getBlue(), 0);
        g.setPaint(new RadialGradientPaint(new Point2D.Double(cx, cy), (float) radius,
                new float[]{0f, 1f}, new Color[]{c, transparent}));
        g.fill(new Rectangle2D.Double(0, 0, g.getClipBounds() != null ? g.getClipBounds().width : 4000,
                g.getClipBounds() != null ? g.getClipBounds().height : 4000));
    }

    private static BufferedImage gaussianBlur(BufferedImage src, int radius) {
        int size = radius * 2 + 1;
        float sigma = Math.max(0.5f, radius / 2f);
        float[] k = new float[size];
        float sum = 0;
        for (int i = 0; i < size; i++) {
            float x = i - radius;
            k[i] = (float) Math.exp(-(x * x) / (2 * sigma * sigma));
            sum += k[i];
        }
        for (int i = 0; i < size; i++) k[i] /= sum;
        ConvolveOp horiz = new ConvolveOp(new Kernel(size, 1, k), ConvolveOp.EDGE_NO_OP, null);
        ConvolveOp vert = new ConvolveOp(new Kernel(1, size, k), ConvolveOp.EDGE_NO_OP, null);
        BufferedImage tmp = horiz.filter(src, null);
        return vert.filter(tmp, null);
    }

    // =========================================================================================
    // LEFT BRAND PANEL
    // =========================================================================================
    private JPanel createLeftBrandPanel() {
        JPanel panel = new JPanel(new GridBagLayout()) {
            private BufferedImage artCache;
            private int artW = -1, artH = -1;

            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                int w = getWidth(), h = getHeight();
                g2.setPaint(new GradientPaint(0, 0, UIUtils.DEEP_NAVY, w, h, UIUtils.SECONDARY_NAVY));
                g2.fillRect(0, 0, w, h);

                if (bgLeftArtwork != null) {
                    // Draw at device-pixel resolution so it stays sharp on scaled (125%/150%) displays
                    double s = g2.getTransform().getScaleX();
                    if (s <= 0) s = 1;
                    int dw = (int) Math.round(w * s), dh = (int) Math.round(h * s);
                    if (artCache == null || artW != dw || artH != dh) {
                        artCache = coverCrop(bgLeftArtwork, dw, dh);
                        artW = dw;
                        artH = dh;
                    }
                    g2.drawImage(artCache, 0, 0, w, h, null);
                }

                // subtle seam shadow against the form panel
                g2.setPaint(new GradientPaint(w - 14, 0, new Color(0, 0, 0, 0), w, 0, new Color(0, 0, 0, 80)));
                g2.fillRect(w - 14, 0, 14, h);
                g2.dispose();
            }
        };

        JPanel brand = new JPanel();
        brand.setLayout(new BoxLayout(brand, BoxLayout.Y_AXIS));
        brand.setOpaque(false);

        LogoComponent logo = new LogoComponent();
        logo.setAlignmentX(Component.CENTER_ALIGNMENT);
        brand.add(logo);
        brand.add(Box.createVerticalStrut(20));

        Map<TextAttribute, Object> tracking = new HashMap<>();
        tracking.put(TextAttribute.TRACKING, 0.30f);
        JLabel brandTitle = new JLabel("FOUNDYA");
        brandTitle.setFont(new Font("Georgia", Font.BOLD, 30).deriveFont(tracking));
        brandTitle.setForeground(Color.WHITE);
        brandTitle.setAlignmentX(Component.CENTER_ALIGNMENT);
        brand.add(brandTitle);
        brand.add(Box.createVerticalStrut(8));

        JLabel brandSub = new JLabel("Item Matching & Detection System");
        brandSub.setFont(new Font("Segoe UI", Font.BOLD, 13));
        brandSub.setForeground(new Color(0xD0, 0xDF, 0xF0));
        brandSub.setBorder(new EmptyBorder(0, 6, 0, 8));
        brandSub.setAlignmentX(Component.CENTER_ALIGNMENT);
        brand.add(brandSub);
        brand.add(Box.createVerticalStrut(18));

        JComponent divider = createGoldDivider();
        divider.setAlignmentX(Component.CENTER_ALIGNMENT);
        brand.add(divider);
        brand.add(Box.createVerticalStrut(16));

        JLabel tagline = new JLabel("Find. Request. Reconnect.");
        tagline.setFont(new Font("Georgia", Font.ITALIC, 17));
        tagline.setForeground(new Color(0xEE, 0xF2, 0xF8));
        tagline.setAlignmentX(Component.CENTER_ALIGNMENT);
        brand.add(tagline);

        // Brand block sits in the upper-middle, proportionally, at every window size
        GridBagConstraints gc = new GridBagConstraints();
        gc.gridx = 0;
        gc.fill = GridBagConstraints.NONE;
        gc.gridy = 0;
        gc.weighty = 0.24;
        panel.add(Box.createGlue(), gc);
        gc.gridy = 1;
        gc.weighty = 0;
        panel.add(brand, gc);
        gc.gridy = 2;
        gc.weighty = 0.76;
        panel.add(Box.createGlue(), gc);
        return panel;
    }

    /** Scales src to "cover" devW x devH (centered crop) using high-quality downscaling. */
    private static BufferedImage coverCrop(BufferedImage src, int devW, int devH) {
        double scale = Math.max((double) devW / src.getWidth(), (double) devH / src.getHeight());
        int sw = (int) Math.ceil(src.getWidth() * scale);
        int sh = (int) Math.ceil(src.getHeight() * scale);
        BufferedImage scaled = smoothScale(src, sw, sh);
        int x = Math.max(0, (sw - devW) / 2);
        int y = Math.max(0, (sh - devH) / 2);
        return scaled.getSubimage(x, y, Math.min(devW, sw - x), Math.min(devH, sh - y));
    }

    /** Logo drawn from a cache pre-scaled to real device pixels (no blur, no jagged edges). */
    private class LogoComponent extends JComponent {
        private BufferedImage cache;
        private int cacheDevW = -1;

        @Override
        public Dimension getPreferredSize() {
            int w = 270;
            int h = logoEmblem == null ? 110
                    : (int) Math.round(w * (double) logoEmblem.getHeight() / logoEmblem.getWidth());
            return new Dimension(w, h);
        }

        @Override public Dimension getMaximumSize() { return getPreferredSize(); }
        @Override public Dimension getMinimumSize() { return getPreferredSize(); }

        @Override
        protected void paintComponent(Graphics g) {
            if (logoEmblem == null) return;
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            double s = g2.getTransform().getScaleX();
            if (s <= 0) s = 1;
            int devW = (int) Math.round(getWidth() * s);
            if (cache == null || cacheDevW != devW) {
                int devH = (int) Math.round(devW * (double) logoEmblem.getHeight() / logoEmblem.getWidth());
                cache = smoothScale(logoEmblem, devW, devH);
                cacheDevW = devW;
            }
            g2.drawImage(cache, 0, 0, getWidth(), getHeight(), null);
            g2.dispose();
        }
    }

    private JComponent createGoldDivider() {
        return new JComponent() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int w = getWidth(), cy = getHeight() / 2, mid = w / 2;
                int half = Math.min(w / 2 - 4, 170);
                Color gold = UIUtils.CHAMPAGNE_GOLD;
                g2.setStroke(new BasicStroke(1.3f));
                g2.setPaint(new GradientPaint(mid - half, cy, new Color(0xD6, 0xAD, 0x61, 0), mid - 9, cy, gold));
                g2.drawLine(mid - half, cy, mid - 9, cy);
                g2.setPaint(new GradientPaint(mid + 9, cy, gold, mid + half, cy, new Color(0xD6, 0xAD, 0x61, 0)));
                g2.drawLine(mid + 9, cy, mid + half, cy);
                Path2D d = new Path2D.Double();
                d.moveTo(mid, cy - 5);
                d.lineTo(mid + 5, cy);
                d.lineTo(mid, cy + 5);
                d.lineTo(mid - 5, cy);
                d.closePath();
                g2.setColor(gold);
                g2.fill(d);
                g2.dispose();
            }

            @Override public Dimension getPreferredSize() { return new Dimension(340, 16); }
            @Override public Dimension getMaximumSize() { return new Dimension(340, 16); }
        };
    }

    // =========================================================================================
    // RIGHT FORM PANEL
    // =========================================================================================
    private JPanel createRightFormPanel() {
        JPanel panel = new JPanel(new BorderLayout()) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int w = getWidth(), h = getHeight();

                g2.setPaint(new GradientPaint(0, 0, new Color(0xFB, 0xFC, 0xFE), w, h, new Color(0xEE, 0xF2, 0xFA)));
                g2.fillRect(0, 0, w, h);

                // soft flowing waves
                Path2D wave1 = new Path2D.Double();
                wave1.moveTo(0, 0);
                wave1.curveTo(w * 0.35, 0, w * 0.45, h * 0.28, w * 0.15, h * 0.45);
                wave1.curveTo(0, h * 0.55, 0, h * 0.2, 0, 0);
                wave1.closePath();
                g2.setColor(new Color(0xE6, 0xEC, 0xF7, 120));
                g2.fill(wave1);

                // light-blue sweep + gold ribbon, bottom-right (as in the design reference)
                Path2D sweep = new Path2D.Double();
                sweep.moveTo(w * 0.50, h);
                sweep.curveTo(w * 0.78, h * 1.0, w * 0.95, h * 0.90, w, h * 0.78);
                sweep.lineTo(w, h);
                sweep.closePath();
                g2.setColor(new Color(0x1B, 0x3F, 0x72, 28));
                g2.fill(sweep);

                Path2D ribbon = new Path2D.Double();
                ribbon.moveTo(w * 0.56, h + 4);
                ribbon.curveTo(w * 0.80, h * 1.0, w * 0.95, h * 0.93, w, h * 0.84);
                g2.setStroke(new BasicStroke(2.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2.setPaint(new GradientPaint(w * 0.56f, h, new Color(0xD6, 0xAD, 0x61, 0),
                        w, h * 0.84f, new Color(0xD6, 0xAD, 0x61, 235)));
                g2.draw(ribbon);

                // faint magnifying-glass watermark, top-right
                g2.setColor(new Color(0xDD, 0xE7, 0xF4, 110));
                g2.setStroke(new BasicStroke(15f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                int d = Math.max(130, Math.min(190, w / 4));
                int cx = w - d - 22, cy = -d / 5;
                g2.drawOval(cx, cy, d, d);
                g2.drawLine(cx + (int) (d * 0.82), cy + (int) (d * 0.82), cx + (int) (d * 1.1), cy + (int) (d * 1.1));
                g2.dispose();
            }
        };
        panel.setOpaque(true);

        // ---- the single form column (tabs on top, switching cards below) ----
        JPanel column = new JPanel();
        column.setLayout(new BoxLayout(column, BoxLayout.Y_AXIS));
        column.setOpaque(false);

        JPanel tabs = createCapsuleTabSwitcher();
        tabs.setAlignmentX(Component.LEFT_ALIGNMENT);
        column.add(tabs);
        column.add(Box.createVerticalStrut(24));

        formCardLayout = new CardLayout();
        // Sized to the taller card so the tabs stay put when switching
        formStack = new JPanel(formCardLayout);
        formStack.setOpaque(false);
        formStack.setAlignmentX(Component.LEFT_ALIGNMENT);
        formStack.add(createSignInCard(), "SIGN_IN");
        formStack.add(createRegisterCard(), "CREATE_ACCOUNT");
        column.add(formStack);

        FormHolder holder = new FormHolder(column);
        JScrollPane scroll = new JScrollPane(holder,
                ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(null);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        scroll.getVerticalScrollBar().setUI(new SlimScrollBarUI());
        scroll.getVerticalScrollBar().setPreferredSize(new Dimension(9, 0));
        scroll.getVerticalScrollBar().setOpaque(false);

        panel.add(scroll, BorderLayout.CENTER);
        return panel;
    }

    /** Scrollable holder: form is centered (both ways) when there is room, scrolls when there isn't. */
    private static class FormHolder extends JPanel implements Scrollable {
        private final JComponent form;

        FormHolder(JComponent form) {
            super(null);
            this.form = form;
            setOpaque(false);
            setLayout(new LayoutManager() {
                @Override public void addLayoutComponent(String n, Component c) {}
                @Override public void removeLayoutComponent(Component c) {}

                @Override
                public Dimension preferredLayoutSize(Container p) {
                    Dimension d = form.getPreferredSize();
                    return new Dimension(FORM_MAX_W + 88, d.height + 56);
                }

                @Override
                public Dimension minimumLayoutSize(Container p) {
                    return new Dimension(320, form.getPreferredSize().height + 56);
                }

                @Override
                public void layoutContainer(Container p) {
                    int w = p.getWidth(), h = p.getHeight();
                    int sidePad = w < 540 ? 28 : 44;
                    int fw = Math.min(FORM_MAX_W, Math.max(300, w - 2 * sidePad));
                    int fh = form.getPreferredSize().height;
                    int x = Math.max(12, (w - fw) / 2);
                    int y = Math.max(20, (h - fh) / 2);
                    form.setBounds(x, y, fw, fh);
                }
            });
            add(form);
        }

        @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        @Override public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return 16; }
        @Override public int getScrollableBlockIncrement(Rectangle r, int o, int d) { return 80; }
        @Override public boolean getScrollableTracksViewportWidth() { return true; }

        @Override
        public boolean getScrollableTracksViewportHeight() {
            Container p = getParent();
            return p instanceof JViewport && p.getHeight() >= getPreferredSize().height;
        }
    }

    private static class SlimScrollBarUI extends BasicScrollBarUI {
        @Override
        protected void configureScrollBarColors() {
            thumbColor = new Color(0x14, 0x2B, 0x49, 70);
            trackColor = new Color(0, 0, 0, 0);
        }

        @Override protected JButton createDecreaseButton(int o) { return zeroButton(); }
        @Override protected JButton createIncreaseButton(int o) { return zeroButton(); }

        private JButton zeroButton() {
            JButton b = new JButton();
            b.setPreferredSize(new Dimension(0, 0));
            b.setMinimumSize(new Dimension(0, 0));
            b.setMaximumSize(new Dimension(0, 0));
            return b;
        }

        @Override protected void paintTrack(Graphics g, JComponent c, Rectangle r) {}

        @Override
        protected void paintThumb(Graphics g, JComponent c, Rectangle r) {
            if (r.isEmpty() || !scrollbar.isEnabled()) return;
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(thumbColor);
            g2.fillRoundRect(r.x + 2, r.y + 2, r.width - 4, r.height - 4, 6, 6);
            g2.dispose();
        }
    }

    // =========================================================================================
    // CAPSULE TAB SWITCHER
    // =========================================================================================
    private JPanel createCapsuleTabSwitcher() {
        JPanel pill = new JPanel(new GridLayout(1, 2, 4, 0)) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(new Color(0xEB, 0xF0, 0xF7));
                g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, getHeight(), getHeight());
                g2.setColor(UIUtils.INPUT_BORDER);
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, getHeight(), getHeight());
                g2.dispose();
            }
        };
        pill.setOpaque(false);
        pill.setPreferredSize(new Dimension(380, 44));
        pill.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        pill.setBorder(new EmptyBorder(3, 3, 3, 3));

        tabSignInBtn = createTabButton("Sign In", true);
        tabCreateBtn = createTabButton("Create Account", false);
        tabSignInBtn.addActionListener(e -> switchTab(true));
        tabCreateBtn.addActionListener(e -> switchTab(false));
        pill.add(tabSignInBtn);
        pill.add(tabCreateBtn);
        return pill;
    }

    private JButton createTabButton(String text, boolean forSignIn) {
        JButton btn = new JButton(text) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                boolean active = forSignIn == isSignInActive;
                int w = getWidth(), h = getHeight();

                if (active) {
                    g2.setPaint(new GradientPaint(0, 0, UIUtils.SECONDARY_NAVY, 0, h, UIUtils.DEEP_NAVY));
                    g2.fillRoundRect(0, 0, w, h, h, h);
                } else if (getModel().isRollover()) {
                    g2.setColor(new Color(0xE0, 0xE7, 0xF2));
                    g2.fillRoundRect(0, 0, w, h, h, h);
                }

                Color c = active ? Color.WHITE : UIUtils.SECONDARY_NAVY;
                g2.setFont(new Font("Segoe UI", Font.BOLD, 13));
                FontMetrics fm = g2.getFontMetrics();
                int iconSize = 15, gap = 7;
                int total = iconSize + gap + fm.stringWidth(text);
                int x = Math.max(8, (w - total) / 2);
                int iy = (h - iconSize) / 2;
                if (forSignIn) UIUtils.renderUserIcon(g2, x, iy, iconSize, c);
                else UIUtils.renderPlusCircleIcon(g2, x, iy, iconSize, c);
                g2.setColor(c);
                g2.drawString(text, x + iconSize + gap, (h - fm.getHeight()) / 2 + fm.getAscent());
                g2.dispose();
            }
        };
        btn.setContentAreaFilled(false);
        btn.setFocusPainted(false);
        btn.setBorder(null);
        btn.setCursor(new Cursor(Cursor.HAND_CURSOR));
        return btn;
    }

    private void switchTab(boolean signIn) {
        isSignInActive = signIn;
        tabSignInBtn.repaint();
        tabCreateBtn.repaint();
        formCardLayout.show(formStack, signIn ? "SIGN_IN" : "CREATE_ACCOUNT");
        if (loginErrorLabel != null) loginErrorLabel.setText(" ");
        if (regErrorLabel != null) regErrorLabel.setText(" ");
        formStack.revalidate();
        formStack.getParent().revalidate();
        rightFormPanel.repaint();
        SwingUtilities.invokeLater(() ->
                (signIn ? loginEmailField : regNameField).requestFocusInWindow());
    }

    // =========================================================================================
    // SIGN IN CARD
    // =========================================================================================
    private JPanel createSignInCard() {
        JPanel card = newFormCard();

        addHeading(card, "Welcome Back!", 32, "Sign in to access your FoundYa account.", 14);
        loginErrorLabel = addErrorLabel(card);

        card.add(createFieldLabel("Email Address", "email"));
        card.add(Box.createVerticalStrut(6));
        loginEmailField = new RoundedInputField("Enter your email address", "email");
        card.add(left(loginEmailField));
        card.add(Box.createVerticalStrut(16));

        card.add(createFieldLabel("Password", "lock"));
        card.add(Box.createVerticalStrut(6));
        loginPassField = new RoundedPasswordField("Enter your password");
        card.add(left(loginPassField));
        card.add(Box.createVerticalStrut(10));

        JPanel optionsRow = new JPanel(new BorderLayout());
        optionsRow.setOpaque(false);
        optionsRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
        optionsRow.setAlignmentX(Component.LEFT_ALIGNMENT);

        rememberMeCheck = new JCheckBox("Remember Me");
        rememberMeCheck.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        rememberMeCheck.setForeground(UIUtils.PRIMARY_TEXT);
        rememberMeCheck.setOpaque(false);
        rememberMeCheck.setFocusPainted(false);
        rememberMeCheck.setIcon(new CheckIcon(false));
        rememberMeCheck.setSelectedIcon(new CheckIcon(true));
        rememberMeCheck.setIconTextGap(8);
        rememberMeCheck.setCursor(new Cursor(Cursor.HAND_CURSOR));
        rememberMeCheck.setSelected(false);
        optionsRow.add(rememberMeCheck, BorderLayout.WEST);

        JLabel forgotLink = new JLabel("Forgot Password?");
        forgotLink.setFont(new Font("Segoe UI", Font.BOLD, 13));
        forgotLink.setForeground(UIUtils.LINK_BLUE);
        forgotLink.setBorder(new EmptyBorder(0, 0, 0, 6));
        forgotLink.setCursor(new Cursor(Cursor.HAND_CURSOR));
        forgotLink.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) { showForgotPasswordDialog(); }
            @Override public void mouseEntered(MouseEvent e) { forgotLink.setText("<html><u>Forgot Password?</u></html>"); }
            @Override public void mouseExited(MouseEvent e) { forgotLink.setText("Forgot Password?"); }
        });
        optionsRow.add(forgotLink, BorderLayout.EAST);
        card.add(optionsRow);
        card.add(Box.createVerticalStrut(22));

        JButton signInBtn = createMainActionButton("Sign In");
        signInBtn.addActionListener(e -> handleLogin());
        card.add(left(signInBtn));

        KeyAdapter enterSubmit = new KeyAdapter() {
            @Override public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_ENTER) handleLogin();
            }
        };
        loginEmailField.addKeyListener(enterSubmit);
        loginPassField.addKeyListener(enterSubmit);
        return card;
    }

    // =========================================================================================
    // CREATE ACCOUNT CARD
    // =========================================================================================
    private JPanel createRegisterCard() {
        JPanel card = newFormCard();

        addHeading(card, "Create Your Account", 27, "Join FoundYa to report lost items and trade with peers.", 13);
        regErrorLabel = addErrorLabel(card);

        regNameField = addLabeledField(card, "Full Name", "user", "Enter your full name", 8, 42);
        regEmailField = addLabeledField(card, "Email Address", "email", "Enter your email address", 8, 42);
        regPhoneField = addLabeledField(card, "Phone Number", "phone", "e.g. +92 300 1234567", 8, 42);

        card.add(createFieldLabel("Password", "lock"));
        card.add(Box.createVerticalStrut(4));
        regPassField = new RoundedPasswordField("Create password (min. 6 chars)", 42);
        card.add(left(regPassField));
        card.add(Box.createVerticalStrut(8));

        card.add(createFieldLabel("Confirm Password", "lock"));
        card.add(Box.createVerticalStrut(4));
        regConfirmPassField = new RoundedPasswordField("Confirm your password", 42);
        card.add(left(regConfirmPassField));
        card.add(Box.createVerticalStrut(14));

        JButton createBtn = createMainActionButton("Create Account");
        createBtn.addActionListener(e -> handleRegister());
        card.add(left(createBtn));

        KeyAdapter enterSubmit = new KeyAdapter() {
            @Override public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_ENTER) handleRegister();
            }
        };
        regNameField.addKeyListener(enterSubmit);
        regEmailField.addKeyListener(enterSubmit);
        regPhoneField.addKeyListener(enterSubmit);
        regPassField.addKeyListener(enterSubmit);
        regConfirmPassField.addKeyListener(enterSubmit);
        return card;
    }

    // =========================================================================================
    // SMALL BUILDING BLOCKS
    // =========================================================================================
    private JPanel newFormCard() {
        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setOpaque(false);
        return p;
    }

    /** Every child in the form column must share LEFT alignment, otherwise BoxLayout offsets them. */
    private static <T extends JComponent> T left(T c) {
        c.setAlignmentX(Component.LEFT_ALIGNMENT);
        return c;
    }

    private void addHeading(JPanel card, String title, int titleSize, String subtitle, int subSize) {
        JLabel t = new JLabel(title);
        t.setFont(new Font("Georgia", Font.BOLD, titleSize));
        t.setForeground(UIUtils.PRIMARY_TEXT);
        t.setMaximumSize(new Dimension(Integer.MAX_VALUE, titleSize + 10));
        card.add(left(t));
        card.add(Box.createVerticalStrut(4));

        JLabel s = new JLabel(subtitle);
        s.setFont(new Font("Segoe UI", Font.PLAIN, subSize));
        s.setForeground(UIUtils.SECONDARY_TEXT);
        s.setMaximumSize(new Dimension(Integer.MAX_VALUE, subSize + 8));
        card.add(left(s));
        card.add(Box.createVerticalStrut(8));

        card.add(left(createAccentBar()));
        card.add(Box.createVerticalStrut(8));
    }

    private JLabel addErrorLabel(JPanel card) {
        JLabel err = new JLabel(" ");
        err.setFont(UIUtils.FONT_SMALL);
        err.setForeground(UIUtils.RED_TEXT);
        card.add(left(err));
        card.add(Box.createVerticalStrut(6));
        return err;
    }

    private RoundedInputField addLabeledField(JPanel card, String label, String icon, String placeholder, int gapAfter) {
        return addLabeledField(card, label, icon, placeholder, gapAfter, 46);
    }

    private RoundedInputField addLabeledField(JPanel card, String label, String icon, String placeholder, int gapAfter, int fieldHeight) {
        card.add(createFieldLabel(label, icon));
        card.add(Box.createVerticalStrut(4));
        RoundedInputField f = new RoundedInputField(placeholder, icon, fieldHeight);
        card.add(left(f));
        card.add(Box.createVerticalStrut(gapAfter));
        return f;
    }

    private JComponent createAccentBar() {
        return new JComponent() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(UIUtils.CHAMPAGNE_GOLD);
                g2.fillRoundRect(0, 0, 54, 3, 3, 3);
                g2.dispose();
            }
            @Override public Dimension getPreferredSize() { return new Dimension(56, 4); }
            @Override public Dimension getMaximumSize() { return new Dimension(56, 4); }
        };
    }

    private JLabel createFieldLabel(String text, String iconType) {
        JLabel lbl = new JLabel(text) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                Color c = UIUtils.PRIMARY_TEXT;
                drawFieldIcon(g2, iconType, 0, (getHeight() - 15) / 2, 15, c);
                g2.setFont(UIUtils.FONT_LABEL);
                g2.setColor(c);
                FontMetrics fm = g2.getFontMetrics();
                g2.drawString(text, 22, (getHeight() - fm.getHeight()) / 2 + fm.getAscent());
                g2.dispose();
            }
            @Override public Dimension getPreferredSize() { return new Dimension(200, 20); }
            @Override public Dimension getMaximumSize() { return new Dimension(Integer.MAX_VALUE, 20); }
        };
        lbl.setAlignmentX(Component.LEFT_ALIGNMENT);
        return lbl;
    }

    static void drawFieldIcon(Graphics2D g2, String type, int x, int y, int size, Color c) {
        if ("email".equals(type)) UIUtils.renderEmailIcon(g2, x, y, size, c);
        else if ("lock".equals(type)) UIUtils.renderLockIcon(g2, x, y, size, c);
        else if ("user".equals(type)) UIUtils.renderUserIcon(g2, x, y, size, c);
        else if ("phone".equals(type)) UIUtils.renderPhoneIcon(g2, x, y, size, c);
        else if ("location_pin".equals(type)) UIUtils.renderLocationPinIcon(g2, x, y, size, c);
    }

    private JButton createMainActionButton(String text) {
        JButton btn = new JButton(text) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                int w = getWidth(), h = getHeight();

                Color top = getModel().isPressed() ? UIUtils.DEEP_NAVY.darker()
                        : getModel().isRollover() ? UIUtils.SECONDARY_NAVY : UIUtils.DEEP_NAVY;
                Color bottom = getModel().isPressed() ? UIUtils.DEEP_NAVY
                        : getModel().isRollover() ? UIUtils.DEEP_NAVY : new Color(0x05, 0x14, 0x27);
                g2.setPaint(new GradientPaint(0, 0, top, 0, h, bottom));
                g2.fillRoundRect(0, 0, w - 1, h - 1, h, h);

                g2.setColor(getModel().isRollover() ? new Color(0xE9, 0xC9, 0x84) : UIUtils.CHAMPAGNE_GOLD);
                g2.setStroke(new BasicStroke(1.4f));
                g2.drawRoundRect(0, 0, w - 1, h - 1, h, h);

                if (isFocusOwner()) {
                    g2.setColor(new Color(0xD6, 0xAD, 0x61, 90));
                    g2.setStroke(new BasicStroke(2f));
                    g2.drawRoundRect(-2, -2, w + 3, h + 3, h + 4, h + 4);
                }

                g2.setFont(new Font("Segoe UI", Font.BOLD, 16));
                g2.setColor(Color.WHITE);
                FontMetrics fm = g2.getFontMetrics();
                int arrow = 18, gap = 10;
                int total = fm.stringWidth(text) + gap + arrow;
                int tx = (w - total) / 2;
                g2.drawString(text, tx, (h - fm.getHeight()) / 2 + fm.getAscent());
                UIUtils.renderArrowRightIcon(g2, tx + fm.stringWidth(text) + gap, (h - arrow) / 2, arrow, Color.WHITE);
                g2.dispose();
            }
        };
        btn.setPreferredSize(new Dimension(300, 50));
        btn.setMaximumSize(new Dimension(Integer.MAX_VALUE, 50));
        btn.setContentAreaFilled(false);
        btn.setFocusPainted(false);
        btn.setBorder(null);
        btn.setCursor(new Cursor(Cursor.HAND_CURSOR));
        btn.setAlignmentX(Component.LEFT_ALIGNMENT);
        return btn;
    }

    /** Navy rounded-square checkbox that matches the design (instead of the blue native one). */
    private static class CheckIcon implements Icon {
        private final boolean selected;
        CheckIcon(boolean selected) { this.selected = selected; }

        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            if (selected) {
                g2.setColor(UIUtils.DEEP_NAVY);
                g2.fillRoundRect(x, y, 18, 18, 6, 6);
                g2.setColor(Color.WHITE);
                g2.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2.drawPolyline(new int[]{x + 4, x + 8, x + 14}, new int[]{y + 9, y + 13, y + 5}, 3);
            } else {
                g2.setColor(Color.WHITE);
                g2.fillRoundRect(x, y, 18, 18, 6, 6);
                g2.setColor(UIUtils.DEEP_NAVY);
                g2.setStroke(new BasicStroke(1.6f));
                g2.drawRoundRect(x + 1, y + 1, 16, 16, 6, 6);
            }
            g2.dispose();
        }

        @Override public int getIconWidth() { return 20; }
        @Override public int getIconHeight() { return 20; }
    }

    // =========================================================================================
    // INPUT FIELDS
    // =========================================================================================
    public static class RoundedInputField extends JTextField {
        private final String placeholder;
        private final String iconType;
        private boolean isFocused = false;

        public RoundedInputField(String placeholder, String iconType) {
            this(placeholder, iconType, 46);
        }

        public RoundedInputField(String placeholder, String iconType, int height) {
            this.placeholder = placeholder;
            this.iconType = iconType;
            setFont(UIUtils.FONT_REGULAR.deriveFont(14f));
            setForeground(UIUtils.PRIMARY_TEXT);
            setCaretColor(UIUtils.DEEP_NAVY);
            setOpaque(false);
            setBorder(new EmptyBorder(8, 44, 8, 16));
            setPreferredSize(new Dimension(240, height));
            setMaximumSize(new Dimension(Integer.MAX_VALUE, height));
            setAlignmentX(Component.LEFT_ALIGNMENT);
            addFocusListener(new FocusAdapter() {
                @Override public void focusGained(FocusEvent e) { isFocused = true; repaint(); }
                @Override public void focusLost(FocusEvent e) { isFocused = false; repaint(); }
            });
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            int w = getWidth(), h = getHeight();

            drawFieldChrome(g2, w, h, isFocused);
            Color iconColor = isFocused ? UIUtils.DEEP_NAVY : UIUtils.SECONDARY_TEXT;
            drawFieldIcon(g2, iconType, 15, (h - 18) / 2, 18, iconColor);

            if (getText().isEmpty()) {
                Graphics2D gp = (Graphics2D) g2.create();
                gp.clipRect(44, 0, Math.max(0, w - 58), h);
                gp.setFont(getFont());
                gp.setColor(new Color(0xA0, 0xAF, 0xC4));
                FontMetrics fm = gp.getFontMetrics();
                gp.drawString(placeholder, 44, (h - fm.getHeight()) / 2 + fm.getAscent());
                gp.dispose();
            }
            g2.dispose();
            super.paintComponent(g);
        }
    }

    public static class RoundedPasswordField extends JPasswordField {
        private final String placeholder;
        private boolean isFocused = false;
        private boolean showPassword = false;
        private final Rectangle eyeBounds = new Rectangle(0, 0, 28, 28);

        public RoundedPasswordField(String placeholder) {
            this(placeholder, 46);
        }

        public RoundedPasswordField(String placeholder, int height) {
            this.placeholder = placeholder;
            setFont(UIUtils.FONT_REGULAR.deriveFont(14f));
            setForeground(UIUtils.PRIMARY_TEXT);
            setCaretColor(UIUtils.DEEP_NAVY);
            setOpaque(false);
            setBorder(new EmptyBorder(8, 44, 8, 46));
            setPreferredSize(new Dimension(240, height));
            setMaximumSize(new Dimension(Integer.MAX_VALUE, height));
            setAlignmentX(Component.LEFT_ALIGNMENT);
            setEchoChar('\u2022');

            addFocusListener(new FocusAdapter() {
                @Override public void focusGained(FocusEvent e) { isFocused = true; repaint(); }
                @Override public void focusLost(FocusEvent e) { isFocused = false; repaint(); }
            });
            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent e) {
                    if (eyeBounds.contains(e.getPoint())) {
                        showPassword = !showPassword;
                        setEchoChar(showPassword ? (char) 0 : '\u2022');
                        repaint();
                    }
                }
            });
            addMouseMotionListener(new MouseMotionAdapter() {
                @Override
                public void mouseMoved(MouseEvent e) {
                    setCursor(eyeBounds.contains(e.getPoint())
                            ? new Cursor(Cursor.HAND_CURSOR) : new Cursor(Cursor.TEXT_CURSOR));
                }
            });
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            int w = getWidth(), h = getHeight();

            drawFieldChrome(g2, w, h, isFocused);
            Color iconColor = isFocused ? UIUtils.DEEP_NAVY : UIUtils.SECONDARY_TEXT;
            UIUtils.renderLockIcon(g2, 15, (h - 18) / 2, 18, iconColor);

            int eyeX = w - 38, eyeY = (h - 20) / 2;
            eyeBounds.setBounds(eyeX - 4, eyeY - 4, 28, 28);
            UIUtils.renderEyeIcon(g2, eyeX, eyeY, 20, iconColor, showPassword);

            if (getPassword().length == 0) {
                Graphics2D gp = (Graphics2D) g2.create();
                gp.clipRect(44, 0, Math.max(0, eyeX - 52), h);
                gp.setFont(getFont());
                gp.setColor(new Color(0xA0, 0xAF, 0xC4));
                FontMetrics fm = gp.getFontMetrics();
                gp.drawString(placeholder, 44, (h - fm.getHeight()) / 2 + fm.getAscent());
                gp.dispose();
            }
            g2.dispose();
            super.paintComponent(g);
        }
    }

    private static void drawFieldChrome(Graphics2D g2, int w, int h, boolean focused) {
        int arc = 14;
        if (focused) {
            g2.setColor(new Color(0x10, 0x2E, 0x52, 26));
            g2.setStroke(new BasicStroke(4f));
            g2.drawRoundRect(1, 1, w - 3, h - 3, arc, arc);
        }
        g2.setColor(Color.WHITE);
        g2.fillRoundRect(1, 1, w - 3, h - 3, arc, arc);
        g2.setColor(focused ? UIUtils.INPUT_FOCUS_BORDER : UIUtils.INPUT_BORDER);
        g2.setStroke(new BasicStroke(focused ? 1.6f : 1.1f));
        g2.drawRoundRect(1, 1, w - 3, h - 3, arc, arc);
    }

    // =========================================================================================
    // AUTH LOGIC
    // =========================================================================================
    private void handleLogin() {
        String email = loginEmailField.getText().trim();
        String pass = new String(loginPassField.getPassword()).trim();

        if (email.isEmpty()) {
            loginErrorLabel.setText("Please enter your email address.");
            loginEmailField.requestFocus();
            return;
        }
        if (pass.isEmpty()) {
            loginErrorLabel.setText("Please enter your password.");
            loginPassField.requestFocus();
            return;
        }

        try {
            accountCtrl.login(email, pass);
            authenticated = true;
            rememberEmail(rememberMeCheck.isSelected() ? email : "");
            if (onLoginSuccess != null) onLoginSuccess.run();
            dispose();
        } catch (Exception ex) {
            loginErrorLabel.setText(ex.getMessage());
        }
    }

    private void rememberEmail(String email) {
        try {
            Preferences prefs = Preferences.userNodeForPackage(LoginRegisterFrame.class);
            if (email.isEmpty()) prefs.remove(PREF_EMAIL);
            else prefs.put(PREF_EMAIL, email);
        } catch (Exception ignored) {}
    }

    private void handleRegister() {
        String name = regNameField.getText().trim();
        String email = regEmailField.getText().trim();
        String phone = regPhoneField.getText().trim();
        String pass = new String(regPassField.getPassword());
        String confirm = new String(regConfirmPassField.getPassword());

        if (name.isEmpty()) {
            regErrorLabel.setText("Please enter your full name.");
            regNameField.requestFocus();
            return;
        }
        if (email.isEmpty() || !email.contains("@")) {
            regErrorLabel.setText("Please enter a valid university email address.");
            regEmailField.requestFocus();
            return;
        }
        if (pass.length() < 6) {
            regErrorLabel.setText("Password must be at least 6 characters.");
            regPassField.requestFocus();
            return;
        }
        if (!pass.equals(confirm)) {
            regErrorLabel.setText("Passwords do not match. Please verify.");
            regConfirmPassField.requestFocus();
            return;
        }

        try {
            accountCtrl.register(name, email, phone, pass);
            accountCtrl.login(email, pass);
            authenticated = true;
            JOptionPane.showMessageDialog(this,
                    "Account registered successfully!\nWelcome to FoundYa, " + name + ".",
                    "Registration Complete", JOptionPane.INFORMATION_MESSAGE);
            if (onLoginSuccess != null) onLoginSuccess.run();
            dispose();
        } catch (Exception ex) {
            regErrorLabel.setText(ex.getMessage());
        }
    }

    private void showForgotPasswordDialog() {
        String prefill = loginEmailField != null ? loginEmailField.getText().trim() : "";
        AccountRecoveryDialog dlg = new AccountRecoveryDialog(this, prefill, recoveredEmail -> {
            if (recoveredEmail != null && !recoveredEmail.trim().isEmpty()) {
                loginEmailField.setText(recoveredEmail.trim());
                loginPassField.setText("");
                loginPassField.requestFocusInWindow();
            }
        });
        dlg.setVisible(true);
    }
}
