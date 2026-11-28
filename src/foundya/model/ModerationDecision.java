package foundya.model;

import java.time.LocalDateTime;

public class ModerationDecision {
    private int id;
    private int adminId;
    private String adminName;
    private String targetType; // "LOST_ITEM", "CLAIM", "DISPUTE"
    private String targetId;
    private DecisionType decision;
    private String reason;
    private LocalDateTime decidedAt;

    public ModerationDecision(int id, int adminId, String adminName, String targetType, String targetId, DecisionType decision, String reason, LocalDateTime decidedAt) {
        this.id = id;
        this.adminId = adminId;
        this.adminName = adminName;
        this.targetType = targetType;
        this.targetId = targetId;
        this.decision = decision;
        this.reason = reason;
        this.decidedAt = decidedAt != null ? decidedAt : LocalDateTime.now();
    }

    public int getId() { return id; }
    public int getAdminId() { return adminId; }
    public String getAdminName() { return adminName; }
    public String getTargetType() { return targetType; }
    public String getTargetId() { return targetId; }
    public DecisionType getDecision() { return decision; }
    public String getReason() { return reason; }
    public LocalDateTime getDecidedAt() { return decidedAt; }
}
