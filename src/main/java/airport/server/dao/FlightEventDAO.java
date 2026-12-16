package airport.server.dao;

import airport.common.model.FlightEvent;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

// Доступ к таблице flight_events. Соединением управляет вызывающий код.
public class FlightEventDAO {

    public void insert(Connection c, FlightEvent e) throws SQLException {
        String sql = "INSERT INTO flight_events (flight_id, created_at, type, message, user_id) VALUES (?, ?, ?, ?, ?)";
        try (PreparedStatement st = c.prepareStatement(sql)) {
            st.setInt(1, e.getFlightId());
            st.setString(2, e.getCreatedAt());
            st.setString(3, e.getType());
            st.setString(4, e.getMessage());
            if (e.getUserId() == null) {
                st.setNull(5, Types.INTEGER);
            } else {
                st.setInt(5, e.getUserId());
            }
            st.executeUpdate();
        }
    }

    // События заданных типов, созданные не раньше since (yyyy-MM-dd'T'HH:mm), новые первыми.
    public List<FlightEvent> findRecentByTypes(Connection c, List<String> types, String since) throws SQLException {
        String marks = String.join(",", types.stream().map(t -> "?").toList());
        String sql = "SELECT * FROM flight_events WHERE created_at >= ? AND type IN (" + marks + ") "
                + "ORDER BY created_at DESC, id DESC";
        try (PreparedStatement st = c.prepareStatement(sql)) {
            st.setString(1, since);
            for (int i = 0; i < types.size(); i++) {
                st.setString(i + 2, types.get(i));
            }
            try (ResultSet rs = st.executeQuery()) {
                List<FlightEvent> events = new ArrayList<>();
                while (rs.next()) {
                    FlightEvent e = new FlightEvent();
                    e.setId(rs.getInt("id"));
                    e.setFlightId(rs.getInt("flight_id"));
                    e.setCreatedAt(rs.getString("created_at"));
                    e.setType(rs.getString("type"));
                    e.setMessage(rs.getString("message"));
                    int uid = rs.getInt("user_id");
                    e.setUserId(rs.wasNull() ? null : uid);
                    events.add(e);
                }
                return events;
            }
        }
    }
}
