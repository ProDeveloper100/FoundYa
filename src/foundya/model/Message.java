package foundya.model;

import java.time.LocalDateTime;

public class Message {
    private int id;
    private int senderId;
    private String senderName;
    private int recipientId;
    private String recipientName;
    private String text;
    private LocalDateTime sentAt;

    public Message(int id, int senderId, String senderName, int recipientId, String recipientName, String text, LocalDateTime sentAt) {
        this.id = id;
        this.senderId = senderId;
        this.senderName = senderName;
        this.recipientId = recipientId;
        this.recipientName = recipientName;
        this.text = text;
        this.sentAt = sentAt != null ? sentAt : LocalDateTime.now();
    }

    public int getId() { return id; }
    public int getSenderId() { return senderId; }
    public String getSenderName() { return senderName; }
    public int getRecipientId() { return recipientId; }
    public String getRecipientName() { return recipientName; }
    public String getText() { return text; }
    public LocalDateTime getSentAt() { return sentAt; }
}
