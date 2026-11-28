package foundya.controller;

import foundya.model.*;
import foundya.repository.RequestRepository;
import foundya.service.AuditLogger;
import foundya.service.FileStorage;
import foundya.service.Notifier;
import foundya.service.ProhibitedItemScreener;
import foundya.service.SessionContext;

import java.io.File;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

public class RequestBoardController {
    private final RequestRepository requestRepo;
    private final ProhibitedItemScreener screener;
    private final FileStorage fileStorage;
    private final Notifier notifier;

    public RequestBoardController(RequestRepository requestRepo, ProhibitedItemScreener screener,
                                  FileStorage fileStorage, Notifier notifier) {
        this.requestRepo = requestRepo;
        this.screener = screener;
        this.fileStorage = fileStorage;
        this.notifier = notifier;
    }

    // UC9: Post Item Request
    public Map<String, Object> postItemRequest(String title, String description, int categoryId, String categoryName,
                                              Arrangement arrangement, Double budgetMin, Double budgetMax,
                                              String tradeItem, LocalDate neededBy) {
        User requester = SessionContext.getCurrentUser();
        if (requester == null) throw new IllegalStateException("Authentication required to post item request.");

        if (title == null || title.trim().isEmpty()) {
            throw new IllegalArgumentException("Request title is required.");
        }
        if (description == null || description.trim().isEmpty()) {
            throw new IllegalArgumentException("Description is required.");
        }

        // Loop check: Prohibited items screening (Pure Fabrication)
        if (!screener.isAllowed(title, description)) {
            String matched = screener.getMatchedKeyword(title, description);
            throw new SecurityException("Request rejected: Contains prohibited keyword '" + matched + "'. System policy strictly forbids trading restricted items.");
        }

        ItemRequest req = new ItemRequest(0, requester.getId(), requester.getName(), requester.getPhone(),
                title.trim(), description.trim(), categoryId, categoryName,
                arrangement != null ? arrangement : Arrangement.BUY,
                budgetMin, budgetMax, tradeItem, neededBy,
                RequestStatus.OPEN, LocalDateTime.now());

        int reqId = requestRepo.createRequest(req);
        AuditLogger.log(requester, "POST_REQUEST", "ItemRequest", String.valueOf(reqId), "New request posted for " + title);

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("requestId", reqId);
        res.put("status", RequestStatus.OPEN);
        res.put("message", "Request #" + reqId + " posted to the Community Board successfully!");
        return res;
    }

    public List<ItemRequest> getOpenRequests() {
        return requestRepo.findOpen();
    }

    public ItemRequest viewRequest(int requestId) {
        return requestRepo.findById(requestId);
    }

    // UC10: Submit Offer on Item Request
    public Map<String, Object> submitOffer(int requestId, OfferType type, Double price,
                                           String tradeItem, String condition, String message,
                                           List<File> photos) {
        User offeror = SessionContext.getCurrentUser();
        if (offeror == null) throw new IllegalStateException("Authentication required to submit an offer.");

        ItemRequest req = requestRepo.findById(requestId);
        if (req == null) throw new IllegalArgumentException("Request not found: " + requestId);
        if (req.getStatus() != RequestStatus.OPEN) {
            throw new IllegalStateException("Cannot submit offer: Request is already " + req.getStatus());
        }
        if (req.getRequesterId() == offeror.getId()) {
            throw new IllegalArgumentException("You cannot submit an offer on your own item request.");
        }

        Offer offer = new Offer(0, requestId, offeror.getId(), offeror.getName(), offeror.getPhone(),
                type != null ? type : OfferType.SALE, price, tradeItem,
                condition != null ? condition.trim() : "Good",
                message != null ? message.trim() : "",
                OfferStatus.PENDING, LocalDateTime.now());

        // Upload photos in loop
        if (photos != null) {
            for (File pf : photos) {
                String path = fileStorage.save(pf);
                if (!path.isEmpty()) {
                    offer.addPhoto(new OfferImage(0, 0, path));
                }
            }
        }

        int offerId = requestRepo.createOffer(offer);

        AuditLogger.log(offeror, "SUBMIT_OFFER", "Offer", String.valueOf(offerId), "Offer submitted on Request #" + requestId);
        notifier.notify(req.getRequesterId(), "New offer received on your request '" + req.getTitle() + "' from " + offeror.getName() + "!");

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("offerId", offerId);
        res.put("status", OfferStatus.PENDING);
        res.put("message", "Offer #" + offerId + " submitted successfully!");
        return res;
    }

    // UC11: Review and Accept Offer
    public List<Offer> getOffers(int requestId) {
        return requestRepo.findOffersByRequest(requestId);
    }

    public Offer selectOffer(int offerId) {
        return requestRepo.findOfferById(offerId);
    }

    public Map<String, Object> acceptOffer(int offerId) {
        User requester = SessionContext.getCurrentUser();
        if (requester == null) throw new IllegalStateException("Authentication required.");

        Offer offer = requestRepo.findOfferById(offerId);
        if (offer == null) throw new IllegalArgumentException("Offer not found: " + offerId);

        ItemRequest req = requestRepo.findById(offer.getRequestId());
        if (req == null) throw new IllegalArgumentException("Associated request not found.");
        if (req.getRequesterId() != requester.getId() && !requester.isAdmin()) {
            throw new SecurityException("Only the requester can accept an offer on this request.");
        }

        // Domain Expert operation: Mark selected accepted, and loop over other pending offers to reject them
        req.acceptOffer(requester, offerId);

        requestRepo.updateOfferStatus(offerId, OfferStatus.ACCEPTED);
        requestRepo.rejectOtherOffers(req.getId(), offerId);
        requestRepo.updateStatus(req.getId(), RequestStatus.FULFILLED);

        AuditLogger.log(requester, "ACCEPT_OFFER", "Offer", String.valueOf(offerId), "Accepted offer for Request #" + req.getId());

        // Notify chosen offeror
        notifier.notify(offer.getOfferorId(), "Congratulations! Your offer for '" + req.getTitle() + "' was ACCEPTED! Requester Contact: " + req.getRequesterName() + " (" + req.getRequesterPhone() + ")");

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("offerId", offerId);
        res.put("offerStatus", OfferStatus.ACCEPTED);
        res.put("requestStatus", RequestStatus.FULFILLED);
        res.put("message", "Offer #" + offerId + " accepted! The request is now fulfilled and contact info has been sent.");
        return res;
    }
}
