package airport.server.database;

import airport.common.model.AircraftType;
import airport.common.model.FareType;
import airport.common.model.Passenger;
import airport.server.dao.AircraftTypeDAO;
import airport.server.dao.FareDAO;
import airport.server.dao.PassengerDAO;
import airport.server.dao.UserDAO;
import airport.server.service.AuthService;

// Начальные данные: пользователи, типы ВС и тарифы (рейсы и брони добавляются в Task 19).
public final class SeedData {
    private SeedData() {
    }

    public static void ensureDemoData() {
        UserDAO userDAO = new UserDAO();
        AuthService auth = new AuthService();
        DatabaseConnection.inTransaction(c -> {
            if (!userDAO.list(c, "").isEmpty()) {
                return null;
            }
            userDAO.insert(c, auth.newUser("admin", "admin123", "ADMIN", null));
            userDAO.insert(c, auth.newUser("agent", "agent1234", "AGENT", null));
            Passenger ivan = new Passenger();
            ivan.setFirstName("Иван");
            ivan.setLastName("Иванов");
            ivan.setPassportNumber("MP1234567");
            int ivanId = new PassengerDAO().insert(c, ivan);
            userDAO.insert(c, auth.newUser("ivanov", "pass1234", "PASSENGER", ivanId));

            AircraftTypeDAO aircraft = new AircraftTypeDAO();
            aircraft.insert(c, aircraftType("B738", "Boeing 737-800", 3, "AC-DF", 26, "ABC-DEF", "14,15", 4));
            aircraft.insert(c, aircraftType("E195", "Embraer 195", 2, "AC-DF", 24, "AC-DF", "10", 2));

            FareDAO fares = new FareDAO();
            fares.insertFareType(c, fareType("ECO_LIGHT", "Эконом Лайт", "ECONOMY", 0, 23, 10, false, false));
            fares.insertFareType(c, fareType("ECO_STANDARD", "Эконом Стандарт", "ECONOMY", 1, 23, 10, true, true));
            fares.insertFareType(c, fareType("BUSINESS", "Бизнес", "BUSINESS", 2, 32, 20, true, true));
            return null;
        });
    }

    private static AircraftType aircraftType(String code, String name, int businessRows, String businessLayout,
                                             int economyRows, String economyLayout, String exitRows, int desks) {
        AircraftType t = new AircraftType();
        t.setCode(code);
        t.setName(name);
        t.setBusinessRows(businessRows);
        t.setBusinessLayout(businessLayout);
        t.setEconomyRows(economyRows);
        t.setEconomyLayout(economyLayout);
        t.setExitRows(exitRows);
        t.setCheckinDesks(desks);
        return t;
    }

    private static FareType fareType(String code, String name, String cabin, int bags, int bagKg, int carryOnKg,
                                     boolean freeSeat, boolean refundable) {
        FareType f = new FareType();
        f.setCode(code);
        f.setName(name);
        f.setCabinClass(cabin);
        f.setCheckedBags(bags);
        f.setBagMaxKg(bagKg);
        f.setCarryOnKg(carryOnKg);
        f.setFreeSeatChoice(freeSeat);
        f.setRefundable(refundable);
        return f;
    }
}
