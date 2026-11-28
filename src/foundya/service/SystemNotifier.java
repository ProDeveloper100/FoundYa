package foundya.service;

import foundya.db.DatabaseManager;
import foundya.model.User;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

public class SystemNotifier implements Notifier {
    @Override
    public void notify(User recipient, String message) {
        if (recipient != null) {
            notify(recipient.getId(), message);
        }
    }

    @Override
    public void notify(int recipientId, String message) {
        System.out.printf("[NOTIFICATION] to User #%d: %s%n", recipientId, message);
        try (Connection conn = DatabaseManager.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "INSERT INTO notifications (recipient_id, message, is_read, created_at) VALUES (?, ?, 0, datetime('now'))")) {
            ps.setInt(1, recipientId);
            ps.setString(2, message);
            ps.executeUpdate();
        } catch (SQLException e) {
            System.err.println("[SystemNotifier] Error saving notification: " + e.getMessage());
        }
    }
}
