package foundya.model;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class Offer {
    private int id;
    private int requestId;
    private int offerorId;
    private String offerorName;
    private String offerorPhone;
    private OfferType offerType;
    private Double price;
    private String tradeItem;
    private String itemCondition;
    private String message;
    private OfferStatus status;
    private LocalDateTime submittedAt;

    private List<OfferImage> photos = new ArrayList<>();

    public Offer(int id, int requestId, int offerorId, String offerorName, String offerorPhone,
                 OfferType offerType, Double price, String tradeItem, String itemCondition,
                 String message, OfferStatus status, LocalDateTime submittedAt) {
        this.id = id;
        this.requestId = requestId;
        this.offerorId = offerorId;
        this.offerorName = offerorName;
        this.offerorPhone = offerorPhone;
        this.offerType = offerType;
        this.price = price;
        this.tradeItem = tradeItem;
        this.itemCondition = itemCondition;
        this.message = message;
        this.status = status != null ? status : OfferStatus.PENDING;
        this.submittedAt = submittedAt != null ? submittedAt : LocalDateTime.now();
    }

    public int getId() { return id; }
    public int getRequestId() { return requestId; }
    public int getOfferorId() { return offerorId; }
    public String getOfferorName() { return offerorName; }
    public String getOfferorPhone() { return offerorPhone; }
    public OfferType getOfferType() { return offerType; }
    public Double getPrice() { return price; }
    public String getTradeItem() { return tradeItem; }
    public String getItemCondition() { return itemCondition; }
    public String getMessage() { return message; }
    public OfferStatus getStatus() { return status; }
    public LocalDateTime getSubmittedAt() { return submittedAt; }

    public void setStatus(OfferStatus status) { this.status = status; }

    public List<OfferImage> getPhotos() { return photos; }
    public void addPhoto(OfferImage p) { photos.add(p); }
    public void setPhotos(List<OfferImage> photos) { this.photos = photos; }
}
