package airport.server.dao;

import airport.common.model.FlightEvent;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Types;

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
}
