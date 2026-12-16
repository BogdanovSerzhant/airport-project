package airport.server.service;

import airport.common.model.Flight;
import airport.server.dao.FareDAO;
import airport.server.dao.FlightDAO;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Map;

// Операции диспетчера над рейсами (§6.8). Пока только создание.
public class FlightOpsService {
    private final FlightDAO flights = new FlightDAO();
    private final FareDAO fares = new FareDAO();
    private final ResourceService resources = new ResourceService();

    // Вставляет рейс и цены тарифов, назначает гейт/стойки, пишет событие CREATED. Возвращает id рейса.
    public int create(Connection c, Flight f, Map<String, Double> prices, Integer userId) throws SQLException {
        if (f.getStatus() == null) {
            f.setStatus("SCHEDULED");
        }
        int id = flights.insert(c, f);
        f.setId(id);
        for (Map.Entry<String, Double> p : prices.entrySet()) {
            fares.upsertFlightFare(c, id, p.getKey(), p.getValue());
        }
        resources.assignOnCreate(c, f, userId);
        FlightEventService.log(c, id, "CREATED", "Рейс создан", userId);
        return id;
    }
}
