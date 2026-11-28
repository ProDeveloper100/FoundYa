package foundya.controller;

import foundya.model.*;
import foundya.repository.InvestigationRepository;
import foundya.repository.LostItemRepository;
import foundya.service.AuditLogger;
import foundya.service.FileStorage;
import foundya.service.Notifier;
import foundya.service.SessionContext;

import java.io.File;
import java.time.LocalDateTime;
import java.util.*;

public class LostItemController {
    private final LostItemRepository itemRepo;
    private final InvestigationRepository investigationRepo;
    private final FileStorage fileStorage;
    private final Notifier notifier;

    public LostItemController(LostItemRepository itemRepo, InvestigationRepository investigationRepo,
                              FileStorage fileStorage, Notifier notifier) {
        this.itemRepo = itemRepo;
        this.investigationRepo = investigationRepo;
        this.fileStorage = fileStorage;
        this.notifier = notifier;
    }

    // UC2: Submit Lost Item Report
    public Map<String, Object> submitLostItemReport(String title, int categoryId, String categoryName,
                                                    String description, String distinguishingMarks,
                                                    LocalDateTime dateLost, String location,
                                                    List<File> photos, List<String> customQuestions) {
        User owner = SessionContext.getCurrentUser();
        if (owner == null) {
            throw new IllegalStateException("Authentication required to submit lost item report.");
        }
        if (title == null || title.trim().isEmpty()) {
            throw new IllegalArgumentException("Item title is required.");
        }
        if (description == null || description.trim().isEmpty()) {
            throw new IllegalArgumentException("Description is required.");
        }

        // Generate reference ID: LIYEAR_RANDOM
        String ref = "LI" + LocalDateTime.now().getYear() + String.format("%04d", new Random().nextInt(10000));

        LostItem item = new LostItem(ref, title.trim(), categoryId, categoryName, description.trim(),
                distinguishingMarks, dateLost != null ? dateLost : LocalDateTime.now(),
                location != null ? location.trim() : "Unknown",
                ListingStatus.PENDING_REVIEW, owner.getId(), owner.getName(), owner.getPhone(),
                null, LocalDateTime.now());

        itemRepo.save(item);

        // Upload photos in loop [1..5]
        if (photos != null) {
            int count = 0;
            for (File p : photos) {
                if (count++ >= 5) break;
                String path = fileStorage.save(p);
                if (!path.isEmpty()) {
                    itemRepo.addImage(ref, path);
                }
            }
        }

        // Save custom verification questions
        if (customQuestions != null) {
            for (String q : customQuestions) {
                if (q != null && !q.trim().isEmpty()) {
                    itemRepo.addVerificationQuestion(ref, q.trim());
                }
            }
        }

        AuditLogger.log(owner, "SUBMIT_LOST_ITEM", "LostItem", ref, "Lost item submitted for review.");

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("referenceId", ref);
        res.put("status", ListingStatus.PENDING_REVIEW);
        res.put("message", "Your lost item report (" + ref + ") has been submitted and is pending administrative review.");
        return res;
    }

    // UC3: Review and Verify Lost Item Submission (Admin only)
    public List<LostItem> getPendingSubmissions() {
        SessionContext.requireAdmin();
        return itemRepo.findPending();
    }

    public LostItem selectSubmission(String ref) {
        return itemRepo.findByReference(ref);
    }

    public Map<String, Object> approveSubmission(String ref) {
        Admin admin = SessionContext.requireAdmin();
        LostItem item = itemRepo.findByReference(ref);
        if (item == null) throw new IllegalArgumentException("Item not found: " + ref);

        item.approve(admin);
        itemRepo.updateStatus(ref, ListingStatus.ACTIVE_LISTING);

        investigationRepo.recordDecision(admin.getId(), admin.getName(), "LOST_ITEM", ref, DecisionType.APPROVED, "Legal and content review passed.");
        AuditLogger.log(admin, "APPROVE_LOST_ITEM", "LostItem", ref, "Report approved and published.");
        notifier.notify(item.getOwnerId(), "Your lost item listing '" + item.getTitle() + "' (" + ref + ") has been verified and published!");

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("referenceId", ref);
        res.put("status", ListingStatus.ACTIVE_LISTING);
        res.put("message", "Item " + ref + " approved and published.");
        return res;
    }

    public Map<String, Object> rejectSubmission(String ref, String reason) {
        Admin admin = SessionContext.requireAdmin();
        LostItem item = itemRepo.findByReference(ref);
        if (item == null) throw new IllegalArgumentException("Item not found: " + ref);

        item.reject(admin, reason);
        itemRepo.updateStatus(ref, ListingStatus.REJECTED);

        investigationRepo.recordDecision(admin.getId(), admin.getName(), "LOST_ITEM", ref, DecisionType.REJECTED, reason);
        AuditLogger.log(admin, "REJECT_LOST_ITEM", "LostItem", ref, "Rejected. Reason: " + reason);
        notifier.notify(item.getOwnerId(), "Your lost item submission '" + item.getTitle() + "' was not approved. Reason: " + reason);

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("referenceId", ref);
        res.put("status", ListingStatus.REJECTED);
        res.put("message", "Item " + ref + " rejected.");
        return res;
    }

    // UC6: Confirm Item Return
    public List<LostItem> getMyListings() {
        User owner = SessionContext.getCurrentUser();
        if (owner == null) return Collections.emptyList();
        return itemRepo.findByOwner(owner.getId());
    }

    public Map<String, Object> confirmReturn(String ref, int finderRating, int finderId) {
        User owner = SessionContext.getCurrentUser();
        if (owner == null) throw new IllegalStateException("Authentication required.");
        LostItem item = itemRepo.findByReference(ref);
        if (item == null) throw new IllegalArgumentException("Item not found: " + ref);
        if (item.getOwnerId() != owner.getId() && !owner.isAdmin()) {
            throw new SecurityException("Only the item owner can confirm its return.");
        }

        item.confirmReturn();
        itemRepo.updateStatus(ref, ListingStatus.RETURNED);

        AuditLogger.log(owner, "CONFIRM_RETURN", "LostItem", ref, "Item handover confirmed. Finder Rating: " + finderRating + "/5");
        if (finderId > 0) {
            notifier.notify(finderId, "The owner has confirmed the return of '" + item.getTitle() + "' and gave you a rating of " + finderRating + "/5 stars! Thank you for being a helpful community member.");
        }

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("referenceId", ref);
        res.put("status", ListingStatus.RETURNED);
        res.put("rating", finderRating);
        res.put("message", "Return confirmed successfully! Listing closed.");
        return res;
    }

    public List<LostItem> searchListings(String keyword, Integer categoryId, String location) {
        return itemRepo.searchOpen(keyword, categoryId, location);
    }
}
