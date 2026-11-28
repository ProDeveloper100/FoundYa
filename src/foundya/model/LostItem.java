package foundya.model;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class LostItem {
    private String referenceId;
    private String title;
    private int categoryId;
    private String categoryName;
    private String description;
    private String distinguishingMarks;
    private LocalDateTime dateLost;
    private String location;
    private ListingStatus status;
    private int ownerId;
    private String ownerName;
    private String ownerPhone;
    private LocalDateTime returnDate;
    private LocalDateTime submittedAt;

    private List<ItemImage> images = new ArrayList<>();
    private List<VerificationQuestion> verificationQuestions = new ArrayList<>();
    private List<Claim> claims = new ArrayList<>();

    public LostItem(String referenceId, String title, int categoryId, String categoryName,
                    String description, String distinguishingMarks, LocalDateTime dateLost,
                    String location, ListingStatus status, int ownerId, String ownerName, String ownerPhone,
                    LocalDateTime returnDate, LocalDateTime submittedAt) {
        this.referenceId = referenceId;
        this.title = title;
        this.categoryId = categoryId;
        this.categoryName = categoryName;
        this.description = description;
        this.distinguishingMarks = distinguishingMarks;
        this.dateLost = dateLost;
        this.location = location;
        this.status = status != null ? status : ListingStatus.PENDING_REVIEW;
        this.ownerId = ownerId;
        this.ownerName = ownerName;
        this.ownerPhone = ownerPhone;
        this.returnDate = returnDate;
        this.submittedAt = submittedAt != null ? submittedAt : LocalDateTime.now();
    }

    public String getReferenceId() { return referenceId; }
    public String getTitle() { return title; }
    public int getCategoryId() { return categoryId; }
    public String getCategoryName() { return categoryName; }
    public String getDescription() { return description; }
    public String getDistinguishingMarks() { return distinguishingMarks; }
    public LocalDateTime getDateLost() { return dateLost; }
    public String getLocation() { return location; }
    public ListingStatus getStatus() { return status; }
    public int getOwnerId() { return ownerId; }
    public String getOwnerName() { return ownerName; }
    public String getOwnerPhone() { return ownerPhone; }
    public LocalDateTime getReturnDate() { return returnDate; }
    public LocalDateTime getSubmittedAt() { return submittedAt; }

    public void setStatus(ListingStatus status) { this.status = status; }
    public void setReturnDate(LocalDateTime returnDate) { this.returnDate = returnDate; }

    public List<ItemImage> getImages() { return images; }
    public void addImage(ItemImage img) { images.add(img); }
    public void setImages(List<ItemImage> images) { this.images = images; }

    public List<VerificationQuestion> getVerificationQuestions() { return verificationQuestions; }
    public void addVerificationQuestion(VerificationQuestion q) { verificationQuestions.add(q); }
    public void setVerificationQuestions(List<VerificationQuestion> q) { this.verificationQuestions = q; }

    public List<Claim> getClaims() { return claims; }
    public void addClaim(Claim c) { claims.add(c); }
    public void setClaims(List<Claim> claims) { this.claims = claims; }

    // Larman's Information Expert operations
    public void approve(Admin admin) {
        this.status = ListingStatus.ACTIVE_LISTING;
    }

    public void reject(Admin admin, String reason) {
        this.status = ListingStatus.REJECTED;
    }

    public void markClaimUnderReview() {
        this.status = ListingStatus.CLAIM_UNDER_REVIEW;
    }

    public void markMatched() {
        this.status = ListingStatus.MATCHED;
    }

    public void confirmReturn() {
        this.status = ListingStatus.RETURNED;
        this.returnDate = LocalDateTime.now();
    }
}
