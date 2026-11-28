package foundya.model;

import java.time.LocalDateTime;

public class ItemImage extends ImageAttachment {
    private String itemReference;
    private LocalDateTime uploadedAt;

    public ItemImage(int id, String itemReference, String filePath, LocalDateTime uploadedAt) {
        super(id, filePath);
        this.itemReference = itemReference;
        this.uploadedAt = uploadedAt != null ? uploadedAt : LocalDateTime.now();
    }

    public String getItemReference() { return itemReference; }
    public LocalDateTime getUploadedAt() { return uploadedAt; }
}
