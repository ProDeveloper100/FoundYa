package foundya.ui;

import foundya.model.Notification;
import foundya.model.User;
import foundya.repository.CatalogRepository;
import foundya.service.SessionContext;
import foundya.ui.AppWidgets.ButtonVariant;

import javax.swing.*;
import javax.swing.border.CompoundBorder;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import java.awt.*;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.geom.RoundRectangle2D;
import java.util.List;

/**
 * FoundYa themed modal dialog displaying user system alerts and status updates.
 * Spacious, resizable, supports one-click expand/restore, and wraps multi-line messages cleanly.
 */
@SuppressWarnings("serial")
public class NotificationDialog extends JDialog {
    private final CatalogRepository catalogRepo;
    private final Runnable onDismiss;

    private boolean expanded = false;
    private Rectangle normalBounds;
    private JButton expandBtn;
    private JPanel cardList;

    public NotificationDialog(Frame parent, CatalogRepository catalogRepo, Runnable onDismiss) {
        super(parent, "Notifications & System Alerts", true);
        this.catalogRepo = catalogRepo;
        this.onDismiss = onDismiss;

        setSize(760, 640);
        setMinimumSize(new Dimension(560, 460));
        setResizable(true);
        setLocationRelativeTo(parent);
        setLayout(new BorderLayout());
        getContentPane().setBackground(UIUtils.bgCanvas());

        Image appIcon = UIUtils.loadImage("resources/FoundYa_Design_Assets/FoundYa_App_Icon_512.png");
        if (appIcon != null) setIconImage(appIcon);

        initUI();

        addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                if (cardList != null) {
                    cardList.revalidate();
                    SwingUtilities.invokeLater(() -> {
                        if (cardList != null) {
                            cardList.revalidate();
                            cardList.repaint();
                        }
                    });
                }
            }
        });
    }

    private void initUI() {
        User u = SessionContext.getCurrentUser();
        if (u == null) {
            JLabel none = new JLabel("No active session.", SwingConstants.CENTER);
            none.setForeground(UIUtils.textPrimary());
            add(none, BorderLayout.CENTER);
            return;
        }

        List<Notification> list = catalogRepo.findNotificationsByUser(u.getId());
        int unreadCount = 0;
        for (Notification n : list) {
            if (!n.isRead()) unreadCount++;
        }

        // Deep Navy Header with Champagne Gold accent
        JPanel header = new JPanel(new BorderLayout(12, 0)) {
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
        header.setOpaque(false);
        header.setBorder(new EmptyBorder(14, 20, 16, 20));

        JPanel titleLeft = new JPanel(new BorderLayout(12, 0));
        titleLeft.setOpaque(false);
        JLabel bellLbl = new JLabel(UIUtils.createVectorIcon(20, UIUtils.CHAMPAGNE_GOLD, UIUtils::renderBellIcon));
        bellLbl.setVerticalAlignment(SwingConstants.CENTER);
        titleLeft.add(bellLbl, BorderLayout.WEST);

        JPanel titleText = new JPanel(new GridLayout(2, 1, 0, 2));
        titleText.setOpaque(false);
        JLabel title = new JLabel("Notifications & System Alerts");
        title.setFont(new Font("Georgia", Font.BOLD, 17));
        title.setForeground(Color.WHITE);
        JLabel sub = new JLabel("Account updates, verification outcomes, and peer contact releases");
        sub.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        sub.setForeground(new Color(0xC2, 0xD3, 0xE8));
        titleText.add(title);
        titleText.add(sub);
        titleLeft.add(titleText, BorderLayout.CENTER);

        JLabel unreadPill = UIUtils.createBadge(
                unreadCount + " New",
                unreadCount > 0 ? UIUtils.CHAMPAGNE_GOLD : new Color(0x1E, 0x3D, 0x64),
                unreadCount > 0 ? UIUtils.DEEP_NAVY : Color.WHITE
        );

        expandBtn = createExpandButton();
        JPanel rightRow = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        rightRow.setOpaque(false);
        rightRow.add(unreadPill);
        rightRow.add(expandBtn);

        JPanel pillWrap = new JPanel(new GridBagLayout());
        pillWrap.setOpaque(false);
        pillWrap.add(rightRow);

        header.add(titleLeft, BorderLayout.CENTER);
        header.add(pillWrap, BorderLayout.EAST);
        add(header, BorderLayout.NORTH);

        // Center Body
        JPanel bodyWrap = new JPanel(new BorderLayout());
        bodyWrap.setBackground(UIUtils.bgCanvas());
        bodyWrap.setBorder(new EmptyBorder(16, 20, 16, 20));

        if (list.isEmpty()) {
            JPanel emptyCard = AppWidgets.createSurfaceCard();
            emptyCard.setLayout(new GridBagLayout());
            JPanel stack = new JPanel();
            stack.setLayout(new BoxLayout(stack, BoxLayout.Y_AXIS));
            stack.setOpaque(false);
            JLabel lbl = new JLabel("You are all caught up");
            lbl.setFont(new Font("Georgia", Font.BOLD, 16));
            lbl.setForeground(UIUtils.textPrimary());
            lbl.setAlignmentX(Component.CENTER_ALIGNMENT);
            JLabel hint = new JLabel("No system alerts or updates have arrived yet.");
            hint.setFont(UIUtils.FONT_SMALL);
            hint.setForeground(UIUtils.textSecondary());
            hint.setAlignmentX(Component.CENTER_ALIGNMENT);
            stack.add(lbl);
            stack.add(Box.createVerticalStrut(4));
            stack.add(hint);
            emptyCard.add(stack);
            bodyWrap.add(emptyCard, BorderLayout.CENTER);
        } else {
            ScrollableCardList listPanel = new ScrollableCardList();
            this.cardList = listPanel;
            for (int i = 0; i < list.size(); i++) {
                listPanel.add(createNotificationCard(list.get(i)));
                if (i < list.size() - 1) {
                    listPanel.add(Box.createVerticalStrut(10));
                }
            }
            JScrollPane sp = AppWidgets.styleScrollPane(new JScrollPane(listPanel), false);
            sp.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
            sp.setVerticalScrollBarPolicy(ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED);
            AppWidgets.refreshScrollPaneTheme(sp, UIUtils.bgCanvas());
            bodyWrap.add(sp, BorderLayout.CENTER);
        }
        add(bodyWrap, BorderLayout.CENTER);

        // Footer
        JButton markReadBtn = AppWidgets.createActionButton("Mark All as Read", ButtonVariant.SECONDARY, UIUtils::renderCheckCircleIcon);
        markReadBtn.addActionListener(e -> {
            catalogRepo.markNotificationsAsRead(u.getId());
            if (onDismiss != null) onDismiss.run();
            dispose();
        });

        JButton closeBtn = AppWidgets.createActionButton("Close", ButtonVariant.PRIMARY, null);
        closeBtn.addActionListener(e -> {
            catalogRepo.markNotificationsAsRead(u.getId());
            if (onDismiss != null) onDismiss.run();
            dispose();
        });

        add(AppWidgets.createDialogFooter(markReadBtn, closeBtn), BorderLayout.SOUTH);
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
                Color bg = m.isPressed() ? new Color(0x1E, 0x45, 0x76)
                        : m.isRollover() ? new Color(0x1A, 0x3D, 0x6A)
                        : new Color(0x11, 0x2B, 0x4E);
                g2.setColor(bg);
                g2.fill(new RoundRectangle2D.Double(0.5, 0.5, w - 1.0, h - 1.0, 8, 8));
                g2.setStroke(new BasicStroke(1.0f));
                g2.setColor(m.isRollover() ? UIUtils.CHAMPAGNE_GOLD : new Color(0x3B, 0x59, 0x82));
                g2.draw(new RoundRectangle2D.Double(0.5, 0.5, w - 1.0, h - 1.0, 8, 8));

                Color ic = m.isRollover() ? UIUtils.CHAMPAGNE_GOLD : Color.WHITE;
                g2.setColor(ic);
                g2.setStroke(new BasicStroke(1.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                int cx = w / 2, cy = h / 2;
                if (!expanded) {
                    // Four outward expand corners
                    g2.drawRect(cx - 5, cy - 5, 10, 10);
                    g2.drawLine(cx - 2, cy + 2, cx - 5, cy + 5);
                    g2.drawLine(cx + 2, cy - 2, cx + 5, cy - 5);
                } else {
                    // Overlapping restore squares
                    g2.drawRect(cx - 5, cy - 3, 7, 7);
                    g2.drawLine(cx - 2, cy - 5, cx + 5, cy - 5);
                    g2.drawLine(cx + 5, cy - 5, cx + 5, cy + 2);
                }
                g2.dispose();
            }

            @Override public Dimension getPreferredSize() { return new Dimension(30, 28); }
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
            Rectangle maxBounds = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
            int ew = Math.min(1180, (int) Math.round(maxBounds.width * 0.88));
            int eh = Math.min(860, (int) Math.round(maxBounds.height * 0.88));
            ew = Math.max(ew, 760);
            eh = Math.max(eh, 640);
            int ex = maxBounds.x + (maxBounds.width - ew) / 2;
            int ey = maxBounds.y + (maxBounds.height - eh) / 2;
            expanded = true;
            setBounds(ex, ey, ew, eh);
            expandBtn.setToolTipText("Restore Window Size");
        } else {
            expanded = false;
            if (normalBounds != null) {
                setBounds(normalBounds);
            } else {
                setSize(760, 640);
                setLocationRelativeTo(getOwner());
            }
            expandBtn.setToolTipText("Expand Window");
        }
        expandBtn.repaint();
        if (cardList != null) {
            cardList.revalidate();
            cardList.repaint();
        }
    }

    private JPanel createNotificationCard(Notification n) {
        boolean unread = !n.isRead();

        Font msgFont = unread ? UIUtils.FONT_BOLD : UIUtils.FONT_REGULAR;
        WrappingMessageView msgView = new WrappingMessageView(n.getMessage(), msgFont, UIUtils.textPrimary());

        String dateStr = n.getCreatedAt() != null
                ? n.getCreatedAt().toLocalDate().toString() + " " + n.getCreatedAt().toLocalTime().withNano(0).toString()
                : "";
        JPanel metaRow = new JPanel(new BorderLayout(8, 0));
        metaRow.setOpaque(false);
        JLabel dateLbl = new JLabel(dateStr);
        dateLbl.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        dateLbl.setForeground(UIUtils.textSecondary());
        metaRow.add(dateLbl, BorderLayout.WEST);
        if (unread) {
            metaRow.add(UIUtils.createBadge("NEW", UIUtils.CHAMPAGNE_GOLD, UIUtils.DEEP_NAVY), BorderLayout.EAST);
        }

        JPanel card = new JPanel(new BorderLayout(12, 6)) {
            private Dimension computeWrappedSize() {
                Container p = getParent();
                int availW = 680;
                if (p != null && p.getWidth() > 0) {
                    Insets pi = p.getInsets();
                    availW = p.getWidth() - (pi != null ? pi.left + pi.right : 0);
                } else if (getWidth() > 0) {
                    availW = getWidth();
                }
                Insets ci = getInsets();
                int padH = (ci != null ? ci.left + ci.right : 30);
                int padV = (ci != null ? ci.top + ci.bottom : 26);
                int textW = Math.max(200, availW - padH - 20 - 12 - 4);
                int msgH = msgView.computeHeightForWidth(textW);
                int metaH = metaRow.getPreferredSize().height;
                int totalH = Math.max(58, padV + msgH + 6 + metaH);
                return new Dimension(Math.max(200, availW), totalH);
            }

            @Override
            public Dimension getPreferredSize() {
                return computeWrappedSize();
            }

            @Override
            public Dimension getMinimumSize() {
                Dimension d = computeWrappedSize();
                return new Dimension(200, d.height);
            }

            @Override
            public Dimension getMaximumSize() {
                Dimension d = computeWrappedSize();
                return new Dimension(Integer.MAX_VALUE, d.height);
            }
        };
        card.setOpaque(true);
        card.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.setBackground(unread ? UIUtils.bgUnreadCard() : UIUtils.bgSurface());
        card.setBorder(new CompoundBorder(
                new LineBorder(unread ? UIUtils.CHAMPAGNE_GOLD : UIUtils.borderDivider(), 1, true),
                new EmptyBorder(12, 14, 12, 14)
        ));

        JComponent indicator = new JComponent() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                if (unread) {
                    g2.setColor(UIUtils.CHAMPAGNE_GOLD);
                    g2.fillOval(4, 4, 10, 10);
                } else {
                    UIUtils.renderCheckCircleIcon(g2, 1, 1, 16, UIUtils.badgeGreenText());
                }
                g2.dispose();
            }
        };
        indicator.setPreferredSize(new Dimension(20, 20));
        JPanel leftWrap = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 2));
        leftWrap.setOpaque(false);
        leftWrap.add(indicator);
        card.add(leftWrap, BorderLayout.WEST);

        JPanel textCol = new JPanel(new BorderLayout(0, 6));
        textCol.setOpaque(false);
        textCol.add(msgView, BorderLayout.CENTER);
        textCol.add(metaRow, BorderLayout.SOUTH);
        card.add(textCol, BorderLayout.CENTER);
        return card;
    }

    private static final class WrappingMessageView extends JComponent {
        private final String text;
        private final Font font;
        private final Color fg;

        WrappingMessageView(String text, Font font, Color fg) {
            this.text = text != null ? text : "";
            this.font = font;
            this.fg = fg;
            setOpaque(false);
        }

        private FontMetrics resolveFontMetrics(Graphics2D g2) {
            if (g2 != null) {
                return g2.getFontMetrics(font);
            }
            FontMetrics fm = getFontMetrics(font);
            if (fm != null) return fm;
            java.awt.image.BufferedImage bi = new java.awt.image.BufferedImage(
                    1, 1, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D tmp = bi.createGraphics();
            tmp.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            FontMetrics fallback = tmp.getFontMetrics(font);
            tmp.dispose();
            return fallback;
        }

        private static List<String> wrapWords(String rawText, FontMetrics fm, int maxWidth) {
            List<String> lines = new java.util.ArrayList<>();
            if (rawText == null || rawText.isEmpty()) {
                lines.add("");
                return lines;
            }
            String[] words = rawText.trim().split("\\s+");
            StringBuilder current = new StringBuilder();
            for (String word : words) {
                if (word.isEmpty()) continue;
                String candidate = current.length() == 0 ? word : current + " " + word;
                if (fm.stringWidth(candidate) <= maxWidth) {
                    current.setLength(0);
                    current.append(candidate);
                } else {
                    if (current.length() > 0) {
                        lines.add(current.toString());
                        current.setLength(0);
                    }
                    if (fm.stringWidth(word) <= maxWidth) {
                        current.append(word);
                    } else {
                        StringBuilder chunk = new StringBuilder();
                        for (int i = 0; i < word.length(); i++) {
                            char c = word.charAt(i);
                            if (chunk.length() > 0 && fm.stringWidth(chunk.toString() + c) > maxWidth) {
                                lines.add(chunk.toString());
                                chunk.setLength(0);
                            }
                            chunk.append(c);
                        }
                        if (chunk.length() > 0) {
                            current.append(chunk);
                        }
                    }
                }
            }
            if (current.length() > 0) {
                lines.add(current.toString());
            }
            if (lines.isEmpty()) {
                lines.add("");
            }
            return lines;
        }

        int computeHeightForWidth(int width) {
            FontMetrics fm = resolveFontMetrics(null);
            int maxW = Math.max(120, width - 24);
            List<String> lines = wrapWords(text, fm, maxW);
            return Math.max(1, lines.size()) * (fm.getHeight() + 2) + 2;
        }

        @Override
        public Dimension getPreferredSize() {
            int w = getWidth() > 0 ? getWidth() : 580;
            return new Dimension(w, computeHeightForWidth(w));
        }

        @Override
        public Dimension getMinimumSize() {
            return new Dimension(100, 18);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g2.setFont(font);
            g2.setColor(fg);
            FontMetrics fm = g2.getFontMetrics();
            int maxW = Math.max(120, getWidth() - 6);
            List<String> lines = wrapWords(text, fm, maxW);
            int lineH = fm.getHeight() + 2;
            int y = fm.getAscent();
            for (String line : lines) {
                g2.drawString(line, 0, y);
                y += lineH;
            }
            g2.dispose();
        }
    }

    private static final class ScrollableCardList extends JPanel implements Scrollable {
        ScrollableCardList() {
            setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
            setOpaque(true);
            setBorder(new EmptyBorder(2, 2, 4, 8));
        }

        @Override public Color getBackground() { return UIUtils.bgCanvas(); }
        @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        @Override public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return 18; }
        @Override public int getScrollableBlockIncrement(Rectangle r, int o, int d) { return 90; }
        @Override public boolean getScrollableTracksViewportWidth() { return true; }
        @Override public boolean getScrollableTracksViewportHeight() { return false; }
    }
}
