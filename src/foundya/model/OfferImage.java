package foundya.model;

public class OfferImage extends ImageAttachment {
    private int offerId;

    public OfferImage(int id, int offerId, String filePath) {
        super(id, filePath);
        this.offerId = offerId;
    }

    public int getOfferId() { return offerId; }
}
