package airport.server.dao;

import airport.common.model.Booking;

import java.sql.*;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// Доступ к таблице bookings. Соединением управляет вызывающий код.
// insert/findById/findByPnr/updateStatus добавляются в Task 11.
public class BookingDAO {

    // Занятые места рейса (отменённые брони не учитываются).
    public int countByPassenger(Connection c, int passengerId) throws SQLException {
        try (PreparedStatement st = c.prepareStatement("SELECT COUNT(*) FROM bookings WHERE passenger_id = ?")) {
            st.setInt(1, passengerId);
            try (ResultSet rs = st.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    public List<String> getBookedSeats(Connection c, int flightId) throws SQLException {
        String sql = "SELECT seat_number FROM bookings WHERE flight_id = ? "
                + "AND status <> 'CANCELLED' AND seat_number IS NOT NULL";
        try (PreparedStatement st = c.prepareStatement(sql)) {
            st.setInt(1, flightId);
            try (ResultSet rs = st.executeQuery()) {
                List<String> seats = new ArrayList<>();
                while (rs.next()) {
                    seats.add(rs.getString("seat_number"));
                }
                return seats;
            }
        }
    }

    // Число активных броней по классам (в том числе без места): ключи ECONOMY / BUSINESS.
    public Map<String, Integer> countActiveByClass(Connection c, int flightId) throws SQLException {
        String sql = "SELECT ft.cabin_class, COUNT(*) FROM bookings b JOIN fare_types ft ON ft.code = b.fare_code "
                + "WHERE b.flight_id = ? AND b.status <> 'CANCELLED' GROUP BY ft.cabin_class";
        try (PreparedStatement st = c.prepareStatement(sql)) {
            st.setInt(1, flightId);
            try (ResultSet rs = st.executeQuery()) {
                Map<String, Integer> counts = new HashMap<>();
                while (rs.next()) {
                    counts.put(rs.getString(1), rs.getInt(2));
                }
                return counts;
            }
        }
    }

    static Booking mapBooking(ResultSet rs) throws SQLException {
        Booking b = new Booking();
        b.setId(rs.getInt("id"));
        b.setPnr(rs.getString("pnr"));
        b.setPassengerId(rs.getInt("passenger_id"));
        b.setFlightId(rs.getInt("flight_id"));
        b.setFareCode(rs.getString("fare_code"));
        b.setSeatNumber(rs.getString("seat_number"));
        b.setFarePrice(rs.getDouble("fare_price"));
        b.setSeatFee(rs.getDouble("seat_fee"));
        b.setRefund(Rows.getDouble(rs, "refund"));
        b.setCancelledByFlight(rs.getInt("cancelled_by_flight") == 1);
        b.setStatus(rs.getString("status"));
        b.setCreatedAt(rs.getString("created_at"));
        b.setCreatedBy(Rows.getInteger(rs, "created_by"));
        return b;
    }
}
