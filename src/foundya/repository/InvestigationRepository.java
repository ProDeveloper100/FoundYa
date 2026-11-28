package foundya.repository;

import foundya.db.DatabaseManager;
import foundya.model.AccountFlag;
import foundya.model.Dispute;
import foundya.model.DisputeStatus;
import foundya.model.Investigation;
import foundya.model.InvestigationOutcome;
import foundya.model.DecisionType;

import java.sql.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class InvestigationRepository implements Repository<Investigation, Integer> {

    @Override
    public void save(Investigation inv) {
        String sql = "INSERT INTO investigations (admin_id, admin_name, scope, findings, outcome, created_at) VALUES (?, ?, ?, ?, ?, ?)";
        try (Connection conn = DatabaseManager.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, inv.getAdminId());
            ps.setString(2, inv.getAdminName());
            ps.setString(3, inv.getScope());
            ps.setString(4, inv.getFindings());
            ps.setString(5, inv.getOutcome().name());
            ps.setString(6, inv.getCreatedAt().toString());
            ps.executeUpdate();
        } catch (SQLException e) {
            System.err.println("[InvestigationRepository] Insert investigation error: " + e.getMessage());
        }
    }

    @Override
    public Investigation findById(Integer id) {
        String sql = "SELECT * FROM investigations WHERE id = ?";
        try (Connection conn = DatabaseManager.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return mapRow(rs);
            }
        } catch (SQLException e) {
            System.err.println("[InvestigationRepository] Find error: " + e.getMessage());
        }
        return null;
    }

    @Override
    public List<Investigation> findAll() {
        List<Investigation> list = new ArrayList<>();
        String sql = "SELECT * FROM investigations ORDER BY created_at DESC";
        try (Connection conn = DatabaseManager.getInstance().getConnection();
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                list.add(mapRow(rs));
            }
        } catch (SQLException e) {
            System.err.println("[InvestigationRepository] Find all error: " + e.getMessage());
        }
        return list;
    }

    // Account Flags (UC8 & UC12)
    public void addFlag(int userId, int adminId, String adminName, String reason) {
        String sql = "INSERT INTO account_flags (user_id, admin_id, admin_name, reason, is_cleared, flagged_at) VALUES (?, ?, ?, ?, 0, datetime('now'))";
        try (Connection conn = DatabaseManager.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            ps.setInt(2, adminId);
            ps.setString(3, adminName);
            ps.setString(4, reason);
            ps.executeUpdate();
        } catch (SQLException e) {
            System.err.println("[InvestigationRepository] Add flag error: " + e.getMessage());
        }
    }

    public List<AccountFlag> findFlagsByUser(int userId) {
        List<AccountFlag> list = new ArrayList<>();
        String sql = "SELECT * FROM account_flags WHERE user_id = ? ORDER BY flagged_at DESC";
        try (Connection conn = DatabaseManager.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new AccountFlag(
                            rs.getInt("id"),
                            rs.getInt("user_id"),
                            rs.getInt("admin_id"),
                            rs.getString("admin_name"),
                            rs.getString("reason"),
                            rs.getInt("is_cleared") == 1,
                            LocalDateTime.parse(rs.getString("flagged_at").replace(' ', 'T'))
                    ));
                }
            }
        } catch (SQLException e) {
            System.err.println("[InvestigationRepository] Find flags error: " + e.getMessage());
        }
        return list;
    }

    public int getFlagCount(int userId) {
        String sql = "SELECT COUNT(*) FROM account_flags WHERE user_id = ? AND is_cleared = 0";
        try (Connection conn = DatabaseManager.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return rs.getInt(1);
            }
        } catch (Exception e) {
            return 0;
        }
        return 0;
    }

    // Disputes (UC7)
    public void createDispute(int claimId, String itemRef, int reporterId, String reporterName, String description) {
        String sql = "INSERT INTO disputes (claim_id, lost_item_reference, reporter_id, reporter_name, description, status, reported_at) VALUES (?, ?, ?, ?, ?, 'OPEN', datetime('now'))";
        try (Connection conn = DatabaseManager.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, claimId);
            ps.setString(2, itemRef);
            ps.setInt(3, reporterId);
            ps.setString(4, reporterName);
            ps.setString(5, description);
            ps.executeUpdate();
        } catch (SQLException e) {
            System.err.println("[InvestigationRepository] Create dispute error: " + e.getMessage());
        }
    }

    public List<Dispute> findOpenDisputes() {
        List<Dispute> list = new ArrayList<>();
        String sql = "SELECT * FROM disputes WHERE status = 'OPEN' ORDER BY reported_at DESC";
        try (Connection conn = DatabaseManager.getInstance().getConnection();
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                list.add(new Dispute(
                        rs.getInt("id"),
                        rs.getInt("claim_id"),
                        rs.getString("lost_item_reference"),
                        rs.getInt("reporter_id"),
                        rs.getString("reporter_name"),
                        rs.getString("description"),
                        DisputeStatus.valueOf(rs.getString("status")),
                        LocalDateTime.parse(rs.getString("reported_at").replace(' ', 'T'))
                ));
            }
        } catch (SQLException e) {
            System.err.println("[InvestigationRepository] Find disputes error: " + e.getMessage());
        }
        return list;
    }

    public void updateDisputeStatus(int disputeId, DisputeStatus status) {
        String sql = "UPDATE disputes SET status = ? WHERE id = ?";
        try (Connection conn = DatabaseManager.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, status.name());
            ps.setInt(2, disputeId);
            ps.executeUpdate();
        } catch (SQLException e) {
            System.err.println("[InvestigationRepository] Update dispute error: " + e.getMessage());
        }
    }

    // Moderation Decisions (UC3, UC5, UC7)
    public void recordDecision(int adminId, String adminName, String targetType, String targetId, DecisionType decision, String reason) {
        String sql = "INSERT INTO moderation_decisions (admin_id, admin_name, target_type, target_id, decision, reason, decided_at) VALUES (?, ?, ?, ?, ?, ?, datetime('now'))";
        try (Connection conn = DatabaseManager.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, adminId);
            ps.setString(2, adminName);
            ps.setString(3, targetType);
            ps.setString(4, targetId);
            ps.setString(5, decision.name());
            ps.setString(6, reason != null ? reason : "");
            ps.executeUpdate();
        } catch (SQLException e) {
            System.err.println("[InvestigationRepository] Record decision error: " + e.getMessage());
        }
    }

    private Investigation mapRow(ResultSet rs) throws SQLException {
        int id = rs.getInt("id");
        int adminId = rs.getInt("admin_id");
        String adminName = rs.getString("admin_name");
        String scope = rs.getString("scope");
        String findings = rs.getString("findings");
        InvestigationOutcome outcome = InvestigationOutcome.valueOf(rs.getString("outcome"));
        LocalDateTime created = LocalDateTime.parse(rs.getString("created_at").replace(' ', 'T'));

        return new Investigation(id, adminId, adminName, scope, findings, outcome, created);
    }
}
