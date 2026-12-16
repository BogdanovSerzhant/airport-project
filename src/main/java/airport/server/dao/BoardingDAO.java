package airport.server.dao;

import airport.common.dto.CloseBoardingResult.NoShowItem;
import airport.common.dto.CloseBoardingResult.OffloadItem;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

// Запросы посадки (§6.7): смена статусов брони и рейса, списки не явившихся и снятого багажа, счётчики.
// Соединением управляет вызывающий код.
public class BoardingDAO {

    // Бронь CHECKED_IN → BOARDED; 0 строк — бронь уже в другом статусе.
    public int markBoarded(Connection c, int bookingId) throws SQLException {
        try (PreparedStatement st = c.prepareStatement(
                "UPDATE bookings SET status = 'BOARDED' WHERE id = ? AND status = 'CHECKED_IN'")) {
            st.setInt(1, bookingId);
            return st.executeUpdate();
        }
    }

    // SCHEDULED/DELAYED → BOARDING для вылета из города home; 0 строк — переход недопустим.
    public int startBoarding(Connection c, int flightId, String home) throws SQLException {
        try (PreparedStatement st = c.prepareStatement("UPDATE flights SET status = 'BOARDING' WHERE id = ? "
                + "AND departure_city = ? AND status IN ('SCHEDULED','DELAYED')")) {
            st.setInt(1, flightId);
            st.setString(2, home);
            return st.executeUpdate();
        }
    }

    // BOARDING (при allowFromScheduled также SCHEDULED/DELAYED) → DEPARTED с фактическим временем вылета.
    public int depart(Connection c, int flightId, String home, String actualDeparture, boolean allowFromScheduled)
            throws SQLException {
        String from = allowFromScheduled ? "'BOARDING','SCHEDULED','DELAYED'" : "'BOARDING'";
        try (PreparedStatement st = c.prepareStatement("UPDATE flights SET status = 'DEPARTED', "
                + "actual_departure = ? WHERE id = ? AND departure_city = ? AND status IN (" + from + ")")) {
            st.setString(1, actualDeparture);
            st.setInt(2, flightId);
            st.setString(3, home);
            return st.executeUpdate();
        }
    }

    // Зарегистрированные, но не севшие пассажиры рейса.
    public List<NoShowItem> checkedInPassengers(Connection c, int flightId) throws SQLException {
        String sql = "SELECT p.last_name, p.first_name, b.seat_number FROM bookings b "
                + "JOIN passengers p ON p.id = b.passenger_id WHERE b.flight_id = ? AND b.status = 'CHECKED_IN' "
                + "ORDER BY p.last_name, p.first_name";
        try (PreparedStatement st = c.prepareStatement(sql)) {
            st.setInt(1, flightId);
            try (ResultSet rs = st.executeQuery()) {
                List<NoShowItem> list = new ArrayList<>();
                while (rs.next()) {
                    list.add(new NoShowItem(rs.getString("last_name") + " " + rs.getString("first_name"),
                            rs.getString("seat_number")));
                }
                return list;
            }
        }
    }

    // Принятый багаж зарегистрированных, но не севших пассажиров.
    public List<OffloadItem> bagsOfCheckedIn(Connection c, int flightId) throws SQLException {
        String sql = "SELECT g.tag_number, g.weight_kg FROM baggage g JOIN bookings b ON b.id = g.booking_id "
                + "WHERE b.flight_id = ? AND b.status = 'CHECKED_IN' AND g.status = 'ACCEPTED' ORDER BY g.id";
        try (PreparedStatement st = c.prepareStatement(sql)) {
            st.setInt(1, flightId);
            try (ResultSet rs = st.executeQuery()) {
                List<OffloadItem> list = new ArrayList<>();
                while (rs.next()) {
                    list.add(new OffloadItem(rs.getString("tag_number"), rs.getDouble("weight_kg")));
                }
                return list;
            }
        }
    }

    // Багаж не севших пассажиров → OFFLOAD (вызывать до markNoShow).
    public void offloadBagsOfCheckedIn(Connection c, int flightId) throws SQLException {
        try (PreparedStatement st = c.prepareStatement("UPDATE baggage SET status = 'OFFLOAD' "
                + "WHERE status = 'ACCEPTED' AND booking_id IN "
                + "(SELECT id FROM bookings WHERE flight_id = ? AND status = 'CHECKED_IN')")) {
            st.setInt(1, flightId);
            st.executeUpdate();
        }
    }

    public void markNoShow(Connection c, int flightId) throws SQLException {
        try (PreparedStatement st = c.prepareStatement(
                "UPDATE bookings SET status = 'NO_SHOW' WHERE flight_id = ? AND status = 'CHECKED_IN'")) {
            st.setInt(1, flightId);
            st.executeUpdate();
        }
    }

    // Число броней рейса с указанным статусом.
    public int countBookings(Connection c, int flightId, String... statuses) throws SQLException {
        String marks = String.join(",", java.util.Collections.nCopies(statuses.length, "?"));
        try (PreparedStatement st = c.prepareStatement(
                "SELECT COUNT(*) FROM bookings WHERE flight_id = ? AND status IN (" + marks + ")")) {
            st.setInt(1, flightId);
            for (int i = 0; i < statuses.length; i++) {
                st.setString(i + 2, statuses[i]);
            }
            try (ResultSet rs = st.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    // {число мест, суммарный вес} принятого багажа рейса.
    public double[] acceptedBags(Connection c, int flightId) throws SQLException {
        try (PreparedStatement st = c.prepareStatement("SELECT COUNT(*), COALESCE(SUM(g.weight_kg), 0) "
                + "FROM baggage g JOIN bookings b ON b.id = g.booking_id "
                + "WHERE b.flight_id = ? AND g.status = 'ACCEPTED'")) {
            st.setInt(1, flightId);
            try (ResultSet rs = st.executeQuery()) {
                rs.next();
                return new double[]{rs.getInt(1), rs.getDouble(2)};
            }
        }
    }
}
