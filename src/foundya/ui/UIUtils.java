package foundya.ui;

import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.border.CompoundBorder;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import javax.swing.table.DefaultTableCellRenderer;
import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.InputStream;
import java.util.prefs.Preferences;

public class UIUtils {
    // Exact Reference Color Palette
    public static final Color DEEP_NAVY = new Color(0x07, 0x1B, 0x35);        // #071B35
    public static final Color SECONDARY_NAVY = new Color(0x10, 0x2E, 0x52);   // #102E52
    public static final Color IVORY_WHITE = new Color(0xF8, 0xF9, 0xFC);      // #F8F9FC
    public static final Color CHAMPAGNE_GOLD = new Color(0xD6, 0xAD, 0x61);   // #D6AD61
    public static final Color CHAMPAGNE_GOLD_SOFT = new Color(0xFB, 0xF6, 0xEA);
    public static final Color PRIMARY_TEXT = new Color(0x14, 0x2B, 0x49);     // #142B49
    public static final Color SECONDARY_TEXT = new Color(0x71, 0x81, 0x9A);   // #71819A
    public static final Color INPUT_BORDER = new Color(0xC8, 0xD5, 0xE8);     // #C8D5E8
    public static final Color INPUT_FOCUS_BORDER = new Color(0x10, 0x2E, 0x52);
    public static final Color LINK_BLUE = new Color(0x1B, 0x64, 0xB8);
    public static final Color TABLE_ALT_BG = new Color(0xF8, 0xFA, 0xFD);
    public static final Color TABLE_SELECT_BG = new Color(0xE6, 0xEF, 0xFA);
    public static final Color DIVIDER_COLOR = new Color(0xDF, 0xE7, 0xF2);

    // Backward-Compatible Standard App Palette
    public static final Color PRIMARY = SECONDARY_NAVY;
    public static final Color PRIMARY_DARK = DEEP_NAVY;
    public static final Color ACCENT = new Color(0x2E, 0x6F, 0xBA);
    public static final Color BG_LIGHT = IVORY_WHITE;
    public static final Color CARD_BG = Color.WHITE;
    public static final Color TEXT_DARK = PRIMARY_TEXT;
    public static final Color TEXT_MUTED = SECONDARY_TEXT;
    public static final Color BORDER_COLOR = INPUT_BORDER;

    // Status Badges
    public static final Color GREEN_BG = new Color(0xDC, 0xF7, 0xE3);
    public static final Color GREEN_TEXT = new Color(0x15, 0x80, 0x3D);
    public static final Color YELLOW_BG = new Color(0xFE, 0xF3, 0xC7);
    public static final Color YELLOW_TEXT = new Color(0xB4, 0x53, 0x09);
    public static final Color RED_BG = new Color(0xFE, 0xE2, 0xE2);
    public static final Color RED_TEXT = new Color(0xB9, 0x1C, 0x1C);
    public static final Color BLUE_BG = new Color(0xDB, 0xEA, 0xFE);
    public static final Color BLUE_TEXT = new Color(0x1D, 0x4E, 0xD8);
    public static final Color PURPLE_BG = new Color(0xF3, 0xE8, 0xFF);
    public static final Color PURPLE_TEXT = new Color(0x7E, 0x22, 0xCE);

    // =========================================================================================
    // THEME STATE & SEMANTIC LIGHT/DARK PALETTE (PERSISTED VIA JAVA PREFERENCES)
    // =========================================================================================
    private static final String PREF_DARK_MODE = "darkMode";
    private static boolean darkMode = loadSavedDarkMode();

    private static boolean loadSavedDarkMode() {
        try {
            return Preferences.userNodeForPackage(UIUtils.class).getBoolean(PREF_DARK_MODE, false);
        } catch (Exception ignored) {
            return false;
        }
    }

    public static boolean isDarkMode() {
        return darkMode;
    }

    public static void setDarkMode(boolean dark) {
        darkMode = dark;
        try {
            Preferences.userNodeForPackage(UIUtils.class).putBoolean(PREF_DARK_MODE, dark);
        } catch (Exception ignored) {}
    }

    public static boolean toggleDarkMode() {
        setDarkMode(!darkMode);
        return darkMode;
    }

    public static Color bgCanvas()        { return darkMode ? new Color(0x09, 0x15, 0x26) : IVORY_WHITE; }
    public static Color bgSurface()       { return darkMode ? new Color(0x0F, 0x21, 0x38) : Color.WHITE; }
    public static Color bgSurfaceSubtle() { return darkMode ? new Color(0x13, 0x29, 0x45) : TABLE_ALT_BG; }
    public static Color bgTableHeader()   { return darkMode ? new Color(0x15, 0x2D, 0x4B) : new Color(0xF1, 0xF5, 0xFA); }
    public static Color bgTableAlt()      { return darkMode ? new Color(0x12, 0x27, 0x42) : TABLE_ALT_BG; }
    public static Color bgTableSelect()   { return darkMode ? new Color(0x1D, 0x3E, 0x68) : TABLE_SELECT_BG; }
    public static Color bgInput()         { return darkMode ? new Color(0x0B, 0x1A, 0x2E) : Color.WHITE; }
    public static Color bgInputDisabled() { return darkMode ? new Color(0x12, 0x23, 0x3A) : new Color(0xF1, 0xF5, 0xFA); }
    public static Color bgFooter()        { return darkMode ? new Color(0x0C, 0x1B, 0x30) : new Color(0xF1, 0xF5, 0xFA); }
    public static Color borderCard()      { return darkMode ? new Color(0x23, 0x3E, 0x61) : new Color(0xD8, 0xE2, 0xF0); }
    public static Color borderInput()     { return darkMode ? new Color(0x2D, 0x4C, 0x73) : INPUT_BORDER; }
    public static Color borderFocus()     { return darkMode ? CHAMPAGNE_GOLD : SECONDARY_NAVY; }
    public static Color borderDivider()   { return darkMode ? new Color(0x1E, 0x37, 0x57) : DIVIDER_COLOR; }
    public static Color gridLine()        { return darkMode ? new Color(0x1A, 0x32, 0x50) : new Color(0xED, 0xF2, 0xF8); }
    public static Color textPrimary()     { return darkMode ? new Color(0xED, 0xF3, 0xFA) : PRIMARY_TEXT; }
    public static Color textSecondary()   { return darkMode ? new Color(0x94, 0xAA, 0xC6) : SECONDARY_TEXT; }
    public static Color textAccent()      { return darkMode ? new Color(0xE3, 0xC0, 0x7B) : SECONDARY_NAVY; }
    public static Color textPlaceholder() { return darkMode ? new Color(0x64, 0x7D, 0x9C) : new Color(0x8E, 0x9E, 0xB4); }
    public static Color bgPillTrack()     { return darkMode ? new Color(0x0A, 0x18, 0x2B) : new Color(0xEB, 0xF0, 0xF7); }
    public static Color bgPillHover()     { return darkMode ? new Color(0x1B, 0x37, 0x5B) : new Color(0xEB, 0xF1, 0xF8); }
    public static Color bgUnreadCard()    { return darkMode ? new Color(0x1B, 0x2D, 0x45) : CHAMPAGNE_GOLD_SOFT; }
    public static Color scrollThumb()     { return darkMode ? new Color(0xD6, 0xAD, 0x61, 85) : new Color(0x14, 0x2B, 0x49, 70); }
    public static Color scrollThumbHover(){ return darkMode ? new Color(0xD6, 0xAD, 0x61, 145) : new Color(0x10, 0x2E, 0x52, 130); }

    public static Color badgeGreenBg()    { return darkMode ? new Color(0x12, 0x3D, 0x2C) : GREEN_BG; }
    public static Color badgeGreenText()  { return darkMode ? new Color(0x6E, 0xE7, 0xB7) : GREEN_TEXT; }
    public static Color badgeYellowBg()   { return darkMode ? new Color(0x3D, 0x2C, 0x10) : YELLOW_BG; }
    public static Color badgeYellowText() { return darkMode ? new Color(0xFC, 0xD3, 0x4D) : YELLOW_TEXT; }
    public static Color badgeRedBg()      { return darkMode ? new Color(0x42, 0x19, 0x22) : RED_BG; }
    public static Color badgeRedText()    { return darkMode ? new Color(0xFC, 0xA5, 0xA5) : RED_TEXT; }
    public static Color badgeBlueBg()     { return darkMode ? new Color(0x16, 0x32, 0x5A) : BLUE_BG; }
    public static Color badgeBlueText()   { return darkMode ? new Color(0x93, 0xC5, 0xFD) : BLUE_TEXT; }
    public static Color badgePurpleBg()   { return darkMode ? new Color(0x2F, 0x1D, 0x4E) : PURPLE_BG; }
    public static Color badgePurpleText() { return darkMode ? new Color(0xD8, 0xB4, 0xFE) : PURPLE_TEXT; }
    public static Color badgeNeutralBg()  { return darkMode ? new Color(0x1B, 0x2F, 0x4B) : new Color(0xEE, 0xF0, 0xF4); }
    public static Color badgeNeutralText(){ return darkMode ? new Color(0xB6, 0xC8, 0xDE) : SECONDARY_TEXT; }

    // Typography
    public static final Font FONT_SERIF_TITLE = new Font("Georgia", Font.BOLD, 30);
    public static final Font FONT_SERIF_BRAND = new Font("Georgia", Font.BOLD, 28);
    public static final Font FONT_SERIF_TAGLINE = new Font("Georgia", Font.ITALIC, 16);
    public static final Font FONT_TITLE = new Font("Segoe UI", Font.BOLD, 18);
    public static final Font FONT_HEADER = new Font("Segoe UI", Font.BOLD, 14);
    public static final Font FONT_REGULAR = new Font("Segoe UI", Font.PLAIN, 13);
    public static final Font FONT_BOLD = new Font("Segoe UI", Font.BOLD, 13);
    public static final Font FONT_LABEL = new Font("Segoe UI", Font.BOLD, 13);
    public static final Font FONT_SMALL = new Font("Segoe UI", Font.PLAIN, 12);

    // Asset Loading Helper
    public static BufferedImage loadImage(String path) {
        try {
            // 1. Try file system
            File f = new File(path);
            if (f.exists()) {
                return ImageIO.read(f);
            }
            // 2. Try classpath
            InputStream is = UIUtils.class.getResourceAsStream(path.startsWith("/") ? path : "/" + path);
            if (is != null) {
                return ImageIO.read(is);
            }
            // 3. Try fallback inside resources/FoundYa_Design_Assets
            String filename = new File(path).getName();
            File fallback = new File("resources/FoundYa_Design_Assets/" + filename);
            if (fallback.exists()) {
                return ImageIO.read(fallback);
            }
        } catch (Exception e) {
            System.err.println("[UIUtils] Could not load image: " + path + " (" + e.getMessage() + ")");
        }
        return null;
    }

    // High-Resolution Antialiased Vector Icon Renderers (Zero Blurriness)
    public static void renderEmailIcon(Graphics2D g2, int x, int y, int size, Color color) {
        Graphics2D g = (Graphics2D) g2.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setColor(color);
        g.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));

        double scale = size / 24.0;
        g.translate(x, y);
        g.scale(scale, scale);

        // Mail envelope
        RoundRectangle2D rect = new RoundRectangle2D.Double(3, 5, 18, 14, 3, 3);
        g.draw(rect);

        Path2D flap = new Path2D.Double();
        flap.moveTo(3.5, 6.5);
        flap.lineTo(12, 13);
        flap.lineTo(20.5, 6.5);
        g.draw(flap);

        g.dispose();
    }

    public static void renderLockIcon(Graphics2D g2, int x, int y, int size, Color color) {
        Graphics2D g = (Graphics2D) g2.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setColor(color);
        g.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));

        double scale = size / 24.0;
        g.translate(x, y);
        g.scale(scale, scale);

        // Body
        RoundRectangle2D body = new RoundRectangle2D.Double(4, 10, 16, 11, 3, 3);
        g.draw(body);

        // Shackle
        Path2D shackle = new Path2D.Double();
        shackle.moveTo(8, 10);
        shackle.lineTo(8, 7);
        shackle.curveTo(8, 4.5, 16, 4.5, 16, 7);
        shackle.lineTo(16, 10);
        g.draw(shackle);

        // Keyhole
        g.fill(new Ellipse2D.Double(11, 13.5, 2, 2));
        g.drawLine(12, 15, 12, 17);

        g.dispose();
    }

    public static void renderEyeIcon(Graphics2D g2, int x, int y, int size, Color color, boolean visible) {
        Graphics2D g = (Graphics2D) g2.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setColor(color);
        g.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));

        double scale = size / 24.0;
        g.translate(x, y);
        g.scale(scale, scale);

        // Eye shape
        Path2D eye = new Path2D.Double();
        eye.moveTo(2, 12);
        eye.curveTo(6, 6, 18, 6, 22, 12);
        eye.curveTo(18, 18, 6, 18, 2, 12);
        eye.closePath();
        g.draw(eye);

        // Pupil
        g.draw(new Ellipse2D.Double(9, 9, 6, 6));

        if (!visible) {
            // Diagonal slash for hidden state
            g.drawLine(3, 3, 21, 21);
        }

        g.dispose();
    }

    public static void renderUserIcon(Graphics2D g2, int x, int y, int size, Color color) {
        Graphics2D g = (Graphics2D) g2.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setColor(color);
        g.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));

        double scale = size / 24.0;
        g.translate(x, y);
        g.scale(scale, scale);

        // Head
        g.draw(new Ellipse2D.Double(8, 4, 8, 8));

        // Shoulders
        Path2D shoulders = new Path2D.Double();
        shoulders.moveTo(4, 20);
        shoulders.curveTo(5, 15, 19, 15, 20, 20);
        g.draw(shoulders);

        g.dispose();
    }

    public static void renderPlusCircleIcon(Graphics2D g2, int x, int y, int size, Color color) {
        Graphics2D g = (Graphics2D) g2.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setColor(color);
        g.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));

        double scale = size / 24.0;
        g.translate(x, y);
        g.scale(scale, scale);

        g.draw(new Ellipse2D.Double(3, 3, 18, 18));
        g.drawLine(12, 7, 12, 17);
        g.drawLine(7, 12, 17, 12);

        g.dispose();
    }

    public static void renderArrowRightIcon(Graphics2D g2, int x, int y, int size, Color color) {
        Graphics2D g = (Graphics2D) g2.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setColor(color);
        g.setStroke(new BasicStroke(2.0f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));

        double scale = size / 24.0;
        g.translate(x, y);
        g.scale(scale, scale);

        g.drawLine(4, 12, 19, 12);
        g.drawLine(13, 6, 20, 12);
        g.drawLine(13, 18, 20, 12);

        g.dispose();
    }

    public static void renderLocationPinIcon(Graphics2D g2, int x, int y, int size, Color color) {
        Graphics2D g = (Graphics2D) g2.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setColor(color);
        g.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));

        double scale = size / 24.0;
        g.translate(x, y);
        g.scale(scale, scale);

        Path2D pin = new Path2D.Double();
        pin.moveTo(12, 22);
        pin.curveTo(8, 17, 4, 13.5, 4, 9.5);
        pin.curveTo(4, 5.2, 7.6, 2, 12, 2);
        pin.curveTo(16.4, 2, 20, 5.2, 20, 9.5);
        pin.curveTo(20, 13.5, 16, 17, 12, 22);
        pin.closePath();
        g.draw(pin);
        g.draw(new Ellipse2D.Double(9.5, 7, 5, 5));

        g.dispose();
    }

    public static void renderPhoneIcon(Graphics2D g2, int x, int y, int size, Color color) {
        Graphics2D g = (Graphics2D) g2.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setColor(color);
        g.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));

        double scale = size / 24.0;
        g.translate(x, y);
        g.scale(scale, scale);

        // Handset
        g.draw(new RoundRectangle2D.Double(7, 2.5, 10, 19, 3, 3));
        g.drawLine(10, 5, 14, 5);
        g.fill(new Ellipse2D.Double(11, 17.6, 2, 2));

        g.dispose();
    }

    /** Progressive halving + bicubic downscale so brand artwork remains razor sharp. */
    public static BufferedImage smoothScale(BufferedImage src, int targetW, int targetH) {
        if (src == null) return null;
        targetW = Math.max(1, targetW);
        targetH = Math.max(1, targetH);
        BufferedImage cur = src;
        int w = src.getWidth(), h = src.getHeight();
        while (w / 2 >= targetW && h / 2 >= targetH) {
            w /= 2;
            h /= 2;
            cur = resizeImageStep(cur, w, h, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        }
        return resizeImageStep(cur, targetW, targetH, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
    }

    private static BufferedImage resizeImageStep(BufferedImage src, int w, int h, Object interp) {
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, interp);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.drawImage(src, 0, 0, w, h, null);
        g.dispose();
        return out;
    }

    @FunctionalInterface
    public interface IconPainter {
        void paint(Graphics2D g2, int x, int y, int size, Color color);
    }

    public static Icon createVectorIcon(int size, Color color, IconPainter painter) {
        return new Icon() {
            @Override
            public void paintIcon(Component c, Graphics g, int x, int y) {
                Graphics2D g2 = (Graphics2D) g.create();
                painter.paint(g2, x, y, size, color);
                g2.dispose();
            }

            @Override public int getIconWidth() { return size; }
            @Override public int getIconHeight() { return size; }
        };
    }

    private static Graphics2D beginVector(Graphics2D g2, int x, int y, int size, Color color, float strokeWidth) {
        Graphics2D g = (Graphics2D) g2.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setColor(color);
        g.setStroke(new BasicStroke(strokeWidth, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        double scale = size / 24.0;
        g.translate(x, y);
        g.scale(scale, scale);
        return g;
    }

    public static void renderSearchIcon(Graphics2D g2, int x, int y, int size, Color color) {
        Graphics2D g = beginVector(g2, x, y, size, color, 1.85f);
        g.draw(new Ellipse2D.Double(4.2, 4.2, 11.8, 11.8));
        g.draw(new Line2D.Double(14.5, 14.5, 19.6, 19.6));
        g.dispose();
    }

    public static void renderClipboardIcon(Graphics2D g2, int x, int y, int size, Color color) {
        Graphics2D g = beginVector(g2, x, y, size, color, 1.8f);
        g.draw(new RoundRectangle2D.Double(5, 5.2, 14, 15.2, 2.5, 2.5));
        g.draw(new RoundRectangle2D.Double(8.5, 3.5, 7, 3.2, 1.2, 1.2));
        g.draw(new Line2D.Double(8.5, 10.6, 15.5, 10.6));
        g.draw(new Line2D.Double(8.5, 14.0, 15.5, 14.0));
        g.draw(new Line2D.Double(8.5, 17.2, 13.0, 17.2));
        g.dispose();
    }

    public static void renderShieldIcon(Graphics2D g2, int x, int y, int size, Color color) {
        Graphics2D g = beginVector(g2, x, y, size, color, 1.8f);
        Path2D shield = new Path2D.Double();
        shield.moveTo(12, 3.6);
        shield.lineTo(18.6, 6.2);
        shield.lineTo(18.6, 11.5);
        shield.curveTo(18.6, 15.8, 15.4, 19.0, 12, 20.5);
        shield.curveTo(8.6, 19.0, 5.4, 15.8, 5.4, 11.5);
        shield.lineTo(5.4, 6.2);
        shield.closePath();
        g.draw(shield);
        Path2D check = new Path2D.Double();
        check.moveTo(9.0, 12.1);
        check.lineTo(11.1, 14.3);
        check.lineTo(15.3, 9.9);
        g.draw(check);
        g.dispose();
    }

    public static void renderBellIcon(Graphics2D g2, int x, int y, int size, Color color) {
        Graphics2D g = beginVector(g2, x, y, size, color, 1.8f);
        Path2D bell = new Path2D.Double();
        bell.moveTo(17.5, 14.8);
        bell.lineTo(17.5, 10.2);
        bell.curveTo(17.5, 6.9, 15.0, 4.4, 12, 4.4);
        bell.curveTo(9.0, 4.4, 6.5, 6.9, 6.5, 10.2);
        bell.lineTo(6.5, 14.8);
        bell.lineTo(4.6, 17.0);
        bell.lineTo(19.4, 17.0);
        bell.closePath();
        g.draw(bell);
        g.draw(new Arc2D.Double(9.7, 17.0, 4.6, 3.0, 180, 180, Arc2D.OPEN));
        g.dispose();
    }

    public static void renderLogoutIcon(Graphics2D g2, int x, int y, int size, Color color) {
        Graphics2D g = beginVector(g2, x, y, size, color, 1.8f);
        Path2D door = new Path2D.Double();
        door.moveTo(10.2, 4.4);
        door.lineTo(5.8, 4.4);
        door.curveTo(4.9, 4.4, 4.4, 4.9, 4.4, 5.8);
        door.lineTo(4.4, 18.2);
        door.curveTo(4.4, 19.1, 4.9, 19.6, 5.8, 19.6);
        door.lineTo(10.2, 19.6);
        g.draw(door);
        g.draw(new Line2D.Double(10.0, 12.0, 19.4, 12.0));
        g.draw(new Line2D.Double(15.8, 8.4, 19.6, 12.0));
        g.draw(new Line2D.Double(15.8, 15.6, 19.6, 12.0));
        g.dispose();
    }

    public static void renderRefreshIcon(Graphics2D g2, int x, int y, int size, Color color) {
        Graphics2D g = beginVector(g2, x, y, size, color, 1.8f);
        g.draw(new Arc2D.Double(4.6, 4.6, 14.8, 14.8, 35, 265, Arc2D.OPEN));
        Path2D arrow = new Path2D.Double();
        arrow.moveTo(15.4, 4.3);
        arrow.lineTo(19.3, 4.6);
        arrow.lineTo(18.6, 8.5);
        g.draw(arrow);
        g.dispose();
    }

    public static void renderCheckCircleIcon(Graphics2D g2, int x, int y, int size, Color color) {
        Graphics2D g = beginVector(g2, x, y, size, color, 1.8f);
        g.draw(new Ellipse2D.Double(3.8, 3.8, 16.4, 16.4));
        Path2D tick = new Path2D.Double();
        tick.moveTo(8.3, 12.2);
        tick.lineTo(10.9, 14.8);
        tick.lineTo(15.9, 9.4);
        g.draw(tick);
        g.dispose();
    }

    public static void renderAlertIcon(Graphics2D g2, int x, int y, int size, Color color) {
        Graphics2D g = beginVector(g2, x, y, size, color, 1.8f);
        Path2D tri = new Path2D.Double();
        tri.moveTo(12, 4.0);
        tri.lineTo(20.0, 18.8);
        tri.lineTo(4.0, 18.8);
        tri.closePath();
        g.draw(tri);
        g.draw(new Line2D.Double(12, 9.6, 12, 13.8));
        g.fill(new Ellipse2D.Double(11, 15.7, 2, 2));
        g.dispose();
    }

    public static void renderTagIcon(Graphics2D g2, int x, int y, int size, Color color) {
        Graphics2D g = beginVector(g2, x, y, size, color, 1.8f);
        Path2D tag = new Path2D.Double();
        tag.moveTo(4.4, 4.4);
        tag.lineTo(11.6, 4.4);
        tag.lineTo(19.6, 12.4);
        tag.lineTo(12.4, 19.6);
        tag.lineTo(4.4, 11.6);
        tag.closePath();
        g.draw(tag);
        g.fill(new Ellipse2D.Double(7.5, 7.5, 2.1, 2.1));
        g.dispose();
    }

    public static void renderCalendarIcon(Graphics2D g2, int x, int y, int size, Color color) {
        Graphics2D g = beginVector(g2, x, y, size, color, 1.8f);
        g.draw(new RoundRectangle2D.Double(4.2, 5.6, 15.6, 14.2, 2.5, 2.5));
        g.draw(new Line2D.Double(4.2, 10.0, 19.8, 10.0));
        g.draw(new Line2D.Double(8.6, 3.8, 8.6, 7.0));
        g.draw(new Line2D.Double(15.4, 3.8, 15.4, 7.0));
        g.dispose();
    }

    public static void renderDocumentIcon(Graphics2D g2, int x, int y, int size, Color color) {
        Graphics2D g = beginVector(g2, x, y, size, color, 1.8f);
        Path2D doc = new Path2D.Double();
        doc.moveTo(6.2, 3.8);
        doc.lineTo(14.3, 3.8);
        doc.lineTo(18.0, 7.5);
        doc.lineTo(18.0, 20.0);
        doc.lineTo(6.2, 20.0);
        doc.closePath();
        g.draw(doc);
        g.draw(new Line2D.Double(9.0, 11.0, 15.2, 11.0));
        g.draw(new Line2D.Double(9.0, 14.3, 15.2, 14.3));
        g.draw(new Line2D.Double(9.0, 17.5, 13.0, 17.5));
        g.dispose();
    }

    public static void renderFilterIcon(Graphics2D g2, int x, int y, int size, Color color) {
        Graphics2D g = beginVector(g2, x, y, size, color, 1.8f);
        Path2D funnel = new Path2D.Double();
        funnel.moveTo(4.0, 5.2);
        funnel.lineTo(20.0, 5.2);
        funnel.lineTo(13.8, 12.4);
        funnel.lineTo(13.8, 18.2);
        funnel.lineTo(10.2, 19.6);
        funnel.lineTo(10.2, 12.4);
        funnel.closePath();
        g.draw(funnel);
        g.dispose();
    }

    public static void renderSettingsIcon(Graphics2D g2, int x, int y, int size, Color color) {
        Graphics2D g = beginVector(g2, x, y, size, color, 1.8f);
        g.draw(new Ellipse2D.Double(9.0, 9.0, 6.0, 6.0));
        for (int i = 0; i < 8; i++) {
            double ang = i * Math.PI / 4.0;
            double x1 = 12.0 + Math.cos(ang) * 5.8;
            double y1 = 12.0 + Math.sin(ang) * 5.8;
            double x2 = 12.0 + Math.cos(ang) * 8.2;
            double y2 = 12.0 + Math.sin(ang) * 8.2;
            g.draw(new Line2D.Double(x1, y1, x2, y2));
        }
        g.dispose();
    }

    public static void renderCameraIcon(Graphics2D g2, int x, int y, int size, Color color) {
        Graphics2D g = beginVector(g2, x, y, size, color, 1.8f);
        Path2D body = new Path2D.Double();
        body.moveTo(4.0, 8.2);
        body.lineTo(7.4, 8.2);
        body.lineTo(9.0, 5.5);
        body.lineTo(15.0, 5.5);
        body.lineTo(16.6, 8.2);
        body.lineTo(20.0, 8.2);
        body.lineTo(20.0, 18.5);
        body.lineTo(4.0, 18.5);
        body.closePath();
        g.draw(body);
        g.draw(new Ellipse2D.Double(8.8, 10.0, 6.4, 6.4));
        g.dispose();
    }

    public static void renderChevronDownIcon(Graphics2D g2, int x, int y, int size, Color color) {
        Graphics2D g = beginVector(g2, x, y, size, color, 2.0f);
        Path2D chev = new Path2D.Double();
        chev.moveTo(6.5, 9.2);
        chev.lineTo(12.0, 14.8);
        chev.lineTo(17.5, 9.2);
        g.draw(chev);
        g.dispose();
    }

    public static void renderSunIcon(Graphics2D g2, int x, int y, int size, Color color) {
        Graphics2D g = beginVector(g2, x, y, size, color, 1.8f);
        g.draw(new Ellipse2D.Double(8.0, 8.0, 8.0, 8.0));
        for (int i = 0; i < 8; i++) {
            double ang = i * Math.PI / 4.0;
            double x1 = 12.0 + Math.cos(ang) * 6.4;
            double y1 = 12.0 + Math.sin(ang) * 6.4;
            double x2 = 12.0 + Math.cos(ang) * 8.4;
            double y2 = 12.0 + Math.sin(ang) * 8.4;
            g.draw(new Line2D.Double(x1, y1, x2, y2));
        }
        g.dispose();
    }

    public static void renderMoonIcon(Graphics2D g2, int x, int y, int size, Color color) {
        Graphics2D g = beginVector(g2, x, y, size, color, 1.8f);
        Path2D moon = new Path2D.Double();
        moon.moveTo(18.6, 13.8);
        moon.curveTo(17.5, 17.0, 14.4, 19.2, 10.9, 19.0);
        moon.curveTo(6.9, 18.8, 4.0, 15.3, 4.4, 11.3);
        moon.curveTo(4.7, 7.8, 7.2, 5.0, 10.5, 4.4);
        moon.curveTo(9.0, 6.8, 9.2, 10.1, 11.4, 12.2);
        moon.curveTo(13.4, 14.1, 16.2, 14.6, 18.6, 13.8);
        moon.closePath();
        g.draw(moon);
        g.dispose();
    }

    // Standard Buttons
    public static JButton createButton(String text, Color bg, Color fg) {
        JButton btn = new JButton(text) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(getBackground());
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 8, 8);
                super.paintComponent(g2);
                g2.dispose();
            }
        };
        btn.setFont(FONT_BOLD);
        btn.setBackground(bg);
        btn.setForeground(fg);
        btn.setContentAreaFilled(false);
        btn.setFocusPainted(false);
        btn.setBorder(new CompoundBorder(
                new LineBorder(bg.darker(), 1, true),
                new EmptyBorder(7, 14, 7, 14)
        ));
        btn.setCursor(new Cursor(Cursor.HAND_CURSOR));
        return btn;
    }

    public static JButton createPrimaryButton(String text) {
        return createButton(text, PRIMARY, Color.WHITE);
    }

    public static JButton createSecondaryButton(String text) {
        return createButton(text, new Color(0xEA, 0xF1, 0xF8), PRIMARY);
    }

    public static JButton createDangerButton(String text) {
        return createButton(text, new Color(0xDC, 0x26, 0x26), Color.WHITE);
    }

    public static JButton createSuccessButton(String text) {
        return createButton(text, new Color(0x16, 0xA3, 0x4A), Color.WHITE);
    }

    public static JPanel createCard() {
        JPanel card = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(getBackground());
                g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 10, 10);
                g2.setColor(BORDER_COLOR);
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 10, 10);
                super.paintComponent(g2);
                g2.dispose();
            }
        };
        card.setOpaque(false);
        card.setBackground(CARD_BG);
        card.setBorder(new EmptyBorder(12, 14, 12, 14));
        return card;
    }

    public static JPanel createStatPill(String title, String value, Color accentColor) {
        JPanel p = new JPanel(new BorderLayout(6, 2)) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(Color.WHITE);
                g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12);
                g2.setColor(BORDER_COLOR);
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12);
                super.paintComponent(g2);
                g2.dispose();
            }
        };
        p.setOpaque(false);
        p.setBorder(new EmptyBorder(8, 14, 8, 14));

        JLabel valLbl = new JLabel(value);
        valLbl.setFont(new Font("Segoe UI", Font.BOLD, 17));
        valLbl.setForeground(accentColor);

        JLabel titleLbl = new JLabel(title);
        titleLbl.setFont(FONT_SMALL);
        titleLbl.setForeground(TEXT_MUTED);

        p.add(valLbl, BorderLayout.WEST);
        p.add(titleLbl, BorderLayout.SOUTH);
        return p;
    }

    public static JLabel createBadge(String text, Color bg, Color fg) {
        JLabel badge = new JLabel(text, SwingConstants.CENTER) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(getBackground());
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);
                super.paintComponent(g2);
                g2.dispose();
            }
        };
        badge.setOpaque(false);
        badge.setBackground(bg);
        badge.setForeground(fg);
        badge.setFont(new Font("Segoe UI", Font.BOLD, 11));
        badge.setBorder(new EmptyBorder(3, 8, 3, 8));
        return badge;
    }

    public static JLabel getStatusBadge(String status) {
        if (status == null) status = "";
        switch (status.toUpperCase()) {
            case "ACTIVE":
            case "ACTIVE_LISTING":
            case "VERIFIED":
            case "ACCEPTED":
            case "RESOLVED":
                return createBadge(status.replace('_', ' '), badgeGreenBg(), badgeGreenText());
            case "PENDING":
            case "PENDING_REVIEW":
            case "PENDING_VERIFICATION":
            case "OPEN":
                return createBadge(status.replace('_', ' '), badgeYellowBg(), badgeYellowText());
            case "CLAIM_UNDER_REVIEW":
                return createBadge("UNDER REVIEW", badgePurpleBg(), badgePurpleText());
            case "MATCHED":
                return createBadge("MATCHED", badgeBlueBg(), badgeBlueText());
            case "SUSPENDED":
            case "REJECTED":
            case "DISPUTED":
                return createBadge(status.replace('_', ' '), badgeRedBg(), badgeRedText());
            default:
                return createBadge(status.replace('_', ' '), badgeNeutralBg(), badgeNeutralText());
        }
    }

    public static void styleTable(JTable table) {
        table.setFont(FONT_REGULAR);
        table.setRowHeight(32);
        table.setGridColor(new Color(0xEE, 0xF2, 0xF7));
        table.setSelectionBackground(new Color(0xE0, 0xEC, 0xF8));
        table.setSelectionForeground(TEXT_DARK);
        table.setShowVerticalLines(false);
        table.setShowHorizontalLines(true);

        table.getTableHeader().setFont(FONT_BOLD);
        table.getTableHeader().setBackground(new Color(0xEB, 0xF1, 0xF7));
        table.getTableHeader().setForeground(PRIMARY);
        table.getTableHeader().setPreferredSize(new Dimension(100, 36));
        table.getTableHeader().setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, BORDER_COLOR));

        DefaultTableCellRenderer centerRenderer = new DefaultTableCellRenderer();
        centerRenderer.setHorizontalAlignment(JLabel.CENTER);
        if (table.getColumnCount() > 0) {
            table.getColumnModel().getColumn(0).setPreferredWidth(80);
        }
    }
}
