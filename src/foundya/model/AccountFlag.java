package foundya.model;

import java.time.LocalDateTime;

public class AccountFlag {
    private int id;
    private int userId;
    private int adminId;
    private String adminName;
    private String reason;
    private boolean isCleared;
    private LocalDateTime flaggedAt;

    public AccountFlag(int id, int userId, int adminId, String adminName, String reason, boolean isCleared, LocalDateTime flaggedAt) {
        this.id = id;
        this.userId = userId;
        this.adminId = adminId;
        this.adminName = adminName;
        this.reason = reason;
        this.isCleared = isCleared;
        this.flaggedAt = flaggedAt != null ? flaggedAt : LocalDateTime.now();
    }

    public int getId() { return id; }
    public int getUserId() { return userId; }
    public int getAdminId() { return adminId; }
    public String getAdminName() { return adminName; }
    public String getReason() { return reason; }
    public boolean isCleared() { return isCleared; }
    public LocalDateTime getFlaggedAt() { return flaggedAt; }

    public void clear() { this.isCleared = true; }
}
