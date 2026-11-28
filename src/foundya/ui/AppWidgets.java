package foundya.ui;

import foundya.model.User;

import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.border.CompoundBorder;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import javax.swing.plaf.basic.BasicComboBoxUI;
import javax.swing.plaf.basic.BasicComboPopup;
import javax.swing.plaf.basic.BasicScrollBarUI;
import javax.swing.plaf.basic.ComboPopup;
import javax.swing.table.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Reusable FoundYa native Java2D/Swing widgets, sub-pixel sharp outlines,
 * responsive table helpers, wrapping detail inspector shell, circular avatar storage,
 * and themed modal dialogs.
 */
public final class AppWidgets {

    private AppWidgets() {}

    /**
     * Progressive window detail breakpoints driven by MainFrame size & maximize state.
     */
    public enum DetailLevel {
        COMPACT, // < 1180px wide: symbols-only navigation/toolbars & essential columns
        MEDIUM,  // >= 1180px wide: labeled controls, full columns, KPI strip & filters
        FULL     // >= 1380px wide or maximized: full details + right inspector pane
    }

    public enum ButtonVariant {
        PRIMARY,
        SECONDARY,
        SUCCESS,
        DANGER,
        DANGER_OUTLINE,
        GHOST_DARK
    }

    // =========================================================================================
    // LOCAL PROFILE AVATAR STORAGE & CIRCULAR RENDERING (ZERO DB SCHEMA CHANGES)
    // =========================================================================================

    private static File getAvatarFile(int userId) {
        return new File("uploads/avatars/avatar_" + userId + ".png");
    }

    public static BufferedImage loadUserAvatar(int userId) {
        if (userId <= 0) return null;
        File f = getAvatarFile(userId);
        if (!f.exists()) return null;
        try {
            return ImageIO.read(f);
        } catch (Exception ignored) {
            return null;
        }
    }

    public static BufferedImage saveUserAvatar(int userId, File sourceFile) throws IOException {
        if (userId <= 0 || sourceFile == null || !sourceFile.exists()) {
            throw new IOException("Selected image file does not exist.");
        }
        BufferedImage raw = ImageIO.read(sourceFile);
        if (raw == null) {
            throw new IOException("Unsupported or unreadable image format.");
        }
        int side = Math.min(raw.getWidth(), raw.getHeight());
        int sx = Math.max(0, (raw.getWidth() - side) / 2);
        int sy = Math.max(0, (raw.getHeight() - side) / 2);
        BufferedImage cropped = raw.getSubimage(sx, sy, side, side);
        BufferedImage scaled = UIUtils.smoothScale(cropped, 256, 256);

        File dir = new File("uploads/avatars");
        if (!dir.exists()) dir.mkdirs();
        File out = getAvatarFile(userId);
        ImageIO.write(scaled, "png", out);
        return scaled;
    }

    public static boolean hasCustomAvatar(int userId) {
        return userId > 0 && getAvatarFile(userId).exists();
    }

    public static void deleteUserAvatar(int userId) {
        if (userId <= 0) return;
        File f = getAvatarFile(userId);
        if (f.exists()) {
            f.delete();
        }
    }

    public static String extractInitials(User user) {
        if (user == null || user.getName() == null || user.getName().trim().isEmpty()) return "FY";
        String cleaned = user.getName().replace("(Admin)", "").trim();
        String[] parts = cleaned.split("\\s+");
        if (parts.length == 1) {
            return parts[0].substring(0, Math.min(2, parts[0].length())).toUpperCase();
        }
        return ("" + parts[0].charAt(0) + parts[parts.length - 1].charAt(0)).toUpperCase();
    }

    /** Paints a crisp circular avatar (uploaded PFP or initials monogram) framed with a ring. */
    public static void paintCircularAvatar(Graphics2D g2, int x, int y, int diameter,
                                           User user, BufferedImage avatarImg, Color ringColor) {
        Graphics2D g = (Graphics2D) g2.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);

        Shape circle = new Ellipse2D.Double(x + 0.5, y + 0.5, diameter - 1.0, diameter - 1.0);
        Shape prevClip = g.getClip();
        g.clip(circle);

        if (avatarImg != null) {
            g.drawImage(avatarImg, x, y, diameter, diameter, null);
        } else {
            g.setPaint(new GradientPaint(x, y, UIUtils.SECONDARY_NAVY, x + diameter, y + diameter, UIUtils.DEEP_NAVY));
            g.fill(circle);
            String initials = extractInitials(user);
            g.setColor(UIUtils.CHAMPAGNE_GOLD);
            int fontSize = Math.max(10, (int) Math.round(diameter * 0.36));
            g.setFont(new Font("Georgia", Font.BOLD, fontSize));
            FontMetrics fm = g.getFontMetrics();
            int tx = x + (diameter - fm.stringWidth(initials)) / 2;
            int ty = y + (diameter - fm.getHeight()) / 2 + fm.getAscent();
            g.drawString(initials, tx, ty);
        }

        g.setClip(prevClip);
        if (ringColor != null) {
            g.setStroke(new BasicStroke(diameter >= 64 ? 2.2f : 1.3f));
            g.setColor(ringColor);
            g.draw(new Ellipse2D.Double(x + 0.8, y + 0.8, diameter - 1.6, diameter - 1.6));
        }
        g.dispose();
    }

    // =========================================================================================
    // RESPONSIVE TABLE HELPER & COLUMN SPECS
    // =========================================================================================

    public static final class ColumnSpec {
        public final int modelIndex;
        public final DetailLevel minLevel;
        public final int prefWidth;
        public final int minWidth;
        public final int maxWidth;
        public final TableCellRenderer renderer;

        public ColumnSpec(int modelIndex, DetailLevel minLevel, int prefWidth, int minWidth, int maxWidth, TableCellRenderer renderer) {
            this.modelIndex = modelIndex;
            this.minLevel = minLevel;
            this.prefWidth = prefWidth;
            this.minWidth = minWidth;
            this.maxWidth = maxWidth;
            this.renderer = renderer;
        }

        public ColumnSpec(int modelIndex, DetailLevel minLevel, int prefWidth, TableCellRenderer renderer) {
            this(modelIndex, minLevel, prefWidth, Math.min(55, prefWidth), Integer.MAX_VALUE, renderer);
        }
    }

    /**
     * Shows or hides JTable columns cleanly based on the active DetailLevel without touching
     * the underlying TableModel row indices.
     */
    public static final class ResponsiveTableHelper {
        private final JTable table;
        private final List<ColumnSpec> specs;
        private final TableColumn[] capturedColumns;
        private DetailLevel currentLevel = null;

        public ResponsiveTableHelper(JTable table, List<ColumnSpec> specs) {
            this.table = table;
            this.specs = new ArrayList<>(specs);

            TableColumnModel tcm = table.getColumnModel();
            int count = tcm.getColumnCount();
            this.capturedColumns = new TableColumn[count];
            for (int i = 0; i < count; i++) {
                capturedColumns[i] = tcm.getColumn(i);
            }
            for (ColumnSpec spec : this.specs) {
                if (spec.modelIndex >= 0 && spec.modelIndex < capturedColumns.length && spec.renderer != null) {
                    capturedColumns[spec.modelIndex].setCellRenderer(spec.renderer);
                }
            }
            table.setAutoCreateColumnsFromModel(false);
        }

        public void applyDetailLevel(DetailLevel level) {
            if (level == null || level == currentLevel) return;
            currentLevel = level;

            int selectedRow = table.getSelectedRow();
            TableColumnModel tcm = table.getColumnModel();
            while (tcm.getColumnCount() > 0) {
                tcm.removeColumn(tcm.getColumn(0));
            }
            for (ColumnSpec spec : specs) {
                if (spec.minLevel.ordinal() <= level.ordinal()
                        && spec.modelIndex >= 0 && spec.modelIndex < capturedColumns.length) {
                    TableColumn col = capturedColumns[spec.modelIndex];
                    col.setPreferredWidth(spec.prefWidth);
                    col.setMinWidth(spec.minWidth);
                    col.setMaxWidth(spec.maxWidth);
                    tcm.addColumn(col);
                }
            }
            if (selectedRow >= 0 && selectedRow < table.getRowCount()) {
                table.setRowSelectionInterval(selectedRow, selectedRow);
            }
            table.revalidate();
            table.repaint();
            if (table.getTableHeader() != null) {
                table.getTableHeader().revalidate();
                table.getTableHeader().repaint();
            }
        }
    }

    // =========================================================================================
    // SCROLLBAR & SCROLLPANE STYLING
    // =========================================================================================

    public static final class SlimScrollBarUI extends BasicScrollBarUI {
        @Override
        protected void configureScrollBarColors() {
            thumbColor = new Color(0x14, 0x2B, 0x49, 75);
            trackColor = new Color(0, 0, 0, 0);
        }

        @Override protected JButton createDecreaseButton(int orientation) { return zeroButton(); }
        @Override protected JButton createIncreaseButton(int orientation) { return zeroButton(); }

        private static JButton zeroButton() {
            JButton b = new JButton();
            b.setPreferredSize(new Dimension(0, 0));
            b.setMinimumSize(new Dimension(0, 0));
            b.setMaximumSize(new Dimension(0, 0));
            return b;
        }

        @Override
        protected void paintTrack(Graphics g, JComponent c, Rectangle r) {
            if (r.isEmpty()) return;
            g.setColor(c.getBackground());
            g.fillRect(r.x, r.y, r.width, r.height);
        }

        @Override
        protected void paintThumb(Graphics g, JComponent c, Rectangle r) {
            if (r.isEmpty() || !scrollbar.isEnabled()) return;
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(isDragging || isThumbRollover() ? UIUtils.scrollThumbHover() : UIUtils.scrollThumb());
            g2.fillRoundRect(r.x + 2, r.y + 2, Math.max(4, r.width - 4), Math.max(4, r.height - 4), 6, 6);
            g2.dispose();
        }
    }

    public static JScrollPane styleScrollPane(JScrollPane sp, boolean withHairlineBorder) {
        sp.putClientProperty("foundya.hairline", Boolean.valueOf(withHairlineBorder));
        sp.setOpaque(true);
        sp.getVerticalScrollBar().setUnitIncrement(16);
        sp.getVerticalScrollBar().setUI(new SlimScrollBarUI());
        sp.getVerticalScrollBar().setPreferredSize(new Dimension(9, 0));
        sp.getVerticalScrollBar().setOpaque(true);
        sp.getHorizontalScrollBar().setUI(new SlimScrollBarUI());
        sp.getHorizontalScrollBar().setPreferredSize(new Dimension(0, 9));
        sp.getHorizontalScrollBar().setOpaque(true);
        refreshScrollPaneTheme(sp, UIUtils.bgSurface());
        return sp;
    }

    public static void refreshScrollPaneTheme(JScrollPane sp, Color viewportBg) {
        if (sp == null) return;
        Color bg = viewportBg != null ? viewportBg : UIUtils.bgSurface();
        boolean hairline = Boolean.TRUE.equals(sp.getClientProperty("foundya.hairline"));
        sp.setBorder(hairline ? new LineBorder(UIUtils.borderDivider(), 1, true) : BorderFactory.createEmptyBorder());
        sp.setBackground(bg);
        sp.getViewport().setBackground(bg);
        sp.getVerticalScrollBar().setBackground(bg);
        sp.getHorizontalScrollBar().setBackground(bg);
        JPanel corner = new JPanel();
        corner.setOpaque(true);
        corner.setBackground(bg);
        sp.setCorner(JScrollPane.LOWER_RIGHT_CORNER, corner);
        sp.repaint();
    }

    // =========================================================================================
    // MODERN TABLES & CELL RENDERERS
    // =========================================================================================

    public static void applyTableTheme(JTable table) {
        if (table == null) return;
        table.setBackground(UIUtils.bgSurface());
        table.setForeground(UIUtils.textPrimary());
        table.setGridColor(UIUtils.gridLine());
        table.setSelectionBackground(UIUtils.bgTableSelect());
        table.setSelectionForeground(UIUtils.textPrimary());
        if (table.getTableHeader() != null) {
            table.getTableHeader().setBackground(UIUtils.bgTableHeader());
            table.getTableHeader().repaint();
        }
        table.repaint();
    }

    public static void styleModernTable(JTable table) {
        table.setFont(UIUtils.FONT_REGULAR);
        table.setRowHeight(40);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setShowVerticalLines(false);
        table.setShowHorizontalLines(true);
        table.setIntercellSpacing(new Dimension(0, 1));
        table.setFillsViewportHeight(true);
        table.setBorder(null);

        JTableHeader header = table.getTableHeader();
        header.setReorderingAllowed(false);
        header.setPreferredSize(new Dimension(100, 38));
        header.setDefaultRenderer(new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable tbl, Object val, boolean sel, boolean focus, int row, int col) {
                JLabel lbl = (JLabel) super.getTableCellRendererComponent(tbl, val, sel, focus, row, col);
                lbl.setFont(new Font("Segoe UI", Font.BOLD, 12));
                lbl.setBackground(UIUtils.bgTableHeader());
                lbl.setForeground(UIUtils.textPrimary());
                lbl.setOpaque(true);
                lbl.setHorizontalAlignment(SwingConstants.LEFT);
                lbl.setBorder(new CompoundBorder(
                        BorderFactory.createMatteBorder(0, 0, 1, 0, UIUtils.borderInput()),
                        new EmptyBorder(0, 12, 0, 12)
                ));
                return lbl;
            }
        });

        table.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable tbl, Object val, boolean isSelected, boolean hasFocus, int row, int col) {
                JLabel lbl = (JLabel) super.getTableCellRendererComponent(tbl, val, isSelected, false, row, col);
                lbl.setFont(col == 0 ? new Font("Segoe UI", Font.BOLD, 12) : UIUtils.FONT_REGULAR);
                lbl.setForeground(col == 0 ? UIUtils.textAccent() : UIUtils.textPrimary());
                lbl.setBackground(rowBackground(tbl, isSelected, row));
                lbl.setBorder(new EmptyBorder(0, 12, 0, 12));
                lbl.setOpaque(true);
                return lbl;
            }
        });
        applyTableTheme(table);
    }

    private static Color rowBackground(JTable table, boolean isSelected, int row) {
        if (isSelected) return UIUtils.bgTableSelect();
        return (row % 2 == 0) ? UIUtils.bgSurface() : UIUtils.bgTableAlt();
    }

    private static JComponent badgeCellWrapper(JTable table, boolean isSelected, int row, JLabel badge) {
        return new BadgeCellComponent(
                rowBackground(table, isSelected, row),
                badge.getBackground(),
                badge.getForeground(),
                badge.getText() != null ? badge.getText() : "",
                badge.getIcon(),
                badge.getFont()
        );
    }

    @SuppressWarnings("serial")
    private static final class BadgeCellComponent extends JComponent {
        private final Color rowBg;
        private final Color pillBg;
        private final Color pillFg;
        private final String text;
        private final Icon icon;
        private final Font badgeFont;

        BadgeCellComponent(Color rowBg, Color pillBg, Color pillFg, String text, Icon icon, Font badgeFont) {
            this.rowBg = rowBg;
            this.pillBg = pillBg;
            this.pillFg = pillFg;
            this.text = text;
            this.icon = icon;
            this.badgeFont = badgeFont != null ? badgeFont : new Font("Segoe UI", Font.BOLD, 11);
            setOpaque(true);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            int w = getWidth(), h = getHeight();
            g2.setColor(rowBg);
            g2.fillRect(0, 0, w, h);

            g2.setFont(badgeFont);
            FontMetrics fm = g2.getFontMetrics();
            int iconW = icon != null ? icon.getIconWidth() + 5 : 0;
            int textW = fm.stringWidth(text);
            int contentW = iconW + textW;
            int maxPillW = Math.max(24, w - 16);
            int pw = Math.min(maxPillW, contentW + 16);
            int ph = Math.min(Math.max(22, fm.getHeight() + 6), Math.max(22, h - 8));
            int px = Math.max(8, (w - pw) / 2);
            int py = Math.max(2, (h - ph) / 2);

            g2.setColor(pillBg);
            g2.fill(new RoundRectangle2D.Double(px, py, pw, ph, 10, 10));

            int startX = px + Math.max(6, (pw - contentW) / 2);
            if (icon != null) {
                int iy = py + (ph - icon.getIconHeight()) / 2;
                icon.paintIcon(this, g2, startX, iy);
                startX += icon.getIconWidth() + 5;
            }
            g2.setColor(pillFg);
            int ty = py + (ph - fm.getHeight()) / 2 + fm.getAscent();
            g2.drawString(text, startX, ty);
            g2.dispose();
        }
    }

    public static TableCellRenderer statusBadgeRenderer() {
        return new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int col) {
                JLabel badge = UIUtils.getStatusBadge(value != null ? value.toString() : "");
                return badgeCellWrapper(table, isSelected, row, badge);
            }
        };
    }

    public static TableCellRenderer arrangementBadgeRenderer() {
        return new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int col) {
                String arr = value != null ? value.toString() : "";
                JLabel badge;
                if ("BUY".equalsIgnoreCase(arr)) badge = UIUtils.createBadge("BUY", UIUtils.badgeGreenBg(), UIUtils.badgeGreenText());
                else if ("TRADE".equalsIgnoreCase(arr)) badge = UIUtils.createBadge("TRADE", UIUtils.badgePurpleBg(), UIUtils.badgePurpleText());
                else if ("BORROW".equalsIgnoreCase(arr)) badge = UIUtils.createBadge("BORROW", UIUtils.badgeYellowBg(), UIUtils.badgeYellowText());
                else badge = UIUtils.createBadge(arr, UIUtils.badgeBlueBg(), UIUtils.badgeBlueText());
                return badgeCellWrapper(table, isSelected, row, badge);
            }
        };
    }

    public static TableCellRenderer roleBadgeRenderer() {
        return new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int col) {
                String role = value != null ? value.toString().toUpperCase() : "USER";
                JLabel badge = "ADMIN".equals(role)
                        ? UIUtils.createBadge("ADMIN", UIUtils.badgeYellowBg(), UIUtils.badgeYellowText())
                        : UIUtils.createBadge(role, UIUtils.badgeBlueBg(), UIUtils.badgeBlueText());
                return badgeCellWrapper(table, isSelected, row, badge);
            }
        };
    }

    public static TableCellRenderer securityFlagRenderer() {
        return new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int col) {
                int count = 0;
                if (value instanceof Number) {
                    count = ((Number) value).intValue();
                } else if (value != null) {
                    try { count = Integer.parseInt(value.toString().replaceAll("[^0-9]", "")); }
                    catch (Exception ignored) {}
                }
                JLabel badge;
                if (count <= 0) {
                    badge = UIUtils.createBadge("Clean", UIUtils.badgeGreenBg(), UIUtils.badgeGreenText());
                } else {
                    Color fg = UIUtils.badgeRedText();
                    badge = UIUtils.createBadge(count + (count == 1 ? " Flag" : " Flags"), UIUtils.badgeRedBg(), fg);
                    badge.setIcon(UIUtils.createVectorIcon(12, fg, UIUtils::renderAlertIcon));
                    badge.setIconTextGap(5);
                }
                return badgeCellWrapper(table, isSelected, row, badge);
            }
        };
    }

    // =========================================================================================
    // SURFACES, METRIC CARDS & GOLD DIVIDERS
    // =========================================================================================

    public static JPanel createSurfaceCard() {
        JPanel card = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
                int w = getWidth(), h = getHeight();
                g2.setColor(UIUtils.bgSurface());
                g2.fill(new RoundRectangle2D.Double(0.5, 0.5, w - 1.0, h - 1.0, 14, 14));
                g2.setStroke(new BasicStroke(1.0f));
                g2.setColor(UIUtils.borderCard());
                g2.draw(new RoundRectangle2D.Double(0.75, 0.75, w - 1.5, h - 1.5, 14, 14));
                g2.dispose();
            }
        };
        card.setOpaque(false);
        card.setBorder(new EmptyBorder(12, 16, 12, 16));
        return card;
    }

    public static JPanel createMetricCard(String title, JLabel valueLbl, Color accentColor, UIUtils.IconPainter iconPainter) {
        JPanel card = new JPanel(new BorderLayout(12, 0)) {
            @Override
            protected void paintComponent(Graphics g) {
                Color dynAccent = resolveMetricAccent(accentColor);
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
                int w = getWidth(), h = getHeight();
                g2.setColor(UIUtils.bgSurface());
                g2.fill(new RoundRectangle2D.Double(0.5, 0.5, w - 1.0, h - 1.0, 14, 14));
                Shape prevClip = g2.getClip();
                g2.clip(new RoundRectangle2D.Double(0.75, 0.75, w - 1.5, h - 1.5, 14, 14));
                g2.setColor(dynAccent);
                g2.fillRect(0, 0, 4, h);
                g2.setClip(prevClip);
                g2.setStroke(new BasicStroke(1.0f));
                g2.setColor(UIUtils.borderCard());
                g2.draw(new RoundRectangle2D.Double(0.75, 0.75, w - 1.5, h - 1.5, 14, 14));
                g2.dispose();
            }
        };
        card.setOpaque(false);
        card.setBorder(new EmptyBorder(10, 16, 10, 14));
        card.setPreferredSize(new Dimension(180, 68));

        JPanel textCol = new JPanel();
        textCol.setLayout(new BoxLayout(textCol, BoxLayout.Y_AXIS));
        textCol.setOpaque(false);

        valueLbl.setFont(new Font("Segoe UI", Font.BOLD, 22));
        valueLbl.setUI(new javax.swing.plaf.basic.BasicLabelUI() {
            @Override
            public void paint(Graphics g, JComponent c) {
                c.setForeground(UIUtils.textPrimary());
                super.paint(g, c);
            }
        });
        valueLbl.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel titleLbl = new JLabel(title) {
            @Override public Color getForeground() { return UIUtils.textSecondary(); }
        };
        titleLbl.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        titleLbl.setAlignmentX(Component.LEFT_ALIGNMENT);

        textCol.add(valueLbl);
        textCol.add(Box.createVerticalStrut(2));
        textCol.add(titleLbl);
        card.add(textCol, BorderLayout.CENTER);

        if (iconPainter != null) {
            JComponent iconBadge = new JComponent() {
                @Override
                protected void paintComponent(Graphics g) {
                    Color dynAccent = resolveMetricAccent(accentColor);
                    Graphics2D g2 = (Graphics2D) g.create();
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    g2.setColor(new Color(dynAccent.getRed(), dynAccent.getGreen(), dynAccent.getBlue(), UIUtils.isDarkMode() ? 42 : 24));
                    g2.fillOval(0, 0, 36, 36);
                    iconPainter.paint(g2, 9, 9, 18, dynAccent);
                    g2.dispose();
                }
            };
            iconBadge.setPreferredSize(new Dimension(36, 36));
            iconBadge.setMinimumSize(new Dimension(36, 36));
            iconBadge.setMaximumSize(new Dimension(36, 36));
            JPanel iconHolder = new JPanel(new GridBagLayout());
            iconHolder.setOpaque(false);
            iconHolder.add(iconBadge);
            card.add(iconHolder, BorderLayout.EAST);
        }
        return card;
    }

    private static Color resolveMetricAccent(Color lightAccent) {
        if (!UIUtils.isDarkMode()) return lightAccent;
        if (UIUtils.SECONDARY_NAVY.equals(lightAccent)) return UIUtils.CHAMPAGNE_GOLD;
        if (UIUtils.GREEN_TEXT.equals(lightAccent)) return UIUtils.badgeGreenText();
        if (UIUtils.YELLOW_TEXT.equals(lightAccent)) return UIUtils.badgeYellowText();
        if (UIUtils.RED_TEXT.equals(lightAccent)) return UIUtils.badgeRedText();
        if (UIUtils.PURPLE_TEXT.equals(lightAccent)) return UIUtils.badgePurpleText();
        return lightAccent;
    }

    public static JComponent createGoldDivider() {
        JComponent div = new JComponent() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                int w = getWidth();
                g2.setPaint(new LinearGradientPaint(0, 0, Math.max(1, w), 0,
                        new float[]{0f, 0.25f, 0.85f, 1f},
                        new Color[]{UIUtils.CHAMPAGNE_GOLD, UIUtils.CHAMPAGNE_GOLD,
                                new Color(0xD6, 0xAD, 0x61, 70), new Color(0xD6, 0xAD, 0x61, 0)}));
                g2.fillRect(0, 0, w, 2);
                g2.dispose();
            }
        };
        div.setPreferredSize(new Dimension(100, 2));
        div.setMaximumSize(new Dimension(Integer.MAX_VALUE, 2));
        div.setAlignmentX(Component.LEFT_ALIGNMENT);
        return div;
    }

    // =========================================================================================
    // STYLED INPUTS & CONTROLS
    // =========================================================================================

    @SuppressWarnings("serial")
    public static final class ModernTextField extends JTextField {
        private final String placeholder;
        private final UIUtils.IconPainter leadingIcon;
        private boolean focused = false;

        public ModernTextField(String placeholder, UIUtils.IconPainter leadingIcon) {
            this.placeholder = placeholder != null ? placeholder : "";
            this.leadingIcon = leadingIcon;
            setOpaque(false);
            setFont(new Font("Segoe UI", Font.PLAIN, 13));
            setForeground(UIUtils.textPrimary());
            setCaretColor(UIUtils.borderFocus());
            int leftPad = leadingIcon != null ? 34 : 12;
            setBorder(new EmptyBorder(6, leftPad, 6, 12));
            setPreferredSize(new Dimension(180, 36));
            setMinimumSize(new Dimension(105, 36));

            addFocusListener(new FocusAdapter() {
                @Override public void focusGained(FocusEvent e) { focused = true; repaint(); }
                @Override public void focusLost(FocusEvent e) { focused = false; repaint(); }
            });
        }

        @Override
        protected void paintComponent(Graphics g) {
            setForeground(UIUtils.textPrimary());
            setCaretColor(UIUtils.borderFocus());
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            int w = getWidth(), h = getHeight();
            g2.setColor(isEnabled() ? UIUtils.bgInput() : UIUtils.bgInputDisabled());
            g2.fill(new RoundRectangle2D.Double(1.0, 1.0, w - 2.0, h - 2.0, 10, 10));

            if (leadingIcon != null) {
                leadingIcon.paint(g2, 10, (h - 16) / 2, 16, focused ? UIUtils.textAccent() : UIUtils.textSecondary());
            }
            g2.dispose();

            super.paintComponent(g);

            if (getText().isEmpty() && !placeholder.isEmpty()) {
                Graphics2D gp = (Graphics2D) g.create();
                gp.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                gp.setFont(getFont());
                gp.setColor(UIUtils.textPlaceholder());
                Insets ins = getInsets();
                FontMetrics fm = gp.getFontMetrics();
                int maxW = Math.max(0, w - ins.left - ins.right);
                gp.clipRect(ins.left, 0, maxW, h);
                String drawText = placeholder;
                if (fm.stringWidth(drawText) > maxW && maxW > 12) {
                    int cut = drawText.length();
                    while (cut > 0 && fm.stringWidth(drawText.substring(0, cut) + "...") > maxW) {
                        cut--;
                    }
                    drawText = drawText.substring(0, cut) + "...";
                }
                int ty = (h - fm.getHeight()) / 2 + fm.getAscent();
                gp.drawString(drawText, ins.left, ty);
                gp.dispose();
            }
        }

        @Override
        protected void paintBorder(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            g2.setStroke(new BasicStroke(focused ? 1.5f : 1.1f));
            g2.setColor(focused ? UIUtils.borderFocus() : UIUtils.borderInput());
            g2.draw(new RoundRectangle2D.Double(1.0, 1.0, getWidth() - 2.0, getHeight() - 2.0, 10, 10));
            g2.dispose();
        }
    }

    public static void styleTextArea(JTextArea area) {
        area.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        area.setForeground(UIUtils.textPrimary());
        area.setCaretColor(UIUtils.borderFocus());
        area.setBackground(UIUtils.bgInput());
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setBorder(new EmptyBorder(8, 10, 8, 10));
    }

    public static void styleComboBox(JComboBox<?> combo) {
        combo.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        combo.setUI(new ModernComboBoxUI());
        combo.setOpaque(false);
        combo.setBorder(new EmptyBorder(0, 2, 0, 2));
        combo.setPreferredSize(new Dimension(Math.max(150, combo.getPreferredSize().width), 36));
        combo.setFocusable(false);
        combo.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean isSelected, boolean cellHasFocus) {
                JLabel lbl = (JLabel) super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
                lbl.setFont(new Font("Segoe UI", Font.PLAIN, 13));
                if (index == -1) {
                    lbl.setOpaque(false);
                } else {
                    lbl.setOpaque(true);
                    lbl.setBackground(isSelected ? UIUtils.bgTableSelect() : UIUtils.bgSurface());
                }
                lbl.setForeground(UIUtils.textPrimary());
                lbl.setBorder(new EmptyBorder(4, 10, 4, 10));
                return lbl;
            }
        });
        applyComboTheme(combo);
    }

    public static void applyComboTheme(JComboBox<?> combo) {
        if (combo == null) return;
        combo.setBackground(UIUtils.bgInput());
        combo.setForeground(UIUtils.textPrimary());
        combo.revalidate();
        combo.repaint();
    }

    private static final class ModernComboBoxUI extends BasicComboBoxUI {
        @Override
        protected void installDefaults() {
            super.installDefaults();
            comboBox.setOpaque(false);
        }

        @Override
        protected JButton createArrowButton() {
            JButton btn = new JButton() {
                @Override
                protected void paintComponent(Graphics g) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
                    double cx = getWidth() / 2.0;
                    double cy = getHeight() / 2.0 + 1.0;
                    Path2D.Double chevron = new Path2D.Double();
                    chevron.moveTo(cx - 4.0, cy - 2.5);
                    chevron.lineTo(cx, cy + 2.0);
                    chevron.lineTo(cx + 4.0, cy - 2.5);
                    g2.setColor(getModel().isRollover() ? UIUtils.textAccent() : UIUtils.textSecondary());
                    g2.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                    g2.draw(chevron);
                    g2.dispose();
                }
            };
            btn.setPreferredSize(new Dimension(28, 32));
            btn.setContentAreaFilled(false);
            btn.setBorderPainted(false);
            btn.setFocusPainted(false);
            btn.setOpaque(false);
            btn.setCursor(new Cursor(Cursor.HAND_CURSOR));
            return btn;
        }

        @Override
        public void paint(Graphics g, JComponent c) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            int w = c.getWidth(), h = c.getHeight();
            Shape round = new RoundRectangle2D.Double(0.5, 0.5, w - 1.0, h - 1.0, 14, 14);
            g2.setColor(UIUtils.bgInput());
            g2.fill(round);
            g2.setColor(UIUtils.borderInput());
            g2.setStroke(new BasicStroke(1.1f));
            g2.draw(round);
            g2.dispose();

            Rectangle r = rectangleForCurrentValue();
            if (r != null && r.width > 0 && r.height > 0) {
                paintCurrentValue(g, r, comboBox.hasFocus());
            }
        }

        @Override
        public void paintCurrentValueBackground(Graphics g, Rectangle bounds, boolean hasFocus) {
            // Painted cleanly by paint(...) rounded container
        }

        @Override
        public void paintCurrentValue(Graphics g, Rectangle bounds, boolean hasFocus) {
            if (bounds == null || bounds.width <= 0 || bounds.height <= 0) return;
            @SuppressWarnings("unchecked")
            ListCellRenderer<Object> renderer = (ListCellRenderer<Object>) comboBox.getRenderer();
            Component c = renderer.getListCellRendererComponent(listBox, comboBox.getSelectedItem(), -1, false, false);
            c.setFont(comboBox.getFont());
            c.setForeground(UIUtils.textPrimary());
            if (c instanceof JComponent) {
                ((JComponent) c).setOpaque(false);
            }
            boolean shouldValidate = (c instanceof JPanel);
            currentValuePane.paintComponent(g, c, comboBox, bounds.x, bounds.y, bounds.width, bounds.height, shouldValidate);
        }

        @Override
        protected ComboPopup createPopup() {
            return new BasicComboPopup(comboBox) {
                @Override
                protected void configurePopup() {
                    super.configurePopup();
                    setBorder(new LineBorder(UIUtils.borderCard(), 1));
                }

                @Override
                protected void configureList() {
                    super.configureList();
                    list.setBackground(UIUtils.bgSurface());
                    list.setForeground(UIUtils.textPrimary());
                    list.setSelectionBackground(UIUtils.bgTableSelect());
                    list.setSelectionForeground(UIUtils.textPrimary());
                }

                @Override
                public void show() {
                    setBorder(new LineBorder(UIUtils.borderCard(), 1));
                    list.setBackground(UIUtils.bgSurface());
                    list.setForeground(UIUtils.textPrimary());
                    list.setSelectionBackground(UIUtils.bgTableSelect());
                    list.setSelectionForeground(UIUtils.textPrimary());
                    super.show();
                }
            };
        }
    }

    // =========================================================================================
    // STYLED ACTION BUTTONS (CRISP SUB-PIXEL OUTLINES & COMPACT ICON-ONLY TOGGLE)
    // =========================================================================================

    @SuppressWarnings("serial")
    public static final class ActionButton extends JButton {
        private final String baseText;
        private final ButtonVariant variant;
        private final UIUtils.IconPainter iconPainter;
        private boolean iconOnly = false;

        public ActionButton(String text, ButtonVariant variant, UIUtils.IconPainter iconPainter) {
            super(text);
            this.baseText = text != null ? text : "";
            this.variant = variant;
            this.iconPainter = iconPainter;

            setFont(new Font("Segoe UI", Font.BOLD, 12));
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setOpaque(false);
            setBorder(new EmptyBorder(8, 16, 8, 16));
            setCursor(new Cursor(Cursor.HAND_CURSOR));
        }

        public void setIconOnly(boolean iconOnly) {
            if (iconPainter == null) return;
            this.iconOnly = iconOnly;
            setToolTipText(baseText.isEmpty() ? null : baseText);
            revalidate();
            repaint();
        }

        public boolean isIconOnly() {
            return iconOnly;
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);

            int w = getWidth(), h = getHeight();
            ButtonModel m = getModel();
            boolean enabled = isEnabled();
            boolean pressed = enabled && m.isPressed();
            boolean hover = enabled && m.isRollover();

            Color bgTop, bgBot, borderCol, fgCol;
            boolean dark = UIUtils.isDarkMode();
            switch (variant) {
                case PRIMARY:
                    if (dark) {
                        bgTop = !enabled ? new Color(0x33, 0x41, 0x55) : pressed ? new Color(0x0A, 0x20, 0x3D) : hover ? new Color(0x1E, 0x4A, 0x80) : new Color(0x18, 0x3C, 0x68);
                        bgBot = !enabled ? new Color(0x33, 0x41, 0x55) : pressed ? new Color(0x0A, 0x20, 0x3D) : new Color(0x0E, 0x26, 0x46);
                        borderCol = enabled ? new Color(0xD6, 0xAD, 0x61, hover ? 250 : 185) : new Color(0x33, 0x41, 0x55);
                        fgCol = Color.WHITE;
                    } else {
                        bgTop = !enabled ? new Color(0x94, 0xA3, 0xB8) : pressed ? new Color(0x05, 0x13, 0x26) : hover ? new Color(0x16, 0x3D, 0x6B) : UIUtils.SECONDARY_NAVY;
                        bgBot = !enabled ? new Color(0x94, 0xA3, 0xB8) : pressed ? new Color(0x05, 0x13, 0x26) : UIUtils.DEEP_NAVY;
                        borderCol = enabled ? new Color(0xD6, 0xAD, 0x61, hover ? 235 : 150) : new Color(0x94, 0xA3, 0xB8);
                        fgCol = Color.WHITE;
                    }
                    break;
                case SUCCESS:
                    bgTop = !enabled ? new Color(0x86, 0xEF, 0xAC) : pressed ? new Color(0x14, 0x6C, 0x35) : hover ? new Color(0x19, 0x94, 0x47) : new Color(0x15, 0x80, 0x3D);
                    bgBot = bgTop;
                    borderCol = bgTop.darker();
                    fgCol = Color.WHITE;
                    break;
                case DANGER:
                    bgTop = !enabled ? new Color(0xFC, 0xA5, 0xA5) : pressed ? new Color(0x99, 0x1B, 0x1B) : hover ? new Color(0xD9, 0x26, 0x26) : new Color(0xB9, 0x1C, 0x1C);
                    bgBot = bgTop;
                    borderCol = bgTop.darker();
                    fgCol = Color.WHITE;
                    break;
                case DANGER_OUTLINE:
                    if (dark) {
                        bgTop = !enabled ? new Color(0x14, 0x22, 0x36) : pressed ? new Color(0x47, 0x1A, 0x22) : hover ? new Color(0x38, 0x1B, 0x24) : new Color(0x2B, 0x18, 0x20);
                        bgBot = bgTop;
                        borderCol = !enabled ? UIUtils.borderInput() : new Color(0xF8, 0x71, 0x71, hover ? 230 : 160);
                        fgCol = !enabled ? UIUtils.textSecondary() : UIUtils.badgeRedText();
                    } else {
                        bgTop = !enabled ? new Color(0xF8, 0xFA, 0xFC) : pressed ? new Color(0xFE, 0xE2, 0xE2) : hover ? new Color(0xFE, 0xF2, 0xF2) : Color.WHITE;
                        bgBot = bgTop;
                        borderCol = !enabled ? UIUtils.INPUT_BORDER : new Color(0xDC, 0x26, 0x26, hover ? 230 : 170);
                        fgCol = !enabled ? UIUtils.SECONDARY_TEXT : new Color(0xB9, 0x1C, 0x1C);
                    }
                    break;
                case GHOST_DARK:
                    bgTop = !enabled ? new Color(0x14, 0x2F, 0x52) : pressed ? new Color(0x1E, 0x45, 0x76) : hover ? new Color(0x1A, 0x3D, 0x6A) : new Color(0x11, 0x2B, 0x4E);
                    bgBot = bgTop;
                    borderCol = hover ? new Color(0xD6, 0xAD, 0x61, 200) : new Color(0x3B, 0x59, 0x82);
                    fgCol = enabled ? Color.WHITE : new Color(0x94, 0xA3, 0xB8);
                    break;
                case SECONDARY:
                default:
                    if (dark) {
                        bgTop = !enabled ? new Color(0x13, 0x23, 0x39) : pressed ? new Color(0x1D, 0x3C, 0x64) : hover ? new Color(0x19, 0x35, 0x58) : new Color(0x15, 0x2B, 0x47);
                        bgBot = bgTop;
                        borderCol = hover && enabled ? UIUtils.CHAMPAGNE_GOLD : UIUtils.borderInput();
                        fgCol = enabled ? UIUtils.textPrimary() : UIUtils.textSecondary();
                    } else {
                        bgTop = !enabled ? new Color(0xF1, 0xF5, 0xF9) : pressed ? new Color(0xE2, 0xE8, 0xF0) : hover ? new Color(0xF0, 0xF5, 0xFB) : Color.WHITE;
                        bgBot = bgTop;
                        borderCol = hover && enabled ? UIUtils.SECONDARY_NAVY : UIUtils.INPUT_BORDER;
                        fgCol = enabled ? UIUtils.SECONDARY_NAVY : UIUtils.SECONDARY_TEXT;
                    }
                    break;
            }

            g2.setPaint(new GradientPaint(0, 0, bgTop, 0, h, bgBot));
            g2.fill(new RoundRectangle2D.Double(0.5, 0.5, w - 1.0, h - 1.0, 10, 10));
            g2.setStroke(new BasicStroke(1.1f));
            g2.setColor(borderCol);
            g2.draw(new RoundRectangle2D.Double(0.75, 0.75, w - 1.5, h - 1.5, 10, 10));

            if (iconOnly && iconPainter != null) {
                int iconSize = 16;
                iconPainter.paint(g2, (w - iconSize) / 2, (h - iconSize) / 2, iconSize, fgCol);
            } else {
                String lbl = getText();
                g2.setFont(getFont());
                FontMetrics fm = g2.getFontMetrics();
                int iconSize = iconPainter != null ? 15 : 0;
                int gap = (iconPainter != null && lbl != null && !lbl.isEmpty()) ? 8 : 0;
                int textW = lbl != null ? fm.stringWidth(lbl) : 0;
                int totalW = iconSize + gap + textW;
                int sx = (w - totalW) / 2;

                if (iconPainter != null) {
                    iconPainter.paint(g2, sx, (h - iconSize) / 2, iconSize, fgCol);
                    sx += iconSize + gap;
                }
                if (lbl != null && !lbl.isEmpty()) {
                    g2.setColor(fgCol);
                    g2.drawString(lbl, sx, (h - fm.getHeight()) / 2 + fm.getAscent());
                }
            }
            g2.dispose();
        }

        @Override
        public Dimension getPreferredSize() {
            if (iconOnly && iconPainter != null) {
                return new Dimension(40, 36);
            }
            FontMetrics fm = getFontMetrics(getFont());
            int textW = fm.stringWidth(baseText);
            int iconExtra = iconPainter != null ? 24 : 0;
            return new Dimension(Math.max(82, textW + 32 + iconExtra), 36);
        }

        @Override
        public Dimension getMinimumSize() {
            return getPreferredSize();
        }
    }

    public static ActionButton createActionButton(String text, ButtonVariant variant, UIUtils.IconPainter iconPainter) {
        return new ActionButton(text, variant, iconPainter);
    }

    // =========================================================================================
    // CONTEXTUAL DETAIL INSPECTOR SHELL (ZERO HORIZONTAL CLIPPING, GENEROUS DESCRIPTION SPACE)
    // =========================================================================================

    @SuppressWarnings("serial")
    private static final class ScrollableBodyPanel extends JPanel implements Scrollable {
        ScrollableBodyPanel() {
            setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
            setOpaque(true);
            setBorder(new EmptyBorder(14, 18, 16, 16));
        }

        @Override public Color getBackground() { return UIUtils.bgSurface(); }
        @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        @Override public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return 16; }
        @Override public int getScrollableBlockIncrement(Rectangle r, int o, int d) { return 72; }
        @Override public boolean getScrollableTracksViewportWidth() { return true; }
        @Override public boolean getScrollableTracksViewportHeight() { return false; }
    }

    private static JTextArea createWrappingArea(String text, Font font, Color fg) {
        JTextArea area = new JTextArea(text != null && !text.isEmpty() ? text : "—");
        area.setFont(font);
        area.setForeground(fg);
        area.setOpaque(false);
        area.setEditable(false);
        area.setFocusable(false);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setColumns(1);
        area.setRows(0);
        area.setBorder(null);
        return area;
    }

    @SuppressWarnings("serial")
    public static final class InspectorShell extends JPanel {
        private final ScrollableBodyPanel bodyPanel;
        private final JScrollPane bodyScroll;
        private final JPanel footerPanel;

        public InspectorShell() {
            setOpaque(false);
            setLayout(new BorderLayout());
            setPreferredSize(new Dimension(420, 0));
            setMinimumSize(new Dimension(390, 0));

            JPanel frame = new JPanel(new BorderLayout()) {
                @Override
                protected void paintComponent(Graphics g) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
                    int w = getWidth(), h = getHeight();
                    g2.setColor(UIUtils.bgSurface());
                    g2.fill(new RoundRectangle2D.Double(0.5, 0.5, w - 1.0, h - 1.0, 14, 14));
                    Shape prev = g2.getClip();
                    g2.clip(new RoundRectangle2D.Double(0.75, 0.75, w - 1.5, h - 1.5, 14, 14));
                    g2.setPaint(new GradientPaint(0, 0, UIUtils.DEEP_NAVY, w, 0, UIUtils.SECONDARY_NAVY));
                    g2.fillRect(0, 0, w, 5);
                    g2.setColor(UIUtils.CHAMPAGNE_GOLD);
                    g2.fillRect(0, 5, w, 2);
                    g2.setClip(prev);

                    g2.setStroke(new BasicStroke(1.0f));
                    g2.setColor(UIUtils.borderCard());
                    g2.draw(new RoundRectangle2D.Double(0.75, 0.75, w - 1.5, h - 1.5, 14, 14));
                    g2.dispose();
                }
            };
            frame.setOpaque(false);
            frame.setBorder(new EmptyBorder(8, 1, 1, 1));

            bodyPanel = new ScrollableBodyPanel();
            bodyScroll = styleScrollPane(new JScrollPane(bodyPanel,
                    ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                    ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER), false);
            frame.add(bodyScroll, BorderLayout.CENTER);

            footerPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 10)) {
                @Override public Color getBackground() { return UIUtils.bgFooter(); }
            };
            footerPanel.setBorder(new CompoundBorder(
                    BorderFactory.createMatteBorder(1, 0, 0, 0, UIUtils.borderDivider()),
                    new EmptyBorder(2, 12, 2, 12)
            ));
            footerPanel.setVisible(false);
            frame.add(footerPanel, BorderLayout.SOUTH);

            add(frame, BorderLayout.CENTER);
        }

        public void refreshTheme() {
            refreshScrollPaneTheme(bodyScroll, UIUtils.bgSurface());
            footerPanel.setBorder(new CompoundBorder(
                    BorderFactory.createMatteBorder(1, 0, 0, 0, UIUtils.borderDivider()),
                    new EmptyBorder(2, 12, 2, 12)
            ));
            revalidate();
            repaint();
        }

        public void showEmpty(String title, String hint, UIUtils.IconPainter iconPainter) {
            bodyPanel.removeAll();
            footerPanel.removeAll();
            footerPanel.setVisible(false);

            bodyPanel.add(Box.createVerticalGlue());

            JPanel center = new JPanel();
            center.setLayout(new BoxLayout(center, BoxLayout.Y_AXIS));
            center.setOpaque(false);
            center.setAlignmentX(Component.CENTER_ALIGNMENT);

            if (iconPainter != null) {
                JComponent emblem = new JComponent() {
                    @Override
                    protected void paintComponent(Graphics g) {
                        Graphics2D g2 = (Graphics2D) g.create();
                        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                        g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
                        g2.setColor(UIUtils.bgSurfaceSubtle());
                        g2.fill(new Ellipse2D.Double(1, 1, 54, 54));
                        g2.setColor(UIUtils.CHAMPAGNE_GOLD);
                        g2.setStroke(new BasicStroke(1.2f));
                        g2.draw(new Ellipse2D.Double(1, 1, 54, 54));
                        iconPainter.paint(g2, 15, 15, 26, UIUtils.textAccent());
                        g2.dispose();
                    }
                };
                emblem.setPreferredSize(new Dimension(56, 56));
                emblem.setMaximumSize(new Dimension(56, 56));
                emblem.setAlignmentX(Component.CENTER_ALIGNMENT);
                center.add(emblem);
                center.add(Box.createVerticalStrut(14));
            }

            JLabel tLbl = new JLabel(title);
            tLbl.setFont(new Font("Georgia", Font.BOLD, 16));
            tLbl.setForeground(UIUtils.textPrimary());
            tLbl.setAlignmentX(Component.CENTER_ALIGNMENT);
            center.add(tLbl);
            center.add(Box.createVerticalStrut(6));

            JLabel hLbl = new JLabel(
                    "<html><div style='text-align:center; width:230px;'>" + escapeHtml(hint) + "</div></html>",
                    SwingConstants.CENTER
            );
            hLbl.setFont(UIUtils.FONT_SMALL);
            hLbl.setForeground(UIUtils.textSecondary());
            hLbl.setAlignmentX(Component.CENTER_ALIGNMENT);
            hLbl.setBorder(new EmptyBorder(0, 12, 0, 12));
            center.add(hLbl);

            bodyPanel.add(center);
            bodyPanel.add(Box.createVerticalGlue());
            revalidate();
            repaint();
        }

        public void beginDetail(String title, String refTag, JLabel... badges) {
            bodyPanel.removeAll();
            footerPanel.removeAll();
            footerPanel.setVisible(false);

            if ((refTag != null && !refTag.isEmpty()) || badges.length > 0) {
                JPanel tagRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
                tagRow.setOpaque(false);
                tagRow.setAlignmentX(Component.LEFT_ALIGNMENT);
                if (refTag != null && !refTag.isEmpty()) {
                    tagRow.add(UIUtils.createBadge(refTag, UIUtils.bgPillTrack(), UIUtils.textAccent()));
                }
                for (JLabel b : badges) {
                    if (b != null) tagRow.add(b);
                }
                tagRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
                bodyPanel.add(tagRow);
                bodyPanel.add(Box.createVerticalStrut(8));
            }

            JTextArea heading = createWrappingArea(title, new Font("Georgia", Font.BOLD, 18), UIUtils.textPrimary());
            JPanel headWrap = new JPanel(new BorderLayout());
            headWrap.setOpaque(false);
            headWrap.setAlignmentX(Component.LEFT_ALIGNMENT);
            headWrap.add(heading, BorderLayout.CENTER);
            headWrap.setMaximumSize(new Dimension(Integer.MAX_VALUE, 84));
            bodyPanel.add(headWrap);
            bodyPanel.add(Box.createVerticalStrut(10));
            bodyPanel.add(createGoldDivider());
            bodyPanel.add(Box.createVerticalStrut(12));
        }

        public void addMetaRow(String label, String value) {
            JPanel row = new JPanel(new GridBagLayout());
            row.setOpaque(false);
            row.setAlignmentX(Component.LEFT_ALIGNMENT);
            row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 64));

            GridBagConstraints gbc = new GridBagConstraints();
            gbc.gridy = 0;
            gbc.anchor = GridBagConstraints.NORTHWEST;

            JLabel kLbl = new JLabel(label);
            kLbl.setFont(new Font("Segoe UI", Font.BOLD, 12));
            kLbl.setForeground(UIUtils.textSecondary());
            kLbl.setPreferredSize(new Dimension(112, 18));
            gbc.gridx = 0;
            gbc.weightx = 0;
            gbc.fill = GridBagConstraints.NONE;
            row.add(kLbl, gbc);

            JTextArea vArea = createWrappingArea(value, new Font("Segoe UI", Font.PLAIN, 12), UIUtils.textPrimary());
            gbc.gridx = 1;
            gbc.weightx = 1.0;
            gbc.fill = GridBagConstraints.HORIZONTAL;
            gbc.insets = new Insets(0, 10, 0, 0);
            row.add(vArea, gbc);

            bodyPanel.add(row);
            bodyPanel.add(Box.createVerticalStrut(6));
        }

        public void addSectionBox(String title, String content) {
            bodyPanel.add(Box.createVerticalStrut(6));
            JLabel secTitle = new JLabel(title);
            secTitle.setFont(new Font("Segoe UI", Font.BOLD, 12));
            secTitle.setForeground(UIUtils.textAccent());
            secTitle.setAlignmentX(Component.LEFT_ALIGNMENT);
            bodyPanel.add(secTitle);
            bodyPanel.add(Box.createVerticalStrut(6));

            JPanel box = new JPanel(new BorderLayout()) {
                @Override
                protected void paintComponent(Graphics g) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
                    int w = getWidth(), h = getHeight();
                    g2.setColor(UIUtils.bgSurfaceSubtle());
                    g2.fill(new RoundRectangle2D.Double(0.5, 0.5, w - 1.0, h - 1.0, 10, 10));
                    g2.setColor(UIUtils.borderDivider());
                    g2.draw(new RoundRectangle2D.Double(0.75, 0.75, w - 1.5, h - 1.5, 10, 10));
                    g2.dispose();
                }
            };
            box.setOpaque(false);
            box.setAlignmentX(Component.LEFT_ALIGNMENT);
            box.setBorder(new EmptyBorder(10, 12, 12, 12));

            JTextArea area = createWrappingArea(content, new Font("Segoe UI", Font.PLAIN, 13), UIUtils.textPrimary());
            area.setMinimumSize(new Dimension(120, 48));
            box.add(area, BorderLayout.CENTER);
            box.setMinimumSize(new Dimension(140, 74));
            box.setMaximumSize(new Dimension(Integer.MAX_VALUE, 260));

            bodyPanel.add(box);
            bodyPanel.add(Box.createVerticalStrut(8));
        }

        public void addSectionHeader(String title) {
            bodyPanel.add(Box.createVerticalStrut(8));
            JLabel lbl = new JLabel(title);
            lbl.setFont(new Font("Segoe UI", Font.BOLD, 12));
            lbl.setForeground(UIUtils.textAccent());
            lbl.setAlignmentX(Component.LEFT_ALIGNMENT);
            bodyPanel.add(lbl);
            bodyPanel.add(Box.createVerticalStrut(6));
        }

        public void addSubItemCard(String primary, String secondary, JLabel badge) {
            JPanel card = new JPanel(new BorderLayout(8, 4)) {
                @Override
                protected void paintComponent(Graphics g) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
                    int w = getWidth(), h = getHeight();
                    g2.setColor(UIUtils.bgSurfaceSubtle());
                    g2.fill(new RoundRectangle2D.Double(0.5, 0.5, w - 1.0, h - 1.0, 10, 10));
                    g2.setColor(UIUtils.borderDivider());
                    g2.draw(new RoundRectangle2D.Double(0.75, 0.75, w - 1.5, h - 1.5, 10, 10));
                    g2.dispose();
                }
            };
            card.setOpaque(false);
            card.setBorder(new EmptyBorder(8, 11, 8, 11));
            card.setAlignmentX(Component.LEFT_ALIGNMENT);

            JTextArea pArea = createWrappingArea(primary, new Font("Segoe UI", Font.BOLD, 12), UIUtils.textPrimary());
            card.add(pArea, BorderLayout.CENTER);

            if (badge != null) {
                JPanel bWrap = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
                bWrap.setOpaque(false);
                bWrap.add(badge);
                card.add(bWrap, BorderLayout.EAST);
            }
            if (secondary != null && !secondary.isEmpty()) {
                JTextArea sArea = createWrappingArea(secondary, new Font("Segoe UI", Font.PLAIN, 11), UIUtils.textSecondary());
                card.add(sArea, BorderLayout.SOUTH);
            }
            card.setMaximumSize(new Dimension(Integer.MAX_VALUE, 120));
            bodyPanel.add(card);
            bodyPanel.add(Box.createVerticalStrut(6));
        }

        public void setActions(JButton... buttons) {
            footerPanel.removeAll();
            boolean any = false;
            for (JButton b : buttons) {
                if (b != null) {
                    footerPanel.add(b);
                    any = true;
                }
            }
            footerPanel.setVisible(any);
            footerPanel.revalidate();
            footerPanel.repaint();
        }

        public void finishDetail() {
            bodyPanel.add(Box.createVerticalGlue());
            bodyPanel.revalidate();
            bodyPanel.repaint();
            revalidate();
            repaint();
        }
    }

    // =========================================================================================
    // THEMED MODAL DIALOG SHELL
    // =========================================================================================

    public static Frame findOwnerFrame(Component c) {
        if (c instanceof Frame) return (Frame) c;
        Window w = SwingUtilities.getWindowAncestor(c);
        return (w instanceof Frame) ? (Frame) w : null;
    }

    public static JDialog createModalDialog(Frame owner, String title, String subtitle, int width, int height) {
        JDialog dlg = new JDialog(owner, title, true);
        dlg.setSize(width, height);
        dlg.setMinimumSize(new Dimension(Math.min(width, 420), Math.min(height, 260)));
        dlg.setLocationRelativeTo(owner);
        dlg.setLayout(new BorderLayout());
        dlg.getContentPane().setBackground(UIUtils.bgCanvas());

        Image icon = UIUtils.loadImage("resources/FoundYa_Design_Assets/FoundYa_App_Icon_512.png");
        if (icon != null) dlg.setIconImage(icon);

        JPanel header = new JPanel() {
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
        header.setLayout(new BoxLayout(header, BoxLayout.Y_AXIS));
        header.setOpaque(false);
        header.setBorder(new EmptyBorder(14, 22, 16, 22));

        JLabel titleLbl = new JLabel(title);
        titleLbl.setFont(new Font("Georgia", Font.BOLD, 18));
        titleLbl.setForeground(Color.WHITE);
        titleLbl.setAlignmentX(Component.LEFT_ALIGNMENT);
        header.add(titleLbl);

        if (subtitle != null && !subtitle.trim().isEmpty()) {
            header.add(Box.createVerticalStrut(3));
            JLabel subLbl = new JLabel(subtitle);
            subLbl.setFont(new Font("Segoe UI", Font.PLAIN, 12));
            subLbl.setForeground(new Color(0xC5, 0xD6, 0xEA));
            subLbl.setAlignmentX(Component.LEFT_ALIGNMENT);
            header.add(subLbl);
        }

        dlg.add(header, BorderLayout.NORTH);
        return dlg;
    }

    public static JPanel createDialogFooter(JButton... buttons) {
        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 12));
        footer.setBackground(UIUtils.bgFooter());
        footer.setBorder(new CompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, UIUtils.borderDivider()),
                new EmptyBorder(0, 12, 0, 12)
        ));
        for (JButton b : buttons) {
            if (b != null) footer.add(b);
        }
        return footer;
    }

    public static JLabel createFormLabel(String text) {
        JLabel lbl = new JLabel(text);
        lbl.setFont(new Font("Segoe UI", Font.BOLD, 12));
        lbl.setForeground(UIUtils.textPrimary());
        return lbl;
    }

    /** Clean themed modal replacement for JOptionPane.showInputDialog. Returns null if cancelled. */
    public static String showStyledInputDialog(Component parent, String title, String subtitle, String prompt, String initialValue) {
        Frame owner = findOwnerFrame(parent);
        JDialog dlg = createModalDialog(owner, title, subtitle, 460, 260);
        final String[] result = {null};

        JPanel body = new JPanel();
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        body.setBackground(UIUtils.bgCanvas());
        body.setBorder(new EmptyBorder(18, 22, 16, 22));

        JLabel promptLbl = createFormLabel(prompt);
        promptLbl.setAlignmentX(Component.LEFT_ALIGNMENT);
        body.add(promptLbl);
        body.add(Box.createVerticalStrut(8));

        ModernTextField input = new ModernTextField("", null);
        if (initialValue != null) input.setText(initialValue);
        input.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        input.setAlignmentX(Component.LEFT_ALIGNMENT);
        body.add(input);

        dlg.add(body, BorderLayout.CENTER);

        JButton cancelBtn = createActionButton("Cancel", ButtonVariant.SECONDARY, null);
        cancelBtn.addActionListener(e -> dlg.dispose());

        JButton confirmBtn = createActionButton("Confirm", ButtonVariant.PRIMARY, UIUtils::renderCheckCircleIcon);
        Runnable submit = () -> {
            result[0] = input.getText();
            dlg.dispose();
        };
        confirmBtn.addActionListener(e -> submit.run());
        input.addActionListener(e -> submit.run());

        dlg.add(createDialogFooter(cancelBtn, confirmBtn), BorderLayout.SOUTH);
        SwingUtilities.invokeLater(input::requestFocusInWindow);
        dlg.setVisible(true);
        return result[0];
    }

    public static String escapeHtml(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\n", "<br>");
    }
}
