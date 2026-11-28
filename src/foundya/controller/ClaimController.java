package foundya.controller;

import foundya.model.*;
import foundya.repository.ClaimRepository;
import foundya.repository.InvestigationRepository;
import foundya.repository.LostItemRepository;
import foundya.service.AuditLogger;
import foundya.service.FileStorage;
import foundya.service.Notifier;
import foundya.service.SessionContext;

import java.io.File;
import java.time.LocalDateTime;
import java.util.*;

public class ClaimController {
    private final ClaimRepository claimRepo;
    private final LostItemRepository itemRepo;
    private final InvestigationRepository investigationRepo;
    private final FileStorage fileStorage;
    private final Notifier notifier;

    public ClaimController(ClaimRepository claimRepo, LostItemRepository itemRepo,
                           InvestigationRepository investigationRepo,
                           FileStorage fileStorage, Notifier notifier) {
        this.claimRepo = claimRepo;
        this.itemRepo = itemRepo;
        this.investigationRepo = investigationRepo;
        this.fileStorage = fileStorage;
        this.notifier = notifier;
    }

    // UC4: Submit Possession Claim
    public Map<String, Object> submitPossessionClaim(String itemRef, String foundLocation, LocalDateTime foundDate,
                                                     String itemCondition, Map<VerificationQuestion, String> answers,
                                                     List<File> proofPhotos) {
        User finder = SessionContext.getCurrentUser();
        if (finder == null) throw new IllegalStateException("Authentication required to submit possession claim.");

        LostItem item = itemRepo.findByReference(itemRef);
        if (item == null) throw new IllegalArgumentException("Item not found: " + itemRef);
        if (item.getOwnerId() == finder.getId()) {
            throw new IllegalArgumentException("You cannot submit a claim on your own lost item report.");
        }

        Claim claim = new Claim(0, itemRef, finder.getId(), finder.getName(), finder.getPhone(),
                foundLocation != null ? foundLocation.trim() : "Unknown",
                foundDate != null ? foundDate : LocalDateTime.now(),
                itemCondition != null ? itemCondition.trim() : "Good",
                ClaimStatus.PENDING_VERIFICATION, null, LocalDateTime.now());

        // Attach answers
        if (answers != null) {
            for (Map.Entry<VerificationQuestion, String> entry : answers.entrySet()) {
                claim.addAnswer(new ClaimAnswer(0, 0, entry.getKey().getId(), entry.getKey().getQuestionText(), entry.getValue()));
            }
        }

        // Attach proofs
        if (proofPhotos != null) {
            int count = 0;
            for (File pf : proofPhotos) {
                if (count++ >= 5) break;
                String path = fileStorage.save(pf);
                if (!path.isEmpty()) {
                    claim.addProof(new ClaimProof(0, 0, path));
                }
            }
        }

        int claimId = claimRepo.createClaim(claim);

        // Transition item status to CLAIM_UNDER_REVIEW
        item.markClaimUnderReview();
        itemRepo.updateStatus(itemRef, ListingStatus.CLAIM_UNDER_REVIEW);

        AuditLogger.log(finder, "SUBMIT_CLAIM", "Claim", String.valueOf(claimId), "Possession claim submitted for item " + itemRef);
        notifier.notify(item.getOwnerId(), "A new possession claim (#" + claimId + ") was submitted for your lost item '" + item.getTitle() + "'. Admin verification in progress.");

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("claimId", claimId);
        res.put("status", ClaimStatus.PENDING_VERIFICATION);
        res.put("message", "Possession claim #" + claimId + " submitted successfully! Our moderators will review the evidence.");
        return res;
    }

    // UC5: Verify Possession Claim (Admin only)
    public List<Claim> getPendingClaims() {
        SessionContext.requireAdmin();
        return claimRepo.findPending();
    }

    public Claim selectClaim(int claimId) {
        return claimRepo.findById(claimId);
    }

    public Map<String, Object> verifyClaim(int claimId) {
        Admin admin = SessionContext.requireAdmin();
        Claim claim = claimRepo.findById(claimId);
        if (claim == null) throw new IllegalArgumentException("Claim not found: " + claimId);

        LostItem item = itemRepo.findByReference(claim.getLostItemReference());

        // Business logic execution
        claim.verify(admin);
        claimRepo.updateStatus(claimId, ClaimStatus.VERIFIED);

        if (item != null) {
            item.markMatched();
            itemRepo.updateStatus(item.getReferenceId(), ListingStatus.MATCHED);

            // Notify both owner and finder with contact details
            notifier.notify(claim.getFinderId(), "Congratulations! Your claim for '" + item.getTitle() + "' was verified by admin! Owner Contact: " + item.getOwnerName() + " (" + item.getOwnerPhone() + ")");
            notifier.notify(item.getOwnerId(), "Great news! A verified claim was approved for '" + item.getTitle() + "'. Finder Contact: " + claim.getFinderName() + " (" + claim.getFinderPhone() + ")");
        }

        investigationRepo.recordDecision(admin.getId(), admin.getName(), "CLAIM", String.valueOf(claimId), DecisionType.CLAIM_VERIFIED, "Proof of possession and answers verified.");
        AuditLogger.log(admin, "VERIFY_CLAIM", "Claim", String.valueOf(claimId), "Claim verified and match confirmed.");

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("claimId", claimId);
        res.put("status", ClaimStatus.VERIFIED);
        res.put("listingStatus", ListingStatus.MATCHED);
        res.put("message", "Claim #" + claimId + " verified. Match confirmed and contact details shared.");
        return res;
    }

    public Map<String, Object> rejectClaim(int claimId, String reason) {
        Admin admin = SessionContext.requireAdmin();
        Claim claim = claimRepo.findById(claimId);
        if (claim == null) throw new IllegalArgumentException("Claim not found: " + claimId);

        claim.reject(admin, reason);
        claimRepo.updateStatus(claimId, ClaimStatus.REJECTED);

        LostItem item = itemRepo.findByReference(claim.getLostItemReference());
        if (item != null) {
            itemRepo.updateStatus(item.getReferenceId(), ListingStatus.ACTIVE_LISTING);
        }

        investigationRepo.recordDecision(admin.getId(), admin.getName(), "CLAIM", String.valueOf(claimId), DecisionType.REJECTED, reason);
        AuditLogger.log(admin, "REJECT_CLAIM", "Claim", String.valueOf(claimId), "Rejected: " + reason);
        notifier.notify(claim.getFinderId(), "Your claim #" + claimId + " for '" + (item != null ? item.getTitle() : "") + "' was rejected. Reason: " + reason);

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("claimId", claimId);
        res.put("status", ClaimStatus.REJECTED);
        res.put("message", "Claim #" + claimId + " rejected.");
        return res;
    }

    // UC7: Resolve Return Dispute
    public Map<String, Object> reportDispute(int claimId, String description) {
        User user = SessionContext.getCurrentUser();
        if (user == null) throw new IllegalStateException("Authentication required.");

        Claim claim = claimRepo.findById(claimId);
        if (claim == null) throw new IllegalArgumentException("Claim not found: " + claimId);

        investigationRepo.createDispute(claimId, claim.getLostItemReference(), user.getId(), user.getName(), description);
        claimRepo.updateStatus(claimId, ClaimStatus.DISPUTED);

        AuditLogger.log(user, "REPORT_DISPUTE", "Dispute", String.valueOf(claimId), description);

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("claimId", claimId);
        res.put("status", ClaimStatus.DISPUTED);
        res.put("message", "Dispute opened. An administrator will mediate and review the case.");
        return res;
    }

    public List<Dispute> getDisputedClaims() {
        SessionContext.requireAdmin();
        return investigationRepo.findOpenDisputes();
    }

    public Map<String, Object> resolveDispute(int disputeId, int claimId, DecisionType decision, String reason) {
        Admin admin = SessionContext.requireAdmin();
        DisputeStatus dStatus = (decision == DecisionType.DISPUTE_UPHELD) ? DisputeStatus.RESOLVED : DisputeStatus.DISMISSED;
        investigationRepo.updateDisputeStatus(disputeId, dStatus);

        Claim claim = claimRepo.findById(claimId);
        if (claim != null) {
            if (decision == DecisionType.DISPUTE_UPHELD) {
                claimRepo.updateStatus(claimId, ClaimStatus.REJECTED);
                itemRepo.updateStatus(claim.getLostItemReference(), ListingStatus.ACTIVE_LISTING);
            } else {
                claimRepo.updateStatus(claimId, ClaimStatus.VERIFIED);
            }
        }

        investigationRepo.recordDecision(admin.getId(), admin.getName(), "DISPUTE", String.valueOf(disputeId), decision, reason);
        AuditLogger.log(admin, "RESOLVE_DISPUTE", "Dispute", String.valueOf(disputeId), "Decision: " + decision + " | " + reason);

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("disputeId", disputeId);
        res.put("decision", decision);
        res.put("message", "Dispute #" + disputeId + " resolved (" + decision + ").");
        return res;
    }
}
