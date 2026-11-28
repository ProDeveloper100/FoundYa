package foundya.repository;

import foundya.db.DatabaseManager;
import foundya.model.*;

import java.sql.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class RequestRepository implements Repository<ItemRequest, Integer> {

    @Override
    public void save(ItemRequest req) {
        if (req.getId() == 0) {
            String sql = "INSERT INTO item_requests (requester_id, requester_name, requester_phone, title, description, category_id, category_name, arrangement, budget_min, budget_max, trade_item, needed_by, status, created_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
            try (Connection conn = DatabaseManager.getInstance().getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setInt(1, req.getRequesterId());
                ps.setString(2, req.getRequesterName());
                ps.setString(3, req.getRequesterPhone());
                ps.setString(4, req.getTitle());
                ps.setString(5, req.getDescription());
                ps.setInt(6, req.getCategoryId());
                ps.setString(7, req.getCategoryName());
                ps.setString(8, req.getArrangement().name());
                if (req.getBudgetMin() != null) ps.setDouble(9, req.getBudgetMin()); else ps.setNull(9, Types.REAL);
                if (req.getBudgetMax() != null) ps.setDouble(10, req.getBudgetMax()); else ps.setNull(10, Types.REAL);
                ps.setString(11, req.getTradeItem());
                ps.setString(12, req.getNeededBy() != null ? req.getNeededBy().toString() : null);
                ps.setString(13, req.getStatus().name());
                ps.setString(14, req.getCreatedAt().toString());
                ps.executeUpdate();
            } catch (SQLException e) {
                System.err.println("[RequestRepository] Insert request error: " + e.getMessage());
            }
        } else {
            String sql = "UPDATE item_requests SET title = ?, description = ?, status = ? WHERE id = ?";
            try (Connection conn = DatabaseManager.getInstance().getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, req.getTitle());
                ps.setString(2, req.getDescription());
                ps.setString(3, req.getStatus().name());
                ps.setInt(4, req.getId());
                ps.executeUpdate();
            } catch (SQLException e) {
                System.err.println("[RequestRepository] Update request error: " + e.getMessage());
            }
        }
    }

    public int createRequest(ItemRequest req) {
        String sql = "INSERT INTO item_requests (requester_id, requester_name, requester_phone, title, description, category_id, category_name, arrangement, budget_min, budget_max, trade_item, needed_by, status, created_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = DatabaseManager.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, req.getRequesterId());
            ps.setString(2, req.getRequesterName());
            ps.setString(3, req.getRequesterPhone());
            ps.setString(4, req.getTitle());
            ps.setString(5, req.getDescription());
            ps.setInt(6, req.getCategoryId());
            ps.setString(7, req.getCategoryName());
            ps.setString(8, req.getArrangement().name());
            if (req.getBudgetMin() != null) ps.setDouble(9, req.getBudgetMin()); else ps.setNull(9, Types.REAL);
            if (req.getBudgetMax() != null) ps.setDouble(10, req.getBudgetMax()); else ps.setNull(10, Types.REAL);
            ps.setString(11, req.getTradeItem());
            ps.setString(12, req.getNeededBy() != null ? req.getNeededBy().toString() : null);
            ps.setString(13, req.getStatus().name());
            ps.setString(14, req.getCreatedAt().toString());
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) return rs.getInt(1);
            }
        } catch (SQLException e) {
            System.err.println("[RequestRepository] Create request error: " + e.getMessage());
        }
        return 0;
    }

    @Override
    public ItemRequest findById(Integer id) {
        String sql = "SELECT * FROM item_requests WHERE id = ?";
        try (Connection conn = DatabaseManager.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    ItemRequest req = mapRow(rs);
                    req.setOffers(findOffersByRequest(req.getId()));
                    return req;
                }
            }
        } catch (SQLException e) {
            System.err.println("[RequestRepository] Find by ID error: " + e.getMessage());
        }
        return null;
    }

    public List<ItemRequest> findOpen() {
        return queryList("SELECT * FROM item_requests WHERE status = 'OPEN' ORDER BY created_at DESC");
    }

    public List<ItemRequest> findByRequester(int requesterId) {
        return queryList("SELECT * FROM item_requests WHERE requester_id = " + requesterId + " ORDER BY created_at DESC");
    }

    @Override
    public List<ItemRequest> findAll() {
        return queryList("SELECT * FROM item_requests ORDER BY created_at DESC");
    }

    public void updateStatus(int requestId, RequestStatus status) {
        String sql = "UPDATE item_requests SET status = ? WHERE id = ?";
        try (Connection conn = DatabaseManager.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, status.name());
            ps.setInt(2, requestId);
            ps.executeUpdate();
        } catch (SQLException e) {
            System.err.println("[RequestRepository] Update status error: " + e.getMessage());
        }
    }

    // Offers
    public int createOffer(Offer offer) {
        String sql = "INSERT INTO offers (request_id, offeror_id, offeror_name, offeror_phone, offer_type, price, trade_item, item_condition, message, status, submitted_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = DatabaseManager.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, offer.getRequestId());
            ps.setInt(2, offer.getOfferorId());
            ps.setString(3, offer.getOfferorName());
            ps.setString(4, offer.getOfferorPhone());
            ps.setString(5, offer.getOfferType().name());
            if (offer.getPrice() != null) ps.setDouble(6, offer.getPrice()); else ps.setNull(6, Types.REAL);
            ps.setString(7, offer.getTradeItem());
            ps.setString(8, offer.getItemCondition());
            ps.setString(9, offer.getMessage());
            ps.setString(10, offer.getStatus().name());
            ps.setString(11, offer.getSubmittedAt().toString());
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) {
                    int offerId = rs.getInt(1);
                    if (offer.getPhotos() != null) {
                        for (OfferImage oi : offer.getPhotos()) {
                            addOfferPhoto(offerId, oi.getFilePath());
                        }
                    }
                    return offerId;
                }
            }
        } catch (SQLException e) {
            System.err.println("[RequestRepository] Create offer error: " + e.getMessage());
        }
        return 0;
    }

    public void addOfferPhoto(int offerId, String filePath) {
        String sql = "INSERT INTO offer_images (offer_id, file_path) VALUES (?, ?)";
        try (Connection conn = DatabaseManager.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, offerId);
            ps.setString(2, filePath);
            ps.executeUpdate();
        } catch (SQLException e) {
            System.err.println("[RequestRepository] Add offer photo error: " + e.getMessage());
        }
    }

    public List<Offer> findOffersByRequest(int requestId) {
        List<Offer> list = new ArrayList<>();
        String sql = "SELECT * FROM offers WHERE request_id = ? ORDER BY submitted_at DESC";
        try (Connection conn = DatabaseManager.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, requestId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Offer o = mapOffer(rs);
                    loadOfferPhotos(conn, o);
                    list.add(o);
                }
            }
        } catch (SQLException e) {
            System.err.println("[RequestRepository] Find offers error: " + e.getMessage());
        }
        return list;
    }

    public Offer findOfferById(int offerId) {
        String sql = "SELECT * FROM offers WHERE id = ?";
        try (Connection conn = DatabaseManager.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, offerId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    Offer o = mapOffer(rs);
                    loadOfferPhotos(conn, o);
                    return o;
                }
            }
        } catch (SQLException e) {
            System.err.println("[RequestRepository] Find offer by id error: " + e.getMessage());
        }
        return null;
    }

    public void updateOfferStatus(int offerId, OfferStatus status) {
        String sql = "UPDATE offers SET status = ? WHERE id = ?";
        try (Connection conn = DatabaseManager.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, status.name());
            ps.setInt(2, offerId);
            ps.executeUpdate();
        } catch (SQLException e) {
            System.err.println("[RequestRepository] Update offer status error: " + e.getMessage());
        }
    }

    public void rejectOtherOffers(int requestId, int acceptedOfferId) {
        String sql = "UPDATE offers SET status = 'REJECTED' WHERE request_id = ? AND id != ? AND status = 'PENDING'";
        try (Connection conn = DatabaseManager.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, requestId);
            ps.setInt(2, acceptedOfferId);
            ps.executeUpdate();
        } catch (SQLException e) {
            System.err.println("[RequestRepository] Reject other offers error: " + e.getMessage());
        }
    }

    private List<ItemRequest> queryList(String sql) {
        List<ItemRequest> list = new ArrayList<>();
        try (Connection conn = DatabaseManager.getInstance().getConnection();
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                ItemRequest req = mapRow(rs);
                req.setOffers(findOffersByRequest(req.getId()));
                list.add(req);
            }
        } catch (SQLException e) {
            System.err.println("[RequestRepository] Query list error: " + e.getMessage());
        }
        return list;
    }

    private void loadOfferPhotos(Connection conn, Offer o) {
        try (PreparedStatement ps = conn.prepareStatement("SELECT * FROM offer_images WHERE offer_id = ?")) {
            ps.setInt(1, o.getId());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    o.addPhoto(new OfferImage(rs.getInt("id"), rs.getInt("offer_id"), rs.getString("file_path")));
                }
            }
        } catch (Exception ignored) {}
    }

    private ItemRequest mapRow(ResultSet rs) throws SQLException {
        int id = rs.getInt("id");
        int reqId = rs.getInt("requester_id");
        String name = rs.getString("requester_name");
        String phone = rs.getString("requester_phone");
        String title = rs.getString("title");
        String desc = rs.getString("description");
        int catId = rs.getInt("category_id");
        String catName = rs.getString("category_name");
        Arrangement arr = Arrangement.valueOf(rs.getString("arrangement"));
        Double bMin = rs.getObject("budget_min") != null ? rs.getDouble("budget_min") : null;
        Double bMax = rs.getObject("budget_max") != null ? rs.getDouble("budget_max") : null;
        String trade = rs.getString("trade_item");
        LocalDate neededBy = rs.getString("needed_by") != null ? LocalDate.parse(rs.getString("needed_by")) : null;
        RequestStatus status = RequestStatus.valueOf(rs.getString("status"));
        LocalDateTime created = LocalDateTime.parse(rs.getString("created_at").replace(' ', 'T'));

        return new ItemRequest(id, reqId, name, phone, title, desc, catId, catName, arr, bMin, bMax, trade, neededBy, status, created);
    }

    private Offer mapOffer(ResultSet rs) throws SQLException {
        int id = rs.getInt("id");
        int reqId = rs.getInt("request_id");
        int offId = rs.getInt("offeror_id");
        String offName = rs.getString("offeror_name");
        String offPhone = rs.getString("offeror_phone");
        OfferType type = OfferType.valueOf(rs.getString("offer_type"));
        Double price = rs.getObject("price") != null ? rs.getDouble("price") : null;
        String trade = rs.getString("trade_item");
        String condition = rs.getString("item_condition");
        String msg = rs.getString("message");
        OfferStatus status = OfferStatus.valueOf(rs.getString("status"));
        LocalDateTime subAt = LocalDateTime.parse(rs.getString("submitted_at").replace(' ', 'T'));

        return new Offer(id, reqId, offId, offName, offPhone, type, price, trade, condition, msg, status, subAt);
    }
}
