package foundya.model;

import java.time.LocalDateTime;

public class AuditLogEntry {
    private int id;
    private int userId;
    private String userName;
    private String action;
    private String targetType;
    private String targetId;
    private String reason;
    private LocalDateTime timestamp;

    public AuditLogEntry(int id, int userId, String userName, String action, String targetType, String targetId, String reason, LocalDateTime timestamp) {
        this.id = id;
        this.userId = userId;
        this.userName = userName;
        this.action = action;
        this.targetType = targetType;
        this.targetId = targetId;
        this.reason = reason;
        this.timestamp = timestamp != null ? timestamp : LocalDateTime.now();
    }

    public int getId() { return id; }
    public int getUserId() { return userId; }
    public String getUserName() { return userName; }
    public String getAction() { return action; }
    public String getTargetType() { return targetType; }
    public String getTargetId() { return targetId; }
    public String getReason() { return reason; }
    public LocalDateTime getTimestamp() { return timestamp; }
}
