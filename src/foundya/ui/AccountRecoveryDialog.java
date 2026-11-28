package foundya.ui;

import foundya.model.AccountStatus;
import foundya.model.User;
import foundya.repository.UserRepository;
import foundya.service.AuditLogger;
import foundya.service.SimplePasswordHasher;
import foundya.service.SystemNotifier;
import foundya.ui.AppWidgets.ButtonVariant;
import foundya.ui.AppWidgets.ModernTextField;

import javax.swing.*;
import javax.swing.border.CompoundBorder;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.RoundRectangle2D;
import java.util.List;
import java.util.function.Consumer;

/**
 * Dual-mode Account Recovery dialog supporting:
 * 1) Option A: Self-Service Identity Verification Reset (Email + Account Code + Phone)
 * 2) Option B: Admin Clearance Request (logged to audit_logs & sent to Administrators)
 * Uses existing repositories and services cleanly without any base-code or schema changes.
 */
@SuppressWarnings("serial")
public class AccountRecoveryDialog extends JDialog {
    public static final class RecoveryResult {
        public final boolean success;
        public final String message;

        public RecoveryResult(boolean success, String message) {
            this.success = success;
            this.message = message;
        }
    }

    private static final String CARD_INSTANT = "INSTANT";
    private static final String CARD_ADMIN = "ADMIN";

    private final Consumer<String> onRecoveredEmail;
    private boolean adminTabActive = false;

    private JButton tabInstantBtn;
    private JButton tabAdminBtn;
    private CardLayout formCards;
    private JPanel formDeck;

    // Tab 1: Instant Reset
    private ModernTextField instEmailField;
    private ModernTextField instCodeField;
    private ModernTextField instPhoneField;
    private RoundedPassField instNewPassField;
    private RoundedPassField instConfPassField;
    private JLabel instFeedbackLabel;

    // Tab 2: Admin Clearance
    private ModernTextField admEmailField;
    private JTextArea admNoteArea;
    private JLabel admFeedbackLabel;

    public AccountRecoveryDialog(Window owner, String prefillEmail, Consumer<String> onRecoveredEmail) {
        super(owner, "FoundYa — Account Recovery", ModalityType.APPLICATION_MODAL);
        this.onRecoveredEmail = onRecoveredEmail;

        setSize(620, 650);
        setMinimumSize(new Dimension(540, 560));
        setResizable(true);
        setLocationRelativeTo(owner);
        setLayout(new BorderLayout());
        getContentPane().setBackground(UIUtils.bgCanvas());

        Image appIcon = UIUtils.loadImage("resources/FoundYa_Design_Assets/FoundYa_App_Icon_512.png");
        if (appIcon != null) setIconImage(appIcon);

        initUI(prefillEmail != null ? prefillEmail.trim() : "");
    }

    private void initUI(String prefillEmail) {
        // Deep Navy Header with Gold Divider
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
        JLabel iconLbl = new JLabel(UIUtils.createVectorIcon(20, UIUtils.CHAMPAGNE_GOLD, UIUtils::renderShieldIcon));
        iconLbl.setVerticalAlignment(SwingConstants.CENTER);
        titleLeft.add(iconLbl, BorderLayout.WEST);

        JPanel titleText = new JPanel(new GridLayout(2, 1, 0, 2));
        titleText.setOpaque(false);
        JLabel title = new JLabel("Account Recovery");
        title.setFont(new Font("Georgia", Font.BOLD, 18));
        title.setForeground(Color.WHITE);
        JLabel sub = new JLabel("Reset your password via identity verification or request administrative clearance");
        sub.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        sub.setForeground(new Color(0xC2, 0xD3, 0xE8));
        titleText.add(title);
        titleText.add(sub);
        titleLeft.add(titleText, BorderLayout.CENTER);
        header.add(titleLeft, BorderLayout.CENTER);
        add(header, BorderLayout.NORTH);

        // Body
        JPanel bodyWrap = new JPanel(new BorderLayout(0, 14));
        bodyWrap.setBackground(UIUtils.bgCanvas());
        bodyWrap.setBorder(new EmptyBorder(16, 22, 10, 22));

        // Top Capsule Tab Switcher
        JPanel switcherRow = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 0));
        switcherRow.setOpaque(false);

        JPanel pillTrack = new JPanel(new GridLayout(1, 2, 4, 0)) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int w = getWidth(), h = getHeight();
                g2.setColor(UIUtils.bgPillTrack());
                g2.fill(new RoundRectangle2D.Double(0.5, 0.5, w - 1.0, h - 1.0, h, h));
                g2.setColor(UIUtils.borderCard());
                g2.setStroke(new BasicStroke(1.0f));
                g2.draw(new RoundRectangle2D.Double(0.5, 0.5, w - 1.0, h - 1.0, h, h));
                g2.dispose();
            }
        };
        pillTrack.setOpaque(false);
        pillTrack.setBorder(new EmptyBorder(4, 4, 4, 4));
        pillTrack.setPreferredSize(new Dimension(380, 42));

        tabInstantBtn = createCapsuleTabButton("Instant Reset", UIUtils::renderLockIcon, true);
        tabInstantBtn.addActionListener(e -> switchMode(false));

        tabAdminBtn = createCapsuleTabButton("Admin Clearance", UIUtils::renderShieldIcon, false);
        tabAdminBtn.addActionListener(e -> switchMode(true));

        pillTrack.add(tabInstantBtn);
        pillTrack.add(tabAdminBtn);
        switcherRow.add(pillTrack);
        bodyWrap.add(switcherRow, BorderLayout.NORTH);

        // Card Deck
        formCards = new CardLayout();
        formDeck = new JPanel(formCards);
        formDeck.setOpaque(false);
        formDeck.add(buildInstantResetCard(prefillEmail), CARD_INSTANT);
        formDeck.add(buildAdminClearanceCard(prefillEmail), CARD_ADMIN);
        bodyWrap.add(formDeck, BorderLayout.CENTER);

        add(bodyWrap, BorderLayout.CENTER);
        switchMode(false);
    }

    public void switchMode(boolean adminClearance) {
        this.adminTabActive = adminClearance;
        tabInstantBtn.repaint();
        tabAdminBtn.repaint();
        formCards.show(formDeck, adminClearance ? CARD_ADMIN : CARD_INSTANT);
    }

    private JButton createCapsuleTabButton(String text, UIUtils.IconPainter iconPainter, boolean isInstantTab) {
        JButton btn = new JButton(text) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                int w = getWidth(), h = getHeight();
                boolean active = isInstantTab ? !adminTabActive : adminTabActive;
                if (active) {
                    g2.setPaint(new GradientPaint(0, 0, UIUtils.SECONDARY_NAVY, 0, h, UIUtils.DEEP_NAVY));
                    g2.fill(new RoundRectangle2D.Double(0.5, 0.5, w - 1.0, h - 1.0, h, h));
                    g2.setColor(UIUtils.CHAMPAGNE_GOLD);
                    g2.setStroke(new BasicStroke(1.1f));
                    g2.draw(new RoundRectangle2D.Double(0.75, 0.75, w - 1.5, h - 1.5, h, h));
                } else if (getModel().isRollover()) {
                    g2.setColor(UIUtils.bgPillHover());
                    g2.fill(new RoundRectangle2D.Double(0.5, 0.5, w - 1.0, h - 1.0, h, h));
                }
                Color fg = active ? Color.WHITE : UIUtils.textPrimary();
                Color ic = active ? UIUtils.CHAMPAGNE_GOLD : UIUtils.textAccent();
                g2.setFont(getFont());
                FontMetrics fm = g2.getFontMetrics();
                int iconSize = 14, gap = 7;
                int totalW = iconSize + gap + fm.stringWidth(getText());
                int sx = (w - totalW) / 2;
                iconPainter.paint(g2, sx, (h - iconSize) / 2, iconSize, ic);
                g2.setColor(fg);
                g2.drawString(getText(), sx + iconSize + gap, (h - fm.getHeight()) / 2 + fm.getAscent());
                g2.dispose();
            }
        };
        btn.setFont(new Font("Segoe UI", Font.BOLD, 12));
        btn.setContentAreaFilled(false);
        btn.setBorderPainted(false);
        btn.setFocusPainted(false);
        btn.setOpaque(false);
        btn.setCursor(new Cursor(Cursor.HAND_CURSOR));
        return btn;
    }

    private JPanel buildInstantResetCard(String prefillEmail) {
        JPanel wrap = new JPanel(new BorderLayout(0, 10));
        wrap.setOpaque(false);

        JPanel form = new JPanel(new GridBagLayout());
        form.setBackground(UIUtils.bgCanvas());
        form.setBorder(new EmptyBorder(4, 2, 8, 8));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        gbc.insets = new Insets(3, 0, 3, 0);

        JPanel infoBanner = AppWidgets.createSurfaceCard();
        infoBanner.setLayout(new BorderLayout());
        infoBanner.setBorder(new EmptyBorder(10, 12, 10, 12));
        JTextArea bannerTxt = new JTextArea(
                "Verify your Registered Email, Account Code (e.g., FY-26-00003), and Registered Phone Number to reset your password immediately.");
        bannerTxt.setEditable(false);
        bannerTxt.setOpaque(false);
        bannerTxt.setFocusable(false);
        bannerTxt.setLineWrap(true);
        bannerTxt.setWrapStyleWord(true);
        bannerTxt.setFont(UIUtils.FONT_SMALL);
        bannerTxt.setForeground(UIUtils.textSecondary());
        bannerTxt.setBorder(null);
        infoBanner.add(bannerTxt, BorderLayout.CENTER);

        instEmailField = new ModernTextField("Enter your registered email address", UIUtils::renderEmailIcon);
        if (!prefillEmail.isEmpty()) instEmailField.setText(prefillEmail);
        instCodeField = new ModernTextField("e.g., FY-26-00003", UIUtils::renderShieldIcon);
        instPhoneField = new ModernTextField("e.g., +92-302-3334455 or 03023334455", UIUtils::renderPhoneIcon);
        instNewPassField = new RoundedPassField("Enter new password (min 6 characters)");
        instConfPassField = new RoundedPassField("Re-enter new password to confirm");

        instFeedbackLabel = new JLabel(" ");
        instFeedbackLabel.setFont(UIUtils.FONT_SMALL);

        int r = 0;
        gbc.gridy = r++; gbc.insets = new Insets(0, 0, 8, 0); form.add(infoBanner, gbc);
        gbc.insets = new Insets(3, 0, 2, 0);
        gbc.gridy = r++; form.add(AppWidgets.createFormLabel("Registered Email Address *"), gbc);
        gbc.gridy = r++; form.add(instEmailField, gbc);
        gbc.gridy = r++; form.add(AppWidgets.createFormLabel("FoundYa Account Code *"), gbc);
        gbc.gridy = r++; form.add(instCodeField, gbc);
        gbc.gridy = r++; form.add(AppWidgets.createFormLabel("Registered Phone Number *"), gbc);
        gbc.gridy = r++; form.add(instPhoneField, gbc);
        gbc.gridy = r++; form.add(AppWidgets.createFormLabel("New Password *"), gbc);
        gbc.gridy = r++; form.add(instNewPassField, gbc);
        gbc.gridy = r++; form.add(AppWidgets.createFormLabel("Confirm New Password *"), gbc);
        gbc.gridy = r++; form.add(instConfPassField, gbc);
        gbc.gridy = r++; gbc.insets = new Insets(6, 0, 0, 0); form.add(instFeedbackLabel, gbc);

        JScrollPane sp = AppWidgets.styleScrollPane(new JScrollPane(form), false);
        sp.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        AppWidgets.refreshScrollPaneTheme(sp, UIUtils.bgCanvas());
        wrap.add(sp, BorderLayout.CENTER);

        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 6));
        footer.setOpaque(false);
        JButton cancelBtn = AppWidgets.createActionButton("Cancel", ButtonVariant.SECONDARY, null);
        cancelBtn.addActionListener(e -> dispose());
        JButton resetBtn = AppWidgets.createActionButton("Verify & Reset Password", ButtonVariant.PRIMARY, UIUtils::renderCheckCircleIcon);
        resetBtn.addActionListener(e -> handleSelfServiceSubmit());
        footer.add(cancelBtn);
        footer.add(resetBtn);
        wrap.add(footer, BorderLayout.SOUTH);

        return wrap;
    }

    private JPanel buildAdminClearanceCard(String prefillEmail) {
        JPanel wrap = new JPanel(new BorderLayout(0, 10));
        wrap.setOpaque(false);

        JPanel form = new JPanel(new GridBagLayout());
        form.setBackground(UIUtils.bgCanvas());
        form.setBorder(new EmptyBorder(4, 2, 8, 8));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        gbc.insets = new Insets(3, 0, 3, 0);

        JPanel infoBanner = AppWidgets.createSurfaceCard();
        infoBanner.setLayout(new BorderLayout());
        infoBanner.setBorder(new EmptyBorder(12, 14, 12, 14));
        JTextArea bannerTxt = new JTextArea(
                "Forgot your Account Code or no longer have access to your registered phone? Submit an administrative clearance request — system administrators will be alerted immediately and can issue a temporary password.");
        bannerTxt.setEditable(false);
        bannerTxt.setOpaque(false);
        bannerTxt.setFocusable(false);
        bannerTxt.setLineWrap(true);
        bannerTxt.setWrapStyleWord(true);
        bannerTxt.setFont(UIUtils.FONT_SMALL);
        bannerTxt.setForeground(UIUtils.textSecondary());
        bannerTxt.setBorder(null);
        infoBanner.add(bannerTxt, BorderLayout.CENTER);

        admEmailField = new ModernTextField("Enter your registered email address", UIUtils::renderEmailIcon);
        if (!prefillEmail.isEmpty()) admEmailField.setText(prefillEmail);

        admNoteArea = new JTextArea(4, 24);
        AppWidgets.styleTextArea(admNoteArea);
        JScrollPane noteScroll = AppWidgets.styleScrollPane(new JScrollPane(admNoteArea), true);
        AppWidgets.refreshScrollPaneTheme(noteScroll, UIUtils.bgInput());
        noteScroll.setPreferredSize(new Dimension(240, 110));

        admFeedbackLabel = new JLabel(" ");
        admFeedbackLabel.setFont(UIUtils.FONT_SMALL);

        int r = 0;
        gbc.gridy = r++; gbc.insets = new Insets(0, 0, 10, 0); form.add(infoBanner, gbc);
        gbc.insets = new Insets(4, 0, 3, 0);
        gbc.gridy = r++; form.add(AppWidgets.createFormLabel("Registered Email Address *"), gbc);
        gbc.gridy = r++; form.add(admEmailField, gbc);
        gbc.gridy = r++; gbc.insets = new Insets(10, 0, 3, 0);
        form.add(AppWidgets.createFormLabel("Verification Note / Alternate Contact (Optional)"), gbc);
        gbc.gridy = r++; gbc.insets = new Insets(2, 0, 4, 0); form.add(noteScroll, gbc);
        gbc.gridy = r++; gbc.insets = new Insets(6, 0, 0, 0); form.add(admFeedbackLabel, gbc);

        JScrollPane sp = AppWidgets.styleScrollPane(new JScrollPane(form), false);
        sp.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        AppWidgets.refreshScrollPaneTheme(sp, UIUtils.bgCanvas());
        wrap.add(sp, BorderLayout.CENTER);

        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 6));
        footer.setOpaque(false);
        JButton cancelBtn = AppWidgets.createActionButton("Cancel", ButtonVariant.SECONDARY, null);
        cancelBtn.addActionListener(e -> dispose());
        JButton submitBtn = AppWidgets.createActionButton("Submit Clearance Request", ButtonVariant.PRIMARY, UIUtils::renderShieldIcon);
        submitBtn.addActionListener(e -> handleAdminClearanceSubmit());
        footer.add(cancelBtn);
        footer.add(submitBtn);
        wrap.add(footer, BorderLayout.SOUTH);

        return wrap;
    }

    private void handleSelfServiceSubmit() {
        RecoveryResult res = performSelfServiceReset(
                instEmailField.getText(),
                instCodeField.getText(),
                instPhoneField.getText(),
                new String(instNewPassField.getPassword()),
                new String(instConfPassField.getPassword())
        );
        if (!res.success) {
            instFeedbackLabel.setForeground(UIUtils.badgeRedText());
            instFeedbackLabel.setText(res.message);
            return;
        }
        instFeedbackLabel.setForeground(UIUtils.badgeGreenText());
        instFeedbackLabel.setText(res.message);
        JOptionPane.showMessageDialog(
                this,
                res.message + "\nYou can now sign in with your new password.",
                "Password Reset Successful",
                JOptionPane.INFORMATION_MESSAGE
        );
        if (onRecoveredEmail != null) {
            onRecoveredEmail.accept(instEmailField.getText().trim().toLowerCase());
        }
        dispose();
    }

    private void handleAdminClearanceSubmit() {
        RecoveryResult res = submitAdminClearanceRequest(admEmailField.getText(), admNoteArea.getText());
        if (!res.success) {
            admFeedbackLabel.setForeground(UIUtils.badgeRedText());
            admFeedbackLabel.setText(res.message);
            return;
        }
        admFeedbackLabel.setForeground(UIUtils.badgeGreenText());
        admFeedbackLabel.setText("Clearance request submitted.");
        JOptionPane.showMessageDialog(
                this,
                res.message,
                "Password Recovery Request Sent",
                JOptionPane.INFORMATION_MESSAGE
        );
        if (onRecoveredEmail != null) {
            onRecoveredEmail.accept(admEmailField.getText().trim().toLowerCase());
        }
        dispose();
    }

    /**
     * Option A: Verifies Email + Account Code + Normalized Phone directly against existing UserRepository
     * and resets the password cleanly without modifying any base code or DB schema.
     */
    public static RecoveryResult performSelfServiceReset(String email, String accountCode, String phone,
                                                         String newPass, String confirmPass) {
        String em = email != null ? email.trim().toLowerCase() : "";
        String code = accountCode != null ? accountCode.trim() : "";
        String ph = phone != null ? phone.trim() : "";
        String np = newPass != null ? newPass : "";
        String cp = confirmPass != null ? confirmPass : "";

        if (em.isEmpty() || !em.contains("@")) {
            return new RecoveryResult(false, "Please enter a valid registered email address.");
        }
        if (code.isEmpty()) {
            return new RecoveryResult(false, "Please enter your FoundYa Account Code (e.g., FY-26-00003).");
        }
        if (ph.isEmpty()) {
            return new RecoveryResult(false, "Please enter your registered phone number.");
        }
        if (np.length() < 6) {
            return new RecoveryResult(false, "New password must be at least 6 characters.");
        }
        if (!np.equals(cp)) {
            return new RecoveryResult(false, "New passwords do not match. Please verify.");
        }

        UserRepository repo = new UserRepository();
        User user = repo.findByEmail(em);
        if (user == null) {
            return new RecoveryResult(false, "No account matched the provided verification details.");
        }
        if (user.getStatus() == AccountStatus.SUSPENDED) {
            return new RecoveryResult(false, "This account is suspended. Please contact an administrator.");
        }

        boolean codeMatch = user.getAccountCode() != null && user.getAccountCode().equalsIgnoreCase(code);
        String formattedInput = User.formatPhoneNumber(ph);
        String formattedStored = User.formatPhoneNumber(user.getPhone());
        boolean phoneMatch = !formattedInput.isEmpty() && formattedInput.equals(formattedStored);

        if (!codeMatch || !phoneMatch) {
            return new RecoveryResult(false, "Identity verification failed. Check Account Code & phone or use Admin Clearance.");
        }

        user.setPasswordHash(new SimplePasswordHasher().hash(np));
        repo.save(user);

        AuditLogger.log(user, "SELF_PASSWORD_RESET", "User", String.valueOf(user.getId()),
                "User verified email, account code, and phone to reset password.");
        new SystemNotifier().notify(user.getId(),
                "Your FoundYa password was reset via Self-Service Identity Verification. If this was not you, contact an administrator immediately.");

        return new RecoveryResult(true, "Password reset complete for " + user.getEmail() + ".");
    }

    /**
     * Option B: Logs a PASSWORD_RESET_REQUEST audit event and alerts all ADMIN accounts via SystemNotifier.
     */
    public static RecoveryResult submitAdminClearanceRequest(String email, String note) {
        String em = email != null ? email.trim().toLowerCase() : "";
        if (em.isEmpty() || !em.contains("@")) {
            return new RecoveryResult(false, "Please enter a valid registered email address.");
        }
        String cleanNote = (note == null || note.trim().isEmpty())
                ? "No additional note provided."
                : note.trim();

        UserRepository repo = new UserRepository();
        User user = repo.findByEmail(em);
        if (user != null) {
            AuditLogger.log(user, "PASSWORD_RESET_REQUEST", "User", String.valueOf(user.getId()),
                    "Admin password recovery clearance requested. Note: " + cleanNote);
            SystemNotifier notifier = new SystemNotifier();
            List<User> allUsers = repo.findAll();
            for (User candidate : allUsers) {
                if (candidate.isAdmin()) {
                    notifier.notify(candidate.getId(),
                            "Password Recovery Request: " + user.getName() + " (" + user.getAccountCode() + ", "
                                    + user.getEmail() + ") requested an administrative password reset. Note: " + cleanNote);
                }
            }
        }

        return new RecoveryResult(
                true,
                "If an account exists for '" + em + "', a password recovery request\n"
                        + "has been logged in the audit trail and sent to system administrators for clearance."
        );
    }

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
            setPreferredSize(new Dimension(240, 38));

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
}
