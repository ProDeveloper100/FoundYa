package foundya.model;

import java.time.LocalDateTime;

public class Notification {
    private int id;
    private int recipientId;
    private String message;
    private boolean isRead;
    private LocalDateTime createdAt;

    public Notification(int id, int recipientId, String message, boolean isRead, LocalDateTime createdAt) {
        this.id = id;
        this.recipientId = recipientId;
        this.message = message;
        this.isRead = isRead;
        this.createdAt = createdAt != null ? createdAt : LocalDateTime.now();
    }

    public int getId() { return id; }
    public int getRecipientId() { return recipientId; }
    public String getMessage() { return message; }
    public boolean isRead() { return isRead; }
    public LocalDateTime getCreatedAt() { return createdAt; }

    public void markAsRead() { this.isRead = true; }
}
