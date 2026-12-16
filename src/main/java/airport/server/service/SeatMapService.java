package airport.server.service;

import airport.common.dto.SeatDto;
import airport.common.dto.SeatMapDto;
import airport.common.model.AircraftType;
import airport.common.model.Flight;
import airport.server.dao.AircraftTypeDAO;
import airport.server.dao.BookingDAO;
import airport.server.dao.FlightDAO;
import airport.server.database.DatabaseConnection;
import airport.server.http.ApiException;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

// Схема салона, вместимость, проверка и автоназначение мест (§6.2).
public class SeatMapService {
    private final FlightDAO flightDAO = new FlightDAO();
    private final AircraftTypeDAO aircraftDAO = new AircraftTypeDAO();
    private final BookingDAO bookingDAO = new BookingDAO();

    // Чистая функция: все места типа ВС по рядам.
    public static List<SeatDto> buildSeats(AircraftType t) {
        List<SeatDto> seats = new ArrayList<>();
        Set<Integer> exits = parseExitRows(t.getExitRows());
        int totalRows = t.getBusinessRows() + t.getEconomyRows();
        for (int row = 1; row <= totalRows; row++) {
            boolean business = row <= t.getBusinessRows();
            String layout = business ? t.getBusinessLayout() : t.getEconomyLayout();
            String letters = layout.replace("-", "");
            for (int i = 0; i < layout.length(); i++) {
                char c = layout.charAt(i);
                if (c == '-') {
                    continue;
                }
                String position;
                if (c == letters.charAt(0) || c == letters.charAt(letters.length() - 1)) {
                    position = "WINDOW";
                } else if ((i > 0 && layout.charAt(i - 1) == '-')
                        || (i < layout.length() - 1 && layout.charAt(i + 1) == '-')) {
                    position = "AISLE";
                } else {
                    position = "MIDDLE";
                }
                seats.add(new SeatDto(row + "" + c, row, String.valueOf(c),
                        business ? "BUSINESS" : "ECONOMY", position, exits.contains(row), false));
            }
        }
        return seats;
    }

    private static Set<Integer> parseExitRows(String text) {
        Set<Integer> exits = new HashSet<>();
        if (text != null) {
            for (String part : text.split(",")) {
                if (!part.isBlank()) {
                    exits.add(Integer.parseInt(part.trim()));
                }
            }
        }
        return exits;
    }

    // Число мест класса: ряды × буквы в раскладке.
    public static int capacity(AircraftType t, String cabin) {
        if ("BUSINESS".equals(cabin)) {
            return t.getBusinessRows() * t.getBusinessLayout().replace("-", "").length();
        }
        return t.getEconomyRows() * t.getEconomyLayout().replace("-", "").length();
    }

    public SeatMapDto getSeatMap(int flightId) {
        return DatabaseConnection.read(c -> getSeatMap(c, flightId));
    }

    public SeatMapDto getSeatMap(Connection c, int flightId) throws SQLException {
        Flight flight = flightDAO.findById(c, flightId);
        if (flight == null) {
            throw new ApiException(404, "Рейс не найден");
        }
        AircraftType type = aircraftDAO.findById(c, flight.getAircraftTypeId());
        Set<String> booked = new HashSet<>(bookingDAO.getBookedSeats(c, flightId));
        List<SeatDto> seats = new ArrayList<>();
        for (SeatDto s : buildSeats(type)) {
            seats.add(booked.contains(s.number())
                    ? new SeatDto(s.number(), s.row(), s.letter(), s.cabinClass(), s.position(), s.exitRow(), true)
                    : s);
        }
        return new SeatMapDto(type.getName(), type.getBusinessLayout(), type.getEconomyLayout(), seats);
    }

    // Место существует, его класс совпадает с классом тарифа, оно свободно.
    public void validateSeat(Connection c, Flight flight, String seat, String cabin) throws SQLException {
        AircraftType type = aircraftDAO.findById(c, flight.getAircraftTypeId());
        SeatDto found = buildSeats(type).stream().filter(s -> s.number().equals(seat)).findFirst().orElse(null);
        if (found == null) {
            throw new ApiException(400, "Место " + seat + " не существует");
        }
        if (!found.cabinClass().equals(cabin)) {
            throw new ApiException(400, "Место " + seat + " — " + cabinName(found.cabinClass(), true)
                    + ", а тариф — " + cabinName(cabin, false));
        }
        if (bookingDAO.getBookedSeats(c, flight.getId()).contains(seat)) {
            throw new ApiException(409, "Место " + seat + " уже занято");
        }
    }

    // Первое свободное место класса по порядку рядов.
    public String autoAssign(Connection c, Flight flight, String cabin) throws SQLException {
        AircraftType type = aircraftDAO.findById(c, flight.getAircraftTypeId());
        Set<String> booked = new HashSet<>(bookingDAO.getBookedSeats(c, flight.getId()));
        return buildSeats(type).stream()
                .filter(s -> s.cabinClass().equals(cabin) && !booked.contains(s.number()))
                .map(SeatDto::number)
                .findFirst()
                .orElseThrow(() -> new ApiException(409, "Нет свободных мест в выбранном классе"));
    }

    private static String cabinName(String cabin, boolean seatSide) {
        if ("BUSINESS".equals(cabin)) {
            return seatSide ? "бизнес-класс" : "бизнес";
        }
        return seatSide ? "эконом-класс" : "эконом";
    }
}
