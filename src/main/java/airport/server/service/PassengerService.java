package airport.server.service;

import airport.common.dto.PassengerRequest;
import airport.common.model.Passenger;
import airport.server.dao.PassengerDAO;
import airport.server.database.DatabaseConnection;
import airport.server.http.ApiException;

import java.util.List;

// Пассажиры: поиск, создание, редактирование (правила §6.15 добавляются отдельно).
public class PassengerService {
    private final PassengerDAO passengerDAO = new PassengerDAO();

    public List<Passenger> search(String query) {
        String q = query == null ? "" : query.trim();
        return DatabaseConnection.read(c -> passengerDAO.search(c, q));
    }

    public Passenger create(PassengerRequest req) {
        Passenger p = fromRequest(req);
        return DatabaseConnection.inTransaction(c -> {
            checkPassportFree(c, p.getPassportNumber(), 0);
            p.setId(passengerDAO.insert(c, p));
            return p;
        });
    }

    public Passenger update(int id, PassengerRequest req) {
        Passenger p = fromRequest(req);
        return DatabaseConnection.inTransaction(c -> {
            if (passengerDAO.findById(c, id) == null) {
                throw new ApiException(404, "Пассажир не найден");
            }
            checkPassportFree(c, p.getPassportNumber(), id);
            p.setId(id);
            passengerDAO.update(c, p);
            return p;
        });
    }

    private void checkPassportFree(java.sql.Connection c, String passport, int selfId) throws java.sql.SQLException {
        Passenger other = passengerDAO.findByPassport(c, passport);
        if (other != null && other.getId() != selfId) {
            throw new ApiException(409, "Пассажир с таким паспортом уже есть");
        }
    }

    private static Passenger fromRequest(PassengerRequest req) {
        if (blank(req.firstName())) {
            throw new ApiException(400, "Укажите имя");
        }
        if (blank(req.lastName())) {
            throw new ApiException(400, "Укажите фамилию");
        }
        if (blank(req.passportNumber())) {
            throw new ApiException(400, "Укажите номер паспорта");
        }
        Passenger p = new Passenger();
        p.setFirstName(req.firstName().trim());
        p.setLastName(req.lastName().trim());
        p.setPassportNumber(req.passportNumber().trim());
        p.setPhone(blank(req.phone()) ? null : req.phone().trim());
        p.setEmail(blank(req.email()) ? null : req.email().trim());
        return p;
    }

    private static boolean blank(String s) {
        return s == null || s.isBlank();
    }
}
