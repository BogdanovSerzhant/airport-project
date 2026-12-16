package airport.server.service;

import airport.common.Times;
import airport.common.model.FlightEvent;
import airport.server.dao.FlightEventDAO;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;

// Хронология рейса (§6.11). Вызывается внутри транзакций других сервисов.
public class FlightEventService {
    private static final FlightEventDAO DAO = new FlightEventDAO();

    // userId = null означает «система».
    public static void log(Connection c, int flightId, String type, String message, Integer userId)
            throws SQLException {
        FlightEvent e = new FlightEvent();
        e.setFlightId(flightId);
        e.setCreatedAt(Times.format(LocalDateTime.now()));
        e.setType(type);
        e.setMessage(message);
        e.setUserId(userId);
        DAO.insert(c, e);
    }
}
