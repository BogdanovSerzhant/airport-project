package airport.server.dao;

import airport.common.model.Bag;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

// Доступ к таблице baggage. Соединением управляет вызывающий код.
public class BagDAO {

    public void offloadByFlight(Connection c, int flightId) throws SQLException {
        String sql = "UPDATE baggage SET status = 'OFFLOAD' WHERE booking_id IN "
                + "(SELECT id FROM bookings WHERE flight_id = ?)";
        try (PreparedStatement st = c.prepareStatement(sql)) {
            st.setInt(1, flightId);
            st.executeUpdate();
        }
    }

    // Вставляет место и присваивает бирку BAG-000123 по его id.
    public int insert(Connection c, Bag bag) throws SQLException {
        String sql = "INSERT INTO baggage (booking_id, weight_kg, fee, status, accepted_at, agent_id) "
                + "VALUES (?, ?, ?, ?, ?, ?)";
        int id;
        try (PreparedStatement st = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            st.setInt(1, bag.getBookingId());
            st.setDouble(2, bag.getWeightKg());
            st.setDouble(3, bag.getFee());
            st.setString(4, bag.getStatus());
            st.setString(5, bag.getAcceptedAt());
            Rows.setInteger(st, 6, bag.getAgentId());
            st.executeUpdate();
            try (ResultSet keys = st.getGeneratedKeys()) {
                keys.next();
                id = keys.getInt(1);
            }
        }
        try (PreparedStatement st = c.prepareStatement("UPDATE baggage SET tag_number = printf('BAG-%06d', id) "
                + "WHERE id = ?")) {
            st.setInt(1, id);
            st.executeUpdate();
        }
        return id;
    }

    public Bag findById(Connection c, int id) throws SQLException {
        try (PreparedStatement st = c.prepareStatement("SELECT * FROM baggage WHERE id = ?")) {
            st.setInt(1, id);
            try (ResultSet rs = st.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        }
    }

    public List<Bag> findByBooking(Connection c, int bookingId) throws SQLException {
        try (PreparedStatement st = c.prepareStatement("SELECT * FROM baggage WHERE booking_id = ? ORDER BY id")) {
            st.setInt(1, bookingId);
            try (ResultSet rs = st.executeQuery()) {
                List<Bag> bags = new ArrayList<>();
                while (rs.next()) {
                    bags.add(map(rs));
                }
                return bags;
            }
        }
    }

    // Принятые места брони (OFFLOAD — снятые с рейса — не считаются).
    public int countAccepted(Connection c, int bookingId) throws SQLException {
        try (PreparedStatement st = c.prepareStatement(
                "SELECT COUNT(*) FROM baggage WHERE booking_id = ? AND status = 'ACCEPTED'")) {
            st.setInt(1, bookingId);
            try (ResultSet rs = st.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    public void delete(Connection c, int id) throws SQLException {
        try (PreparedStatement st = c.prepareStatement("DELETE FROM baggage WHERE id = ?")) {
            st.setInt(1, id);
            st.executeUpdate();
        }
    }

    private static Bag map(ResultSet rs) throws SQLException {
        Bag b = new Bag();
        b.setId(rs.getInt("id"));
        b.setBookingId(rs.getInt("booking_id"));
        b.setTagNumber(rs.getString("tag_number"));
        b.setWeightKg(rs.getDouble("weight_kg"));
        b.setFee(rs.getDouble("fee"));
        b.setStatus(rs.getString("status"));
        b.setAcceptedAt(rs.getString("accepted_at"));
        b.setAgentId(Rows.getInteger(rs, "agent_id"));
        return b;
    }
}
