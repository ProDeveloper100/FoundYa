package foundya.repository;

import foundya.db.DatabaseManager;
import foundya.model.Claim;
import foundya.model.ClaimAnswer;
import foundya.model.ClaimProof;
import foundya.model.ClaimStatus;

import java.sql.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class ClaimRepository implements Repository<Claim, Integer> {

    @Override
    public void save(Claim claim) {
        if (claim.getId() == 0) {
            String sql = "INSERT INTO claims (lost_item_reference, finder_id, finder_name, finder_phone, found_location, found_date, item_condition, status, finder_rating, submitted_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
            try (Connection conn = DatabaseManager.getInstance().getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setString(1, claim.getLostItemReference());
                ps.setInt(2, claim.getFinderId());
                ps.setString(3, claim.getFinderName());
                ps.setString(4, claim.getFinderPhone());
                ps.setString(5, claim.getFoundLocation());
                ps.setString(6, claim.getFoundDate().toString());
                ps.setString(7, claim.getItemCondition());
                ps.setString(8, claim.getStatus().name());
                if (claim.getFinderRating() != null) ps.setInt(9, claim.getFinderRating());
                else ps.setNull(9, Types.INTEGER);
                ps.setString(10, claim.getSubmittedAt().toString());
                ps.executeUpdate();
                try (ResultSet rs = ps.getGeneratedKeys()) {
                    if (rs.next()) {
                        int genId = rs.getInt(1);
                        saveChildDetails(conn, genId, claim.getAnswers(), claim.getProofs());
                    }
                }
            } catch (SQLException e) {
                System.err.println("[ClaimRepository] Insert claim error: " + e.getMessage());
            }
        } else {
            String sql = "UPDATE claims SET status = ?, finder_rating = ? WHERE id = ?";
            try (Connection conn = DatabaseManager.getInstance().getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, claim.getStatus().name());
                if (claim.getFinderRating() != null) ps.setInt(2, claim.getFinderRating());
                else ps.setNull(2, Types.INTEGER);
                ps.setInt(3, claim.getId());
                ps.executeUpdate();
            } catch (SQLException e) {
                System.err.println("[ClaimRepository] Update claim error: " + e.getMessage());
            }
        }
    }

    public int createClaim(Claim claim) {
        String sql = "INSERT INTO claims (lost_item_reference, finder_id, finder_name, finder_phone, found_location, found_date, item_condition, status, finder_rating, submitted_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = DatabaseManager.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, claim.getLostItemReference());
            ps.setInt(2, claim.getFinderId());
            ps.setString(3, claim.getFinderName());
            ps.setString(4, claim.getFinderPhone());
            ps.setString(5, claim.getFoundLocation());
            ps.setString(6, claim.getFoundDate().toString());
            ps.setString(7, claim.getItemCondition());
            ps.setString(8, claim.getStatus().name());
            if (claim.getFinderRating() != null) ps.setInt(9, claim.getFinderRating());
            else ps.setNull(9, Types.INTEGER);
            ps.setString(10, claim.getSubmittedAt().toString());
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) {
                    int genId = rs.getInt(1);
                    saveChildDetails(conn, genId, claim.getAnswers(), claim.getProofs());
                    return genId;
                }
            }
        } catch (SQLException e) {
            System.err.println("[ClaimRepository] Create claim error: " + e.getMessage());
        }
        return 0;
    }

    private void saveChildDetails(Connection conn, int claimId, List<ClaimAnswer> answers, List<ClaimProof> proofs) throws SQLException {
        if (answers != null) {
            String ansSql = "INSERT INTO claim_answers (claim_id, question_id, question_text, answer_text) VALUES (?, ?, ?, ?)";
            try (PreparedStatement ps = conn.prepareStatement(ansSql)) {
                for (ClaimAnswer a : answers) {
                    ps.setInt(1, claimId);
                    ps.setInt(2, a.getQuestionId());
                    ps.setString(3, a.getQuestionText());
                    ps.setString(4, a.getAnswerText());
                    ps.addBatch();
                }
                ps.executeBatch();
            }
        }
        if (proofs != null) {
            String prfSql = "INSERT INTO claim_proofs (claim_id, file_path) VALUES (?, ?)";
            try (PreparedStatement ps = conn.prepareStatement(prfSql)) {
                for (ClaimProof p : proofs) {
                    ps.setInt(1, claimId);
                    ps.setString(2, p.getFilePath());
                    ps.addBatch();
                }
                ps.executeBatch();
            }
        }
    }

    @Override
    public Claim findById(Integer id) {
        String sql = "SELECT * FROM claims WHERE id = ?";
        try (Connection conn = DatabaseManager.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    Claim c = mapRow(rs);
                    loadDetails(conn, c);
                    return c;
                }
            }
        } catch (SQLException e) {
            System.err.println("[ClaimRepository] Find by ID error: " + e.getMessage());
        }
        return null;
    }

    public List<Claim> findPending() {
        return queryList("SELECT * FROM claims WHERE status = 'PENDING_VERIFICATION' ORDER BY submitted_at DESC");
    }

    public List<Claim> findByItemReference(String ref) {
        return queryList("SELECT * FROM claims WHERE lost_item_reference = '" + ref + "' ORDER BY submitted_at DESC");
    }

    public List<Claim> findDisputed() {
        return queryList("SELECT * FROM claims WHERE status = 'DISPUTED' ORDER BY submitted_at DESC");
    }

    @Override
    public List<Claim> findAll() {
        return queryList("SELECT * FROM claims ORDER BY submitted_at DESC");
    }

    public void updateStatus(int claimId, ClaimStatus status) {
        String sql = "UPDATE claims SET status = ? WHERE id = ?";
        try (Connection conn = DatabaseManager.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, status.name());
            ps.setInt(2, claimId);
            ps.executeUpdate();
        } catch (SQLException e) {
            System.err.println("[ClaimRepository] Update status error: " + e.getMessage());
        }
    }

    private List<Claim> queryList(String sql) {
        List<Claim> list = new ArrayList<>();
        try (Connection conn = DatabaseManager.getInstance().getConnection();
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                Claim c = mapRow(rs);
                loadDetails(conn, c);
                list.add(c);
            }
        } catch (SQLException e) {
            System.err.println("[ClaimRepository] Query list error: " + e.getMessage());
        }
        return list;
    }

    private void loadDetails(Connection conn, Claim c) {
        // Load answers
        try (PreparedStatement ps = conn.prepareStatement("SELECT * FROM claim_answers WHERE claim_id = ?")) {
            ps.setInt(1, c.getId());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    c.addAnswer(new ClaimAnswer(
                            rs.getInt("id"),
                            rs.getInt("claim_id"),
                            rs.getInt("question_id"),
                            rs.getString("question_text"),
                            rs.getString("answer_text")
                    ));
                }
            }
        } catch (Exception ignored) {}

        // Load proofs
        try (PreparedStatement ps = conn.prepareStatement("SELECT * FROM claim_proofs WHERE claim_id = ?")) {
            ps.setInt(1, c.getId());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    c.addProof(new ClaimProof(
                            rs.getInt("id"),
                            rs.getInt("claim_id"),
                            rs.getString("file_path")
                    ));
                }
            }
        } catch (Exception ignored) {}
    }

    private Claim mapRow(ResultSet rs) throws SQLException {
        int id = rs.getInt("id");
        String ref = rs.getString("lost_item_reference");
        int finderId = rs.getInt("finder_id");
        String finderName = rs.getString("finder_name");
        String finderPhone = rs.getString("finder_phone");
        String loc = rs.getString("found_location");
        LocalDateTime foundDate = LocalDateTime.parse(rs.getString("found_date").replace(' ', 'T'));
        String condition = rs.getString("item_condition");
        ClaimStatus status = ClaimStatus.valueOf(rs.getString("status"));
        Integer rating = rs.getObject("finder_rating") != null ? rs.getInt("finder_rating") : null;
        LocalDateTime subAt = LocalDateTime.parse(rs.getString("submitted_at").replace(' ', 'T'));

        return new Claim(id, ref, finderId, finderName, finderPhone, loc, foundDate, condition, status, rating, subAt);
    }
}
