package foundya.service;

import foundya.db.DatabaseManager;
import foundya.model.User;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

public class AuditLogger {
    public static void log(User user, String action, String targetType, String targetId) {
        log(user, action, targetType, targetId, "");
    }

    public static void log(User user, String action, String targetType, String targetId, String reason) {
        int userId = (user != null) ? user.getId() : 0;
        String userName = (user != null) ? user.getName() : "Anonymous/System";

        System.out.printf("[AUDIT] User: %s (%d) | Action: %s | Target: %s (%s) | Reason: %s%n",
                userName, userId, action, targetType, targetId, reason);

        try (Connection conn = DatabaseManager.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "INSERT INTO audit_logs (user_id, user_name, action, target_type, target_id, reason, timestamp) VALUES (?, ?, ?, ?, ?, ?, datetime('now'))")) {
            ps.setInt(1, userId);
            ps.setString(2, userName);
            ps.setString(3, action);
            ps.setString(4, targetType);
            ps.setString(5, targetId);
            ps.setString(6, reason != null ? reason : "");
            ps.executeUpdate();
        } catch (SQLException e) {
            System.err.println("[AuditLogger] Error writing audit log: " + e.getMessage());
        }
    }
}
