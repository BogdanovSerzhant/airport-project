package airport.server.dao;

import airport.common.Times;
import airport.common.dto.BookingView;
import airport.common.model.Booking;
import airport.common.model.Flight;
import airport.server.Config;
import airport.server.service.FlightTimes;

import java.sql.*;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// Доступ к таблице bookings. Соединением управляет вызывающий код.
public class BookingDAO {

    public int countByFlight(Connection c, int flightId) throws SQLException {
        try (PreparedStatement st = c.prepareStatement("SELECT COUNT(*) FROM bookings WHERE flight_id = ?")) {
            st.setInt(1, flightId);
            try (ResultSet rs = st.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    public int countActive(Connection c, int flightId) throws SQLException {
        try (PreparedStatement st = c.prepareStatement(
                "SELECT COUNT(*) FROM bookings WHERE flight_id = ? AND status <> 'CANCELLED'")) {
            st.setInt(1, flightId);
            try (ResultSet rs = st.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    public int countActiveByFare(Connection c, int flightId, String fareCode) throws SQLException {
        try (PreparedStatement st = c.prepareStatement(
                "SELECT COUNT(*) FROM bookings WHERE flight_id = ? AND fare_code = ? AND status <> 'CANCELLED'")) {
            st.setInt(1, flightId);
            st.setString(2, fareCode);
            try (ResultSet rs = st.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    // Место → класс тарифа брони. Активные брони с выбранным местом.
    public Map<String, String> bookedSeatCabins(Connection c, int flightId) throws SQLException {
        String sql = "SELECT b.seat_number, ft.cabin_class FROM bookings b "
                + "JOIN fare_types ft ON ft.code = b.fare_code "
                + "WHERE b.flight_id = ? AND b.status <> 'CANCELLED' AND b.seat_number IS NOT NULL";
        try (PreparedStatement st = c.prepareStatement(sql)) {
            st.setInt(1, flightId);
            try (ResultSet rs = st.executeQuery()) {
                Map<String, String> map = new HashMap<>();
                while (rs.next()) {
                    map.put(rs.getString(1), rs.getString(2));
                }
                return map;
            }
        }
    }

    // Полный возврат активных броней рейса. Возвращает {число, сумма}.
    public double[] cancelByFlight(Connection c, int flightId) throws SQLException {
        String where = " WHERE flight_id = ? AND status IN ('CONFIRMED','CHECKED_IN','BOARDED')";
        double[] result = new double[2];
        try (PreparedStatement st = c.prepareStatement(
                "SELECT COUNT(*), COALESCE(SUM(fare_price + seat_fee), 0) FROM bookings" + where)) {
            st.setInt(1, flightId);
            try (ResultSet rs = st.executeQuery()) {
                rs.next();
                result[0] = rs.getInt(1);
                result[1] = rs.getDouble(2);
            }
        }
        try (PreparedStatement st = c.prepareStatement(
                "UPDATE bookings SET status = 'CANCELLED', refund = fare_price + seat_fee, "
                        + "cancelled_by_flight = 1" + where)) {
            st.setInt(1, flightId);
            st.executeUpdate();
        }
        return result;
    }

    public int countByPassenger(Connection c, int passengerId) throws SQLException {
        try (PreparedStatement st = c.prepareStatement("SELECT COUNT(*) FROM bookings WHERE passenger_id = ?")) {
            st.setInt(1, passengerId);
            try (ResultSet rs = st.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    // Занятые места рейса (отменённые брони не учитываются).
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

    // Возвращает id новой брони.
    public int insert(Connection c, Booking b) throws SQLException {
        String sql = "INSERT INTO bookings (pnr, passenger_id, flight_id, fare_code, seat_number, fare_price, "
                + "seat_fee, status, created_at, created_by) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement st = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            st.setString(1, b.getPnr());
            st.setInt(2, b.getPassengerId());
            st.setInt(3, b.getFlightId());
            st.setString(4, b.getFareCode());
            st.setString(5, b.getSeatNumber());
            st.setDouble(6, b.getFarePrice());
            st.setDouble(7, b.getSeatFee());
            st.setString(8, b.getStatus());
            st.setString(9, b.getCreatedAt());
            if (b.getCreatedBy() == null) {
                st.setNull(10, Types.INTEGER);
            } else {
                st.setInt(10, b.getCreatedBy());
            }
            st.executeUpdate();
            try (ResultSet keys = st.getGeneratedKeys()) {
                keys.next();
                return keys.getInt(1);
            }
        }
    }

    public Booking findById(Connection c, int id) throws SQLException {
        return findOne(c, "SELECT * FROM bookings WHERE id = ?", String.valueOf(id));
    }

    public Booking findByPnr(Connection c, String pnr) throws SQLException {
        return findOne(c, "SELECT * FROM bookings WHERE pnr = ?", pnr);
    }

    private Booking findOne(Connection c, String sql, String param) throws SQLException {
        try (PreparedStatement st = c.prepareStatement(sql)) {
            st.setString(1, param);
            try (ResultSet rs = st.executeQuery()) {
                return rs.next() ? mapBooking(rs) : null;
            }
        }
    }

    public void updateSeat(Connection c, int id, String seat, double seatFee) throws SQLException {
        try (PreparedStatement st = c.prepareStatement("UPDATE bookings SET seat_number = ?, seat_fee = ? WHERE id = ?")) {
            st.setString(1, seat);
            st.setDouble(2, seatFee);
            st.setInt(3, id);
            st.executeUpdate();
        }
    }

    public void updateStatus(Connection c, int id, String status, Double refund) throws SQLException {
        try (PreparedStatement st = c.prepareStatement("UPDATE bookings SET status = ?, refund = ? WHERE id = ?")) {
            st.setString(1, status);
            if (refund == null) {
                st.setNull(2, Types.REAL);
            } else {
                st.setDouble(2, refund);
            }
            st.setInt(3, id);
            st.executeUpdate();
        }
    }

    private static final String VIEW_SQL = "SELECT b.id, b.pnr, b.passenger_id, p.first_name, p.last_name, "
            + "p.passport_number, b.flight_id, f.flight_number, f.departure_city, f.arrival_city, "
            + "f.departure_time, f.estimated_departure, f.arrival_time, f.status AS flight_status, "
            + "b.fare_code, ft.name AS fare_name, ft.cabin_class, b.seat_number, b.fare_price, b.seat_fee, "
            + "b.status, b.refund FROM bookings b JOIN passengers p ON p.id = b.passenger_id "
            + "JOIN flights f ON f.id = b.flight_id JOIN fare_types ft ON ft.code = b.fare_code ";

    public BookingView viewById(Connection c, int id) throws SQLException {
        List<BookingView> list = views(c, "WHERE b.id = ?", id);
        return list.isEmpty() ? null : list.get(0);
    }

    // Поиск агента: PNR, фамилия (по началу) или номер паспорта.
    public List<BookingView> findView(Connection c, String query) throws SQLException {
        return views(c, "WHERE b.pnr = ? OR p.last_name LIKE ? OR p.passport_number = ? "
                + "ORDER BY f.departure_time DESC LIMIT 100", query.toUpperCase(), query + "%", query);
    }

    public List<BookingView> myViews(Connection c, int passengerId) throws SQLException {
        return views(c, "WHERE b.passenger_id = ? ORDER BY f.departure_time DESC", passengerId);
    }

    private List<BookingView> views(Connection c, String tail, Object... params) throws SQLException {
        try (PreparedStatement st = c.prepareStatement(VIEW_SQL + tail)) {
            for (int i = 0; i < params.length; i++) {
                st.setObject(i + 1, params[i]);
            }
            try (ResultSet rs = st.executeQuery()) {
                List<BookingView> list = new ArrayList<>();
                while (rs.next()) {
                    list.add(mapView(rs));
                }
                return list;
            }
        }
    }

    private static BookingView mapView(ResultSet rs) throws SQLException {
        Flight f = new Flight();
        f.setDepartureTime(rs.getString("departure_time"));
        f.setEstimatedDeparture(rs.getString("estimated_departure"));
        f.setArrivalTime(rs.getString("arrival_time"));
        String from = rs.getString("departure_city");
        boolean home = Config.HOME_CITY.equals(from);
        double farePrice = rs.getDouble("fare_price");
        double seatFee = rs.getDouble("seat_fee");
        String status = rs.getString("status");
        return new BookingView(rs.getInt("id"), rs.getString("pnr"), rs.getInt("passenger_id"),
                rs.getString("last_name") + " " + rs.getString("first_name"), rs.getString("passport_number"),
                rs.getInt("flight_id"), rs.getString("flight_number"), from, rs.getString("arrival_city"),
                Times.format(FlightTimes.effectiveDeparture(f)), Times.format(FlightTimes.effectiveArrival(f)),
                rs.getString("flight_status"), rs.getString("fare_code"), rs.getString("fare_name"),
                rs.getString("cabin_class"), rs.getString("seat_number"), farePrice, seatFee, farePrice + seatFee,
                status, Rows.getDouble(rs, "refund"), null, home && "CONFIRMED".equals(status),
                home ? null : "Регистрация — в аэропорту вылета");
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
