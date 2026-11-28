package foundya.model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class ItemRequest {
    private int id;
    private int requesterId;
    private String requesterName;
    private String requesterPhone;
    private String title;
    private String description;
    private int categoryId;
    private String categoryName;
    private Arrangement arrangement;
    private Double budgetMin;
    private Double budgetMax;
    private String tradeItem;
    private LocalDate neededBy;
    private RequestStatus status;
    private LocalDateTime createdAt;

    private List<Offer> offers = new ArrayList<>();

    public ItemRequest(int id, int requesterId, String requesterName, String requesterPhone,
                       String title, String description, int categoryId, String categoryName,
                       Arrangement arrangement, Double budgetMin, Double budgetMax,
                       String tradeItem, LocalDate neededBy, RequestStatus status, LocalDateTime createdAt) {
        this.id = id;
        this.requesterId = requesterId;
        this.requesterName = requesterName;
        this.requesterPhone = requesterPhone;
        this.title = title;
        this.description = description;
        this.categoryId = categoryId;
        this.categoryName = categoryName;
        this.arrangement = arrangement;
        this.budgetMin = budgetMin;
        this.budgetMax = budgetMax;
        this.tradeItem = tradeItem;
        this.neededBy = neededBy;
        this.status = status != null ? status : RequestStatus.OPEN;
        this.createdAt = createdAt != null ? createdAt : LocalDateTime.now();
    }

    public int getId() { return id; }
    public int getRequesterId() { return requesterId; }
    public String getRequesterName() { return requesterName; }
    public String getRequesterPhone() { return requesterPhone; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public int getCategoryId() { return categoryId; }
    public String getCategoryName() { return categoryName; }
    public Arrangement getArrangement() { return arrangement; }
    public Double getBudgetMin() { return budgetMin; }
    public Double getBudgetMax() { return budgetMax; }
    public String getTradeItem() { return tradeItem; }
    public LocalDate getNeededBy() { return neededBy; }
    public RequestStatus getStatus() { return status; }
    public LocalDateTime getCreatedAt() { return createdAt; }

    public void setStatus(RequestStatus status) { this.status = status; }

    public List<Offer> getOffers() { return offers; }
    public void addOffer(Offer o) { offers.add(o); }
    public void setOffers(List<Offer> offers) { this.offers = offers; }

    // Larman Information Expert for UC11
    public Offer acceptOffer(User requester, int offerId) {
        this.status = RequestStatus.FULFILLED;
        Offer accepted = null;
        for (Offer o : offers) {
            if (o.getId() == offerId) {
                o.setStatus(OfferStatus.ACCEPTED);
                accepted = o;
            } else if (o.getStatus() == OfferStatus.PENDING) {
                o.setStatus(OfferStatus.REJECTED);
            }
        }
        return accepted;
    }
}
