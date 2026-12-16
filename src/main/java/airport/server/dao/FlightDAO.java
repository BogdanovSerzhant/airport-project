package airport.server.dao;

import airport.common.model.Flight;

import java.sql.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

// Доступ к таблице flights. Соединением управляет вызывающий код.
public class FlightDAO {

    private static final String COLUMNS = """
            flight_number = ?, airline = ?, departure_city = ?, arrival_city = ?,
            departure_airport = ?, arrival_airport = ?, departure_time = ?, arrival_time = ?,
            estimated_departure = ?, status = ?, delay_reason = ?, actual_departure = ?,
            actual_arrival = ?, gate = ?, desk_from = ?, desk_to = ?, baggage_belt = ?,
            aircraft_type_id = ?
            """;

    public Flight findById(Connection c, int id) throws SQLException {
        try (PreparedStatement st = c.prepareStatement("SELECT * FROM flights WHERE id = ?")) {
            st.setInt(1, id);
            try (ResultSet rs = st.executeQuery()) {
                return rs.next() ? mapFlight(rs) : null;
            }
        }
    }

    // Возвращает id нового рейса.
    public int insert(Connection c, Flight f) throws SQLException {
        String sql = "INSERT INTO flights (flight_number, airline, departure_city, arrival_city, "
                + "departure_airport, arrival_airport, departure_time, arrival_time, "
                + "estimated_departure, status, delay_reason, actual_departure, actual_arrival, "
                + "gate, desk_from, desk_to, baggage_belt, aircraft_type_id) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement st = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            fill(st, f);
            st.executeUpdate();
            try (ResultSet keys = st.getGeneratedKeys()) {
                keys.next();
                return keys.getInt(1);
            }
        }
    }

    public void update(Connection c, Flight f) throws SQLException {
        try (PreparedStatement st = c.prepareStatement("UPDATE flights SET " + COLUMNS + " WHERE id = ?")) {
            fill(st, f);
            st.setInt(19, f.getId());
            st.executeUpdate();
        }
    }

    // 0 строк — статус уже сменился, переход недопустим.
    public int markDelayed(Connection c, int id, String estimatedDeparture, String reason) throws SQLException {
        String sql = "UPDATE flights SET status = 'DELAYED', estimated_departure = ?, delay_reason = ? "
                + "WHERE id = ? AND status IN ('SCHEDULED','DELAYED')";
        try (PreparedStatement st = c.prepareStatement(sql)) {
            st.setString(1, estimatedDeparture);
            st.setString(2, reason);
            st.setInt(3, id);
            return st.executeUpdate();
        }
    }

    public int markCancelled(Connection c, int id) throws SQLException {
        String sql = "UPDATE flights SET status = 'CANCELLED', gate = NULL, desk_from = NULL, "
                + "desk_to = NULL, baggage_belt = NULL WHERE id = ? AND status IN ('SCHEDULED','DELAYED','BOARDING')";
        try (PreparedStatement st = c.prepareStatement(sql)) {
            st.setInt(1, id);
            return st.executeUpdate();
        }
    }

    public int markArrived(Connection c, int id, String actualArrival) throws SQLException {
        String sql = "UPDATE flights SET status = 'ARRIVED', actual_arrival = ? "
                + "WHERE id = ? AND status IN ('SCHEDULED','DELAYED','DEPARTED')";
        try (PreparedStatement st = c.prepareStatement(sql)) {
            st.setString(1, actualArrival);
            st.setInt(2, id);
            return st.executeUpdate();
        }
    }

    public void delete(Connection c, int id) throws SQLException {
        try (PreparedStatement st = c.prepareStatement("DELETE FROM flights WHERE id = ?")) {
            st.setInt(1, id);
            st.executeUpdate();
        }
    }

    // Рейсы с плановым вылетом в интервале дат [from, to] включительно.
    public List<Flight> findByDateRange(Connection c, LocalDate from, LocalDate to) throws SQLException {
        String sql = "SELECT * FROM flights WHERE departure_time >= ? AND departure_time < ? "
                + "ORDER BY departure_time";
        try (PreparedStatement st = c.prepareStatement(sql)) {
            st.setString(1, from + "T00:00");
            st.setString(2, to.plusDays(1) + "T00:00");
            try (ResultSet rs = st.executeQuery()) {
                List<Flight> flights = new ArrayList<>();
                while (rs.next()) {
                    flights.add(mapFlight(rs));
                }
                return flights;
            }
        }
    }

    static Flight mapFlight(ResultSet rs) throws SQLException {
        Flight f = new Flight();
        f.setId(rs.getInt("id"));
        f.setFlightNumber(rs.getString("flight_number"));
        f.setAirline(rs.getString("airline"));
        f.setDepartureCity(rs.getString("departure_city"));
        f.setArrivalCity(rs.getString("arrival_city"));
        f.setDepartureAirport(rs.getString("departure_airport"));
        f.setArrivalAirport(rs.getString("arrival_airport"));
        f.setDepartureTime(rs.getString("departure_time"));
        f.setArrivalTime(rs.getString("arrival_time"));
        f.setEstimatedDeparture(rs.getString("estimated_departure"));
        f.setStatus(rs.getString("status"));
        f.setDelayReason(rs.getString("delay_reason"));
        f.setActualDeparture(rs.getString("actual_departure"));
        f.setActualArrival(rs.getString("actual_arrival"));
        f.setGate(rs.getString("gate"));
        f.setDeskFrom(Rows.getInteger(rs, "desk_from"));
        f.setDeskTo(Rows.getInteger(rs, "desk_to"));
        f.setBaggageBelt(Rows.getInteger(rs, "baggage_belt"));
        f.setAircraftTypeId(rs.getInt("aircraft_type_id"));
        return f;
    }

    private static void fill(PreparedStatement st, Flight f) throws SQLException {
        st.setString(1, f.getFlightNumber());
        st.setString(2, f.getAirline());
        st.setString(3, f.getDepartureCity());
        st.setString(4, f.getArrivalCity());
        st.setString(5, f.getDepartureAirport());
        st.setString(6, f.getArrivalAirport());
        st.setString(7, f.getDepartureTime());
        st.setString(8, f.getArrivalTime());
        st.setString(9, f.getEstimatedDeparture());
        st.setString(10, f.getStatus());
        st.setString(11, f.getDelayReason());
        st.setString(12, f.getActualDeparture());
        st.setString(13, f.getActualArrival());
        st.setString(14, f.getGate());
        Rows.setInteger(st, 15, f.getDeskFrom());
        Rows.setInteger(st, 16, f.getDeskTo());
        Rows.setInteger(st, 17, f.getBaggageBelt());
        st.setInt(18, f.getAircraftTypeId());
    }
}
