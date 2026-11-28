package foundya.repository;

import foundya.db.DatabaseManager;
import foundya.model.AccountStatus;
import foundya.model.Admin;
import foundya.model.User;
import foundya.model.UserRole;

import java.sql.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class UserRepository implements Repository<User, Integer> {

    @Override
    public void save(User user) {
        if (user.getId() == 0) {
            // Insert
            String sql = "INSERT INTO users (name, email, phone, password_hash, role, status, created_at) VALUES (?, ?, ?, ?, ?, ?, ?)";
            try (Connection conn = DatabaseManager.getInstance().getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setString(1, user.getName());
                ps.setString(2, user.getEmail());
                ps.setString(3, user.getPhone());
                ps.setString(4, user.getPasswordHash());
                ps.setString(5, user.getRole().name());
                ps.setString(6, user.getStatus().name());
                String createdStr = (user.getCreatedAt() != null)
                        ? user.getCreatedAt().format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))
                        : "2026-11-28 08:31:10";
                ps.setString(7, createdStr);
                ps.executeUpdate();
                try (ResultSet rs = ps.getGeneratedKeys()) {
                    if (rs.next()) {
                        int genId = rs.getInt(1);
                        int yr = (user.getCreatedAt() != null ? user.getCreatedAt().getYear() : 2026) % 100;
                        String code = String.format("FY-%02d-%05d", yr, genId);
                        user.setAccountCode(code);
                        try (PreparedStatement updatePs = conn.prepareStatement("UPDATE users SET account_code = ? WHERE id = ?")) {
                            updatePs.setString(1, code);
                            updatePs.setInt(2, genId);
                            updatePs.executeUpdate();
                        }
                    }
                }
            } catch (SQLException e) {
                System.err.println("[UserRepository] Error inserting user: " + e.getMessage());
            }
        } else {
            // Update
            String sql = "UPDATE users SET name = ?, email = ?, phone = ?, password_hash = ?, role = ?, status = ? WHERE id = ?";
            try (Connection conn = DatabaseManager.getInstance().getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, user.getName());
                ps.setString(2, user.getEmail());
                ps.setString(3, user.getPhone());
                ps.setString(4, user.getPasswordHash());
                ps.setString(5, user.getRole().name());
                ps.setString(6, user.getStatus().name());
                ps.setInt(7, user.getId());
                ps.executeUpdate();
            } catch (SQLException e) {
                System.err.println("[UserRepository] Error updating user: " + e.getMessage());
            }
        }
    }

    @Override
    public User findById(Integer id) {
        String sql = "SELECT * FROM users WHERE id = ?";
        try (Connection conn = DatabaseManager.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return mapRow(rs);
            }
        } catch (SQLException e) {
            System.err.println("[UserRepository] Error finding user: " + e.getMessage());
        }
        return null;
    }

    public User findByEmail(String email) {
        String sql = "SELECT * FROM users WHERE LOWER(email) = LOWER(?)";
        try (Connection conn = DatabaseManager.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, email.trim());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return mapRow(rs);
            }
        } catch (SQLException e) {
            System.err.println("[UserRepository] Error finding by email: " + e.getMessage());
        }
        return null;
    }

    public boolean emailExists(String email) {
        return findByEmail(email) != null;
    }

    @Override
    public List<User> findAll() {
        List<User> list = new ArrayList<>();
        String sql = "SELECT * FROM users ORDER BY id ASC";
        try (Connection conn = DatabaseManager.getInstance().getConnection();
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                list.add(mapRow(rs));
            }
        } catch (SQLException e) {
            System.err.println("[UserRepository] Error finding all users: " + e.getMessage());
        }
        return list;
    }

    public void updateStatus(int userId, AccountStatus status) {
        String sql = "UPDATE users SET status = ? WHERE id = ?";
        try (Connection conn = DatabaseManager.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, status.name());
            ps.setInt(2, userId);
            ps.executeUpdate();
        } catch (SQLException e) {
            System.err.println("[UserRepository] Error updating status: " + e.getMessage());
        }
    }

    public void updateRole(int userId, UserRole role) {
        String sql = "UPDATE users SET role = ? WHERE id = ?";
        try (Connection conn = DatabaseManager.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, role.name());
            ps.setInt(2, userId);
            ps.executeUpdate();
        } catch (SQLException e) {
            System.err.println("[UserRepository] Error updating role: " + e.getMessage());
        }
    }

    private User mapRow(ResultSet rs) throws SQLException {
        int id = rs.getInt("id");
        String accountCode = null;
        try { accountCode = rs.getString("account_code"); } catch (Exception ignored) {}
        if (accountCode == null || accountCode.isEmpty()) {
            accountCode = String.format("FY-26-%05d", id);
        }
        String name = rs.getString("name");
        String email = rs.getString("email");
        String phone = rs.getString("phone");
        String hash = rs.getString("password_hash");
        UserRole role = UserRole.valueOf(rs.getString("role"));
        AccountStatus status = AccountStatus.valueOf(rs.getString("status"));
        LocalDateTime created = LocalDateTime.parse(rs.getString("created_at").replace(' ', 'T'));

        if (role == UserRole.ADMIN) {
            return new Admin(id, accountCode, name, email, phone, hash, status, created);
        }
        return new User(id, accountCode, name, email, phone, hash, role, status, created);
    }
}
