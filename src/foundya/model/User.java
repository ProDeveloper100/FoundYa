package foundya.model;

import java.time.LocalDateTime;

public class User {
    protected int id;
    protected String accountCode;
    protected String name;
    protected String email;
    protected String phone;
    protected String passwordHash;
    protected UserRole role;
    protected AccountStatus status;
    protected LocalDateTime createdAt;

    public static String formatPhoneNumber(String raw) {
        if (raw == null) return "+92-000-0000000";
        String digits = raw.replaceAll("[^0-9]", "");
        if (digits.isEmpty()) return "+92-000-0000000";
        if (digits.startsWith("0092")) {
            digits = digits.substring(4);
        } else if (digits.startsWith("92")) {
            digits = digits.substring(2);
        } else if (digits.startsWith("0")) {
            digits = digits.substring(1);
        }
        if (digits.length() == 10) {
            return "+92-" + digits.substring(0, 3) + "-" + digits.substring(3);
        } else if (digits.length() > 6) {
            return "+92-" + digits.substring(0, 3) + "-" + digits.substring(3);
        }
        return "+92-" + digits;
    }

    public User(int id, String name, String email, String phone, String passwordHash, UserRole role) {
        this.id = id;
        this.name = name;
        this.email = email;
        this.phone = formatPhoneNumber(phone);
        this.passwordHash = passwordHash;
        this.role = role;
        this.status = AccountStatus.ACTIVE;
        this.createdAt = LocalDateTime.now();
        this.accountCode = generateDefaultAccountCode();
    }

    public User(int id, String accountCode, String name, String email, String phone, String passwordHash, UserRole role, AccountStatus status, LocalDateTime createdAt) {
        this.id = id;
        this.name = name;
        this.email = email;
        this.phone = formatPhoneNumber(phone);
        this.passwordHash = passwordHash;
        this.role = role;
        this.status = status;
        this.createdAt = createdAt;
        this.accountCode = (accountCode != null && !accountCode.isEmpty()) ? accountCode : generateDefaultAccountCode();
    }

    public User(int id, String name, String email, String phone, String passwordHash, UserRole role, AccountStatus status, LocalDateTime createdAt) {
        this(id, null, name, email, phone, passwordHash, role, status, createdAt);
    }

    private String generateDefaultAccountCode() {
        if (id <= 0) return "FY-PENDING";
        int yr = (createdAt != null ? createdAt.getYear() : 2026) % 100;
        return String.format("FY-%02d-%05d", yr, id);
    }

    public int getId() { return id; }
    public String getAccountCode() {
        if (accountCode == null || accountCode.isEmpty()) {
            accountCode = generateDefaultAccountCode();
        }
        return accountCode;
    }
    public void setAccountCode(String accountCode) { this.accountCode = accountCode; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = formatPhoneNumber(phone); }
    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
    public UserRole getRole() { return role; }
    public AccountStatus getStatus() { return status; }
    public LocalDateTime getCreatedAt() { return createdAt; }

    public boolean isAdmin() { return role == UserRole.ADMIN; }

    public void suspend(String reason) {
        this.status = AccountStatus.SUSPENDED;
    }

    public void activate() {
        this.status = AccountStatus.ACTIVE;
    }

    public void setRole(UserRole newRole) {
        this.role = newRole;
    }

    @Override
    public String toString() {
        return name + " [" + getAccountCode() + "] (" + email + ")";
    }
}
