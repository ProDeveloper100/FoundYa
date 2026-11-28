package foundya.model;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class Claim {
    private int id;
    private String lostItemReference;
    private int finderId;
    private String finderName;
    private String finderPhone;
    private String foundLocation;
    private LocalDateTime foundDate;
    private String itemCondition;
    private ClaimStatus status;
    private Integer finderRating; // 1..5
    private LocalDateTime submittedAt;

    private List<ClaimAnswer> answers = new ArrayList<>();
    private List<ClaimProof> proofs = new ArrayList<>();

    public Claim(int id, String lostItemReference, int finderId, String finderName, String finderPhone,
                 String foundLocation, LocalDateTime foundDate, String itemCondition,
                 ClaimStatus status, Integer finderRating, LocalDateTime submittedAt) {
        this.id = id;
        this.lostItemReference = lostItemReference;
        this.finderId = finderId;
        this.finderName = finderName;
        this.finderPhone = finderPhone;
        this.foundLocation = foundLocation;
        this.foundDate = foundDate;
        this.itemCondition = itemCondition;
        this.status = status != null ? status : ClaimStatus.PENDING_VERIFICATION;
        this.finderRating = finderRating;
        this.submittedAt = submittedAt != null ? submittedAt : LocalDateTime.now();
    }

    public int getId() { return id; }
    public String getLostItemReference() { return lostItemReference; }
    public int getFinderId() { return finderId; }
    public String getFinderName() { return finderName; }
    public String getFinderPhone() { return finderPhone; }
    public String getFoundLocation() { return foundLocation; }
    public LocalDateTime getFoundDate() { return foundDate; }
    public String getItemCondition() { return itemCondition; }
    public ClaimStatus getStatus() { return status; }
    public Integer getFinderRating() { return finderRating; }
    public LocalDateTime getSubmittedAt() { return submittedAt; }

    public void setStatus(ClaimStatus status) { this.status = status; }
    public void setFinderRating(int rating) { this.finderRating = rating; }

    public List<ClaimAnswer> getAnswers() { return answers; }
    public void addAnswer(ClaimAnswer a) { answers.add(a); }
    public void setAnswers(List<ClaimAnswer> answers) { this.answers = answers; }

    public List<ClaimProof> getProofs() { return proofs; }
    public void addProof(ClaimProof p) { proofs.add(p); }
    public void setProofs(List<ClaimProof> proofs) { this.proofs = proofs; }

    public void verify(Admin admin) {
        this.status = ClaimStatus.VERIFIED;
    }

    public void reject(Admin admin, String reason) {
        this.status = ClaimStatus.REJECTED;
    }

    public void close() {
        this.status = ClaimStatus.CLOSED;
    }
}
