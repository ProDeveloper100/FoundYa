package foundya.repository;

import foundya.db.DatabaseManager;
import foundya.model.ItemImage;
import foundya.model.ListingStatus;
import foundya.model.LostItem;
import foundya.model.VerificationQuestion;

import java.sql.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class LostItemRepository implements Repository<LostItem, String> {

    @Override
    public void save(LostItem item) {
        String checkSql = "SELECT reference_id FROM lost_items WHERE reference_id = ?";
        boolean exists = false;
        try (Connection conn = DatabaseManager.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(checkSql)) {
            ps.setString(1, item.getReferenceId());
            try (ResultSet rs = ps.executeQuery()) {
                exists = rs.next();
            }
        } catch (SQLException e) {
            System.err.println("[LostItemRepository] Check error: " + e.getMessage());
        }

        if (!exists) {
            String sql = "INSERT INTO lost_items (reference_id, title, category_id, category_name, description, distinguishing_marks, date_lost, location, status, owner_id, owner_name, owner_phone, return_date, submitted_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
            try (Connection conn = DatabaseManager.getInstance().getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, item.getReferenceId());
                ps.setString(2, item.getTitle());
                ps.setInt(3, item.getCategoryId());
                ps.setString(4, item.getCategoryName());
                ps.setString(5, item.getDescription());
                ps.setString(6, item.getDistinguishingMarks());
                ps.setString(7, item.getDateLost() != null ? item.getDateLost().toString() : "");
                ps.setString(8, item.getLocation());
                ps.setString(9, item.getStatus().name());
                ps.setInt(10, item.getOwnerId());
                ps.setString(11, item.getOwnerName());
                ps.setString(12, item.getOwnerPhone());
                ps.setString(13, item.getReturnDate() != null ? item.getReturnDate().toString() : null);
                ps.setString(14, item.getSubmittedAt().toString());
                ps.executeUpdate();
            } catch (SQLException e) {
                System.err.println("[LostItemRepository] Insert error: " + e.getMessage());
            }
        } else {
            String sql = "UPDATE lost_items SET title = ?, category_id = ?, category_name = ?, description = ?, distinguishing_marks = ?, date_lost = ?, location = ?, status = ?, return_date = ? WHERE reference_id = ?";
            try (Connection conn = DatabaseManager.getInstance().getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, item.getTitle());
                ps.setInt(2, item.getCategoryId());
                ps.setString(3, item.getCategoryName());
                ps.setString(4, item.getDescription());
                ps.setString(5, item.getDistinguishingMarks());
                ps.setString(6, item.getDateLost() != null ? item.getDateLost().toString() : "");
                ps.setString(7, item.getLocation());
                ps.setString(8, item.getStatus().name());
                ps.setString(9, item.getReturnDate() != null ? item.getReturnDate().toString() : null);
                ps.setString(10, item.getReferenceId());
                ps.executeUpdate();
            } catch (SQLException e) {
                System.err.println("[LostItemRepository] Update error: " + e.getMessage());
            }
        }
    }

    public void addImage(String itemReference, String filePath) {
        String sql = "INSERT INTO item_images (item_reference, file_path, uploaded_at) VALUES (?, ?, datetime('now'))";
        try (Connection conn = DatabaseManager.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, itemReference);
            ps.setString(2, filePath);
            ps.executeUpdate();
        } catch (SQLException e) {
            System.err.println("[LostItemRepository] Add image error: " + e.getMessage());
        }
    }

    public void addVerificationQuestion(String itemReference, String questionText) {
        String sql = "INSERT INTO verification_questions (item_reference, question_text) VALUES (?, ?)";
        try (Connection conn = DatabaseManager.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, itemReference);
            ps.setString(2, questionText);
            ps.executeUpdate();
        } catch (SQLException e) {
            System.err.println("[LostItemRepository] Add question error: " + e.getMessage());
        }
    }

    @Override
    public LostItem findById(String referenceId) {
        return findByReference(referenceId);
    }

    public LostItem findByReference(String ref) {
        String sql = "SELECT * FROM lost_items WHERE reference_id = ?";
        try (Connection conn = DatabaseManager.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, ref);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    LostItem item = mapRow(rs);
                    loadDetails(conn, item);
                    return item;
                }
            }
        } catch (SQLException e) {
            System.err.println("[LostItemRepository] Find by ref error: " + e.getMessage());
        }
        return null;
    }

    public List<LostItem> findPending() {
        return queryList("SELECT * FROM lost_items WHERE status = 'PENDING_REVIEW' ORDER BY submitted_at DESC");
    }

    public List<LostItem> findActiveListings() {
        return queryList("SELECT * FROM lost_items WHERE status IN ('ACTIVE_LISTING', 'CLAIM_UNDER_REVIEW', 'MATCHED') ORDER BY submitted_at DESC");
    }

    public List<LostItem> findByOwner(int ownerId) {
        return queryList("SELECT * FROM lost_items WHERE owner_id = " + ownerId + " ORDER BY submitted_at DESC");
    }

    public List<LostItem> searchOpen(String keyword, Integer categoryId, String location) {
        StringBuilder sb = new StringBuilder("SELECT * FROM lost_items WHERE status IN ('ACTIVE_LISTING', 'CLAIM_UNDER_REVIEW') ");
        if (keyword != null && !keyword.trim().isEmpty()) {
            String kw = keyword.trim().toLowerCase();
            sb.append("AND (LOWER(title) LIKE '%").append(kw).append("%' OR LOWER(description) LIKE '%").append(kw).append("%' OR LOWER(distinguishing_marks) LIKE '%").append(kw).append("%') ");
        }
        if (categoryId != null && categoryId > 0) {
            sb.append("AND category_id = ").append(categoryId).append(" ");
        }
        if (location != null && !location.trim().isEmpty()) {
            sb.append("AND LOWER(location) LIKE '%").append(location.trim().toLowerCase()).append("%' ");
        }
        sb.append("ORDER BY submitted_at DESC");
        return queryList(sb.toString());
    }

    @Override
    public List<LostItem> findAll() {
        return queryList("SELECT * FROM lost_items ORDER BY submitted_at DESC");
    }

    public void updateStatus(String ref, ListingStatus status) {
        String sql = "UPDATE lost_items SET status = ? WHERE reference_id = ?";
        try (Connection conn = DatabaseManager.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, status.name());
            ps.setString(2, ref);
            ps.executeUpdate();
        } catch (SQLException e) {
            System.err.println("[LostItemRepository] Update status error: " + e.getMessage());
        }
    }

    private List<LostItem> queryList(String sql) {
        List<LostItem> list = new ArrayList<>();
        try (Connection conn = DatabaseManager.getInstance().getConnection();
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                LostItem item = mapRow(rs);
                loadDetails(conn, item);
                list.add(item);
            }
        } catch (SQLException e) {
            System.err.println("[LostItemRepository] Query list error: " + e.getMessage());
        }
        return list;
    }

    private void loadDetails(Connection conn, LostItem item) {
        // Load images
        try (PreparedStatement ps = conn.prepareStatement("SELECT * FROM item_images WHERE item_reference = ?")) {
            ps.setString(1, item.getReferenceId());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    item.addImage(new ItemImage(
                            rs.getInt("id"),
                            rs.getString("item_reference"),
                            rs.getString("file_path"),
                            LocalDateTime.parse(rs.getString("uploaded_at").replace(' ', 'T'))
                    ));
                }
            }
        } catch (Exception ignored) {}

        // Load verification questions (both category defaults and item-specific)
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT * FROM verification_questions WHERE item_reference = ? OR (category_id = ? AND item_reference IS NULL)")) {
            ps.setString(1, item.getReferenceId());
            ps.setInt(2, item.getCategoryId());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    item.addVerificationQuestion(new VerificationQuestion(
                            rs.getInt("id"),
                            rs.getObject("category_id") != null ? rs.getInt("category_id") : null,
                            rs.getString("item_reference"),
                            rs.getString("question_text")
                    ));
                }
            }
        } catch (Exception ignored) {}
    }

    private LostItem mapRow(ResultSet rs) throws SQLException {
        String ref = rs.getString("reference_id");
        String title = rs.getString("title");
        int catId = rs.getInt("category_id");
        String catName = rs.getString("category_name");
        String desc = rs.getString("description");
        String marks = rs.getString("distinguishing_marks");
        LocalDateTime dateLost = parseDate(rs.getString("date_lost"));
        String location = rs.getString("location");
        ListingStatus status = ListingStatus.valueOf(rs.getString("status"));
        int ownerId = rs.getInt("owner_id");
        String ownerName = rs.getString("owner_name");
        String ownerPhone = rs.getString("owner_phone");
        LocalDateTime returnDate = parseDate(rs.getString("return_date"));
        LocalDateTime submittedAt = parseDate(rs.getString("submitted_at"));

        return new LostItem(ref, title, catId, catName, desc, marks, dateLost, location, status, ownerId, ownerName, ownerPhone, returnDate, submittedAt);
    }

    private LocalDateTime parseDate(String s) {
        if (s == null || s.trim().isEmpty()) return null;
        try {
            return LocalDateTime.parse(s.replace(' ', 'T'));
        } catch (Exception e) {
            return null;
        }
    }
}
