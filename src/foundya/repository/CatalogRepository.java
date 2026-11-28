package foundya.repository;

import foundya.db.DatabaseManager;
import foundya.model.Category;
import foundya.model.Message;
import foundya.model.Notification;
import foundya.model.VerificationQuestion;

import java.sql.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class CatalogRepository {

    public List<Category> findAllCategories() {
        List<Category> list = new ArrayList<>();
        String sql = "SELECT * FROM categories ORDER BY id ASC";
        try (Connection conn = DatabaseManager.getInstance().getConnection();
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                Category c = new Category(rs.getInt("id"), rs.getString("name"));
                loadCategoryQuestions(conn, c);
                list.add(c);
            }
        } catch (SQLException e) {
            System.err.println("[CatalogRepository] Error finding categories: " + e.getMessage());
        }
        return list;
    }

    private void loadCategoryQuestions(Connection conn, Category cat) {
        String sql = "SELECT * FROM verification_questions WHERE category_id = ? AND item_reference IS NULL";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, cat.getId());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    cat.addDefaultQuestion(new VerificationQuestion(
                            rs.getInt("id"),
                            rs.getInt("category_id"),
                            null,
                            rs.getString("question_text")
                    ));
                }
            }
        } catch (SQLException ignored) {}
    }

    public List<VerificationQuestion> findQuestionsByCategory(int categoryId) {
        List<VerificationQuestion> list = new ArrayList<>();
        String sql = "SELECT * FROM verification_questions WHERE category_id = ? AND item_reference IS NULL";
        try (Connection conn = DatabaseManager.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, categoryId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new VerificationQuestion(
                            rs.getInt("id"),
                            rs.getInt("category_id"),
                            null,
                            rs.getString("question_text")
                    ));
                }
            }
        } catch (SQLException ignored) {}
        return list;
    }

    public List<String> findProhibitedItems() {
        List<String> list = new ArrayList<>();
        String sql = "SELECT keyword FROM prohibited_items ORDER BY keyword ASC";
        try (Connection conn = DatabaseManager.getInstance().getConnection();
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                list.add(rs.getString("keyword"));
            }
        } catch (SQLException e) {
            System.err.println("[CatalogRepository] Error finding prohibited items: " + e.getMessage());
        }
        return list;
    }

    public void addProhibitedItem(String keyword) {
        String sql = "INSERT OR IGNORE INTO prohibited_items (keyword) VALUES (?)";
        try (Connection conn = DatabaseManager.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, keyword.trim().toLowerCase());
            ps.executeUpdate();
        } catch (SQLException e) {
            System.err.println("[CatalogRepository] Error adding prohibited item: " + e.getMessage());
        }
    }

    // Notifications
    public List<Notification> findNotificationsByUser(int recipientId) {
        List<Notification> list = new ArrayList<>();
        String sql = "SELECT * FROM notifications WHERE recipient_id = ? ORDER BY created_at DESC";
        try (Connection conn = DatabaseManager.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, recipientId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new Notification(
                            rs.getInt("id"),
                            rs.getInt("recipient_id"),
                            rs.getString("message"),
                            rs.getInt("is_read") == 1,
                            LocalDateTime.parse(rs.getString("created_at").replace(' ', 'T'))
                    ));
                }
            }
        } catch (SQLException e) {
            System.err.println("[CatalogRepository] Error finding notifications: " + e.getMessage());
        }
        return list;
    }

    public int getUnreadNotificationCount(int recipientId) {
        String sql = "SELECT COUNT(*) FROM notifications WHERE recipient_id = ? AND is_read = 0";
        try (Connection conn = DatabaseManager.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, recipientId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return rs.getInt(1);
            }
        } catch (SQLException ignored) {}
        return 0;
    }

    public void markNotificationsAsRead(int recipientId) {
        String sql = "UPDATE notifications SET is_read = 1 WHERE recipient_id = ?";
        try (Connection conn = DatabaseManager.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, recipientId);
            ps.executeUpdate();
        } catch (SQLException ignored) {}
    }

    // Messages
    public void sendMessage(int senderId, String senderName, int recipientId, String recipientName, String text) {
        String sql = "INSERT INTO messages (sender_id, sender_name, recipient_id, recipient_name, text, sent_at) VALUES (?, ?, ?, ?, ?, datetime('now'))";
        try (Connection conn = DatabaseManager.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, senderId);
            ps.setString(2, senderName);
            ps.setInt(3, recipientId);
            ps.setString(4, recipientName);
            ps.setString(5, text);
            ps.executeUpdate();
        } catch (SQLException e) {
            System.err.println("[CatalogRepository] Error sending message: " + e.getMessage());
        }
    }

    public List<Message> findMessagesBetween(int u1, int u2) {
        List<Message> list = new ArrayList<>();
        String sql = "SELECT * FROM messages WHERE (sender_id = ? AND recipient_id = ?) OR (sender_id = ? AND recipient_id = ?) ORDER BY sent_at ASC";
        try (Connection conn = DatabaseManager.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, u1);
            ps.setInt(2, u2);
            ps.setInt(3, u2);
            ps.setInt(4, u1);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new Message(
                            rs.getInt("id"),
                            rs.getInt("sender_id"),
                            rs.getString("sender_name"),
                            rs.getInt("recipient_id"),
                            rs.getString("recipient_name"),
                            rs.getString("text"),
                            LocalDateTime.parse(rs.getString("sent_at").replace(' ', 'T'))
                    ));
                }
            }
        } catch (SQLException e) {
            System.err.println("[CatalogRepository] Error finding messages: " + e.getMessage());
        }
        return list;
    }
}
