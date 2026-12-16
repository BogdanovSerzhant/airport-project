package airport.server.service;

import airport.common.dto.DayPrice;
import airport.common.dto.FareView;
import airport.common.dto.FlightDetails;
import airport.common.dto.FlightSearchResult;
import airport.common.dto.SearchResponse;
import airport.common.model.AircraftType;
import airport.common.model.Flight;
import airport.common.model.FlightFare;
import airport.server.Config;
import airport.server.dao.AircraftTypeDAO;
import airport.server.dao.BookingDAO;
import airport.server.dao.FareDAO;
import airport.server.dao.FlightDAO;
import airport.server.database.DatabaseConnection;
import airport.server.http.ApiException;
import airport.common.Times;
import airport.common.model.FareType;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeSet;

// Поиск рейсов, календарь цен, города и карточка рейса (§6.3).
public class SearchService {
    private final FlightDAO flightDAO = new FlightDAO();
    private final AircraftTypeDAO aircraftDAO = new AircraftTypeDAO();
    private final BookingDAO bookingDAO = new BookingDAO();
    private final FareDAO fareDAO = new FareDAO();

    // Отсортированные города, встречающиеся как пункт вылета или прилёта.
    public List<String> cities() {
        return DatabaseConnection.read(c -> {
            TreeSet<String> cities = new TreeSet<>();
            String sql = "SELECT departure_city FROM flights UNION SELECT arrival_city FROM flights";
            try (PreparedStatement st = c.prepareStatement(sql); ResultSet rs = st.executeQuery()) {
                while (rs.next()) {
                    cities.add(rs.getString(1));
                }
            }
            return new ArrayList<>(cities);
        });
    }

    public FlightDetails details(int flightId) {
        return DatabaseConnection.read(c -> {
            Flight flight = flightDAO.findById(c, flightId);
            if (flight == null) {
                throw new ApiException(404, "Рейс не найден");
            }
            AircraftType type = aircraftDAO.findById(c, flight.getAircraftTypeId());
            Map<String, FareType> types = new HashMap<>();
            for (FareType t : fareDAO.fareTypes(c)) {
                types.put(t.getCode(), t);
            }
            List<FareView> fares = new ArrayList<>();
            for (FlightFare ff : fareDAO.flightFares(c, flightId)) {
                FareType t = types.get(ff.getFareCode());
                fares.add(new FareView(t.getCode(), t.getName(), t.getCabinClass(), t.getCheckedBags(),
                        t.getBagMaxKg(), t.getCarryOnKg(), t.isFreeSeatChoice(), t.isRefundable(), ff.getPrice()));
            }
            return new FlightDetails(flight, type.getName(), fares);
        });
    }

    private record Candidate(String day, FlightSearchResult result) {
    }

    // to / cabin / timeFrom / timeTo могут быть null; cabin: ECONOMY | BUSINESS.
    public SearchResponse search(String from, String to, LocalDate date, int flex, String cabin,
                                 String timeFrom, String timeTo) {
        LocalTime tFrom = null;
        LocalTime tTo = null;
        if (timeFrom != null || timeTo != null) {
            if (timeFrom == null || timeTo == null) {
                throw new ApiException(400, "Укажите время \"с\" и \"до\" вместе");
            }
            tFrom = Times.parseClock(timeFrom);
            tTo = "24:00".equals(timeTo.trim()) ? LocalTime.MAX : Times.parseClock(timeTo);
            if (!tFrom.isBefore(tTo)) {
                throw new ApiException(400, "Время \"с\" должно быть раньше \"до\"");
            }
        }
        final LocalTime filterFrom = tFrom;
        final LocalTime filterTo = tTo;
        LocalDateTime now = LocalDateTime.now();

        return DatabaseConnection.read(c -> {
            List<Candidate> found = new ArrayList<>();
            for (Flight f : flightDAO.findByDateRange(c, date.minusDays(flex), date.plusDays(flex))) {
                if (!f.getDepartureCity().equals(from) || (to != null && !f.getArrivalCity().equals(to))
                        || !("SCHEDULED".equals(f.getStatus()) || "DELAYED".equals(f.getStatus()))) {
                    continue;
                }
                if (Duration.between(now, FlightTimes.effectiveDeparture(f)).compareTo(Config.BOOKING_CLOSE) < 0) {
                    continue;
                }
                FlightSearchResult r = toResult(c, f);
                boolean hasSeats = cabin == null ? r.freeEconomy() > 0 || r.freeBusiness() > 0
                        : "BUSINESS".equals(cabin) ? r.freeBusiness() > 0 : r.freeEconomy() > 0;
                if (hasSeats) {
                    found.add(new Candidate(f.getDepartureTime().substring(0, 10), r));
                }
            }
            found.sort(Comparator.comparing(cd -> cd.result().departureTime()));

            List<FlightSearchResult> onDate = found.stream()
                    .filter(cd -> cd.day().equals(date.toString())).map(Candidate::result).toList();
            List<DayPrice> calendar = null;
            if (flex > 0) {
                calendar = new ArrayList<>();
                for (int i = -flex; i <= flex; i++) {
                    LocalDate d = date.plusDays(i);
                    Double min = d.isBefore(LocalDate.now()) ? null : found.stream()
                            .filter(cd -> cd.day().equals(d.toString()))
                            .map(cd -> minPrice(cd.result(), cabin))
                            .filter(Objects::nonNull)
                            .min(Double::compare).orElse(null);
                    calendar.add(new DayPrice(d.toString(), min));
                }
            }
            if (filterFrom == null) {
                return new SearchResponse(onDate, calendar, null, null);
            }
            List<FlightSearchResult> inWindow = onDate.stream().filter(r -> {
                LocalTime t = Times.parse(r.departureTime()).toLocalTime();
                return !t.isBefore(filterFrom) && t.isBefore(filterTo);
            }).toList();
            FlightSearchResult before = null;
            FlightSearchResult after = null;
            if (inWindow.isEmpty() && !onDate.isEmpty()) {
                for (FlightSearchResult r : onDate) {
                    LocalTime t = Times.parse(r.departureTime()).toLocalTime();
                    if (t.isBefore(filterFrom)) {
                        before = r;
                    } else if (!t.isBefore(filterTo) && after == null) {
                        after = r;
                    }
                }
            }
            return new SearchResponse(inWindow, calendar, before, after);
        });
    }

    // Минимальная цена по классу; без класса — по обоим.
    private static Double minPrice(FlightSearchResult r, String cabin) {
        if ("BUSINESS".equals(cabin)) {
            return r.minPriceBusiness();
        }
        if ("ECONOMY".equals(cabin)) {
            return r.minPriceEconomy();
        }
        if (r.minPriceEconomy() == null) {
            return r.minPriceBusiness();
        }
        return r.minPriceBusiness() == null ? r.minPriceEconomy()
                : Math.min(r.minPriceEconomy(), r.minPriceBusiness());
    }

    private FlightSearchResult toResult(Connection c, Flight f) throws SQLException {
        AircraftType type = aircraftDAO.findById(c, f.getAircraftTypeId());
        Map<String, Integer> active = bookingDAO.countActiveByClass(c, f.getId());
        int freeEconomy = SeatMapService.capacity(type, "ECONOMY") - active.getOrDefault("ECONOMY", 0);
        int freeBusiness = SeatMapService.capacity(type, "BUSINESS") - active.getOrDefault("BUSINESS", 0);
        Map<String, String> cabinByFare = new HashMap<>();
        for (FareType t : fareDAO.fareTypes(c)) {
            cabinByFare.put(t.getCode(), t.getCabinClass());
        }
        Double minEconomy = null;
        Double minBusiness = null;
        for (FlightFare ff : fareDAO.flightFares(c, f.getId())) {
            String cabin = cabinByFare.get(ff.getFareCode());
            if ("BUSINESS".equals(cabin)) {
                minBusiness = minBusiness == null ? ff.getPrice() : Math.min(minBusiness, ff.getPrice());
            } else {
                minEconomy = minEconomy == null ? ff.getPrice() : Math.min(minEconomy, ff.getPrice());
            }
        }
        LocalDateTime departure = FlightTimes.effectiveDeparture(f);
        LocalDateTime arrival = FlightTimes.effectiveArrival(f);
        return new FlightSearchResult(f.getId(), f.getFlightNumber(), f.getAirline(), f.getDepartureCity(),
                f.getArrivalCity(), Times.format(departure), Times.format(arrival),
                (int) Duration.between(departure, arrival).toMinutes(), f.getStatus(),
                Math.max(freeEconomy, 0), Math.max(freeBusiness, 0), minEconomy, minBusiness);
    }
}
