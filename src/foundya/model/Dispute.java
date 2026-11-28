package foundya.model;

import java.time.LocalDateTime;

public class Dispute {
    private int id;
    private int claimId;
    private String lostItemReference;
    private int reporterId;
    private String reporterName;
    private String description;
    private DisputeStatus status;
    private LocalDateTime reportedAt;

    public Dispute(int id, int claimId, String lostItemReference, int reporterId, String reporterName,
                   String description, DisputeStatus status, LocalDateTime reportedAt) {
        this.id = id;
        this.claimId = claimId;
        this.lostItemReference = lostItemReference;
        this.reporterId = reporterId;
        this.reporterName = reporterName;
        this.description = description;
        this.status = status != null ? status : DisputeStatus.OPEN;
        this.reportedAt = reportedAt != null ? reportedAt : LocalDateTime.now();
    }

    public int getId() { return id; }
    public int getClaimId() { return claimId; }
    public String getLostItemReference() { return lostItemReference; }
    public int getReporterId() { return reporterId; }
    public String getReporterName() { return reporterName; }
    public String getDescription() { return description; }
    public DisputeStatus getStatus() { return status; }
    public LocalDateTime getReportedAt() { return reportedAt; }

    public void setStatus(DisputeStatus status) { this.status = status; }

    public void resolve(Admin admin, DecisionType decision, String reason) {
        this.status = (decision == DecisionType.DISPUTE_UPHELD) ? DisputeStatus.RESOLVED : DisputeStatus.DISMISSED;
    }
}
