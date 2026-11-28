package foundya.repository;

import foundya.db.DatabaseManager;
import foundya.model.AuditLogEntry;
import foundya.model.User;

import java.sql.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class AuditLogRepository implements Repository<AuditLogEntry, Integer> {

    @Override
    public void save(AuditLogEntry entry) {
        String sql = "INSERT INTO audit_logs (user_id, user_name, action, target_type, target_id, reason, timestamp) VALUES (?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = DatabaseManager.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, entry.getUserId());
            ps.setString(2, entry.getUserName());
            ps.setString(3, entry.getAction());
            ps.setString(4, entry.getTargetType());
            ps.setString(5, entry.getTargetId());
            ps.setString(6, entry.getReason());
            ps.setString(7, entry.getTimestamp().toString());
            ps.executeUpdate();
        } catch (SQLException e) {
            System.err.println("[AuditLogRepository] Insert error: " + e.getMessage());
        }
    }

    @Override
    public AuditLogEntry findById(Integer id) {
        return findDetails(id);
    }

    public AuditLogEntry findDetails(int recordId) {
        String sql = "SELECT * FROM audit_logs WHERE id = ?";
        try (Connection conn = DatabaseManager.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, recordId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return mapRow(rs);
            }
        } catch (SQLException e) {
            System.err.println("[AuditLogRepository] Find details error: " + e.getMessage());
        }
        return null;
    }

    public List<AuditLogEntry> findByUser(User user) {
        if (user == null) return new ArrayList<>();
        return queryList("SELECT * FROM audit_logs WHERE user_id = " + user.getId() + " ORDER BY timestamp DESC");
    }

    public List<AuditLogEntry> search(String scope) {
        if (scope == null || scope.trim().isEmpty() || scope.equalsIgnoreCase("ALL")) {
            return findAll();
        }
        String sc = scope.trim().toLowerCase();
        String sql = "SELECT * FROM audit_logs WHERE LOWER(action) LIKE '%" + sc + "%' OR LOWER(target_type) LIKE '%" + sc + "%' OR LOWER(user_name) LIKE '%" + sc + "%' OR LOWER(target_id) LIKE '%" + sc + "%' ORDER BY timestamp DESC";
        return queryList(sql);
    }

    @Override
    public List<AuditLogEntry> findAll() {
        return queryList("SELECT * FROM audit_logs ORDER BY timestamp DESC");
    }

    private List<AuditLogEntry> queryList(String sql) {
        List<AuditLogEntry> list = new ArrayList<>();
        try (Connection conn = DatabaseManager.getInstance().getConnection();
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                list.add(mapRow(rs));
            }
        } catch (SQLException e) {
            System.err.println("[AuditLogRepository] Query list error: " + e.getMessage());
        }
        return list;
    }

    private AuditLogEntry mapRow(ResultSet rs) throws SQLException {
        int id = rs.getInt("id");
        int userId = rs.getInt("user_id");
        String userName = rs.getString("user_name");
        String action = rs.getString("action");
        String targetType = rs.getString("target_type");
        String targetId = rs.getString("target_id");
        String reason = rs.getString("reason");
        LocalDateTime ts = LocalDateTime.parse(rs.getString("timestamp").replace(' ', 'T'));

        return new AuditLogEntry(id, userId, userName, action, targetType, targetId, reason, ts);
    }
}
