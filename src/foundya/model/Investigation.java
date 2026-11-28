package foundya.model;

import java.time.LocalDateTime;

public class Investigation {
    private int id;
    private int adminId;
    private String adminName;
    private String scope;
    private String findings;
    private InvestigationOutcome outcome;
    private LocalDateTime createdAt;

    public Investigation(int id, int adminId, String adminName, String scope, String findings, InvestigationOutcome outcome, LocalDateTime createdAt) {
        this.id = id;
        this.adminId = adminId;
        this.adminName = adminName;
        this.scope = scope;
        this.findings = findings;
        this.outcome = outcome != null ? outcome : InvestigationOutcome.PENDING;
        this.createdAt = createdAt != null ? createdAt : LocalDateTime.now();
    }

    public int getId() { return id; }
    public int getAdminId() { return adminId; }
    public String getAdminName() { return adminName; }
    public String getScope() { return scope; }
    public String getFindings() { return findings; }
    public InvestigationOutcome getOutcome() { return outcome; }
    public LocalDateTime getCreatedAt() { return createdAt; }

    public void setFindings(String findings) { this.findings = findings; }
    public void setOutcome(InvestigationOutcome outcome) { this.outcome = outcome; }
}
