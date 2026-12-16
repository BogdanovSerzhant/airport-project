package airport.server.http;

import airport.common.Times;
import airport.common.dto.AddBagRequest;
import airport.common.dto.ArriveRequest;
import airport.common.dto.CheckInRequest;
import airport.common.dto.CreateBookingRequest;
import airport.common.dto.DelayRequest;
import airport.common.dto.FlightForm;
import airport.common.dto.LoginRequest;
import airport.common.dto.PassengerRequest;
import airport.common.dto.RegisterRequest;
import airport.common.dto.ResourcesRequest;
import airport.common.dto.ScanRequest;
import airport.common.dto.SeatChangeRequest;
import airport.server.service.AuthService;
import airport.server.service.BaggageService;
import airport.server.service.BoardService;
import airport.server.service.BoardingService;
import airport.server.service.BookingService;
import airport.server.service.CheckInService;
import airport.server.service.FlightOpsService;
import airport.server.service.PassengerService;
import airport.server.service.SearchService;
import airport.server.service.SeatMapService;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.Map;

public final class Routes {
    private Routes() {
    }

    public static Router build() {
        AuthService auth = new AuthService();
        Request.sessionLookup = auth::session;

        Router router = new Router();
        router.add("POST", "/api/auth/login", r -> {
            LoginRequest req = r.body(LoginRequest.class);
            return auth.login(req.username(), req.password());
        });
        router.add("POST", "/api/auth/register", r -> auth.register(r.body(RegisterRequest.class)));
        router.add("POST", "/api/auth/logout", r -> {
            r.user();
            auth.logout(r.token());
            return Map.of();
        });

        BoardService board = new BoardService();
        router.add("GET", "/api/board", r -> {
            String type = r.query("type");
            if (!"DEPARTURES".equals(type) && !"ARRIVALS".equals(type)) {
                throw new ApiException(400, "Тип табло: DEPARTURES или ARRIVALS");
            }
            LocalDate date;
            try {
                String d = r.query("date");
                date = d == null || d.isBlank() ? LocalDate.now() : LocalDate.parse(d);
            } catch (DateTimeParseException e) {
                throw new ApiException(400, "Дата должна быть в формате гггг-мм-дд");
            }
            return board.board(type, date);
        });
        router.add("GET", "/api/board/live", r -> board.live(LocalDateTime.now()));

        SearchService search = new SearchService();
        SeatMapService seatMap = new SeatMapService();
        router.add("GET", "/api/cities", r -> search.cities());
        router.add("GET", "/api/flights/search", r -> {
            String from = r.query("from");
            String dateText = r.query("date");
            if (from == null || from.isBlank()) {
                throw new ApiException(400, "Укажите город вылета");
            }
            if (dateText == null || dateText.isBlank()) {
                throw new ApiException(400, "Укажите дату вылета");
            }
            LocalDate date;
            try {
                date = LocalDate.parse(dateText);
            } catch (DateTimeParseException e) {
                throw new ApiException(400, "Дата должна быть в формате гггг-мм-дд");
            }
            String flexText = r.query("flex");
            int flex;
            if (flexText == null || flexText.isBlank() || flexText.equals("0")) {
                flex = 0;
            } else if (flexText.equals("3")) {
                flex = 3;
            } else {
                throw new ApiException(400, "Параметр flex может быть 0 или 3");
            }
            String cabin = r.query("class");
            if (cabin != null && cabin.isBlank()) {
                cabin = null;
            }
            if (cabin != null && !cabin.equals("ECONOMY") && !cabin.equals("BUSINESS")) {
                throw new ApiException(400, "Класс: ECONOMY или BUSINESS");
            }
            String to = r.query("to");
            String timeFrom = r.query("timeFrom");
            String timeTo = r.query("timeTo");
            return search.search(from, to == null || to.isBlank() ? null : to, date, flex, cabin,
                    timeFrom == null || timeFrom.isBlank() ? null : timeFrom,
                    timeTo == null || timeTo.isBlank() ? null : timeTo);
        });
        BoardingService boarding = new BoardingService();
        router.add("GET", "/api/flights/gate-list", r -> {
            r.requireRole("AGENT", "ADMIN");
            return boarding.gateList(LocalDateTime.now());
        });
        router.add("GET", "/api/flights/{id}", r -> search.details((int) r.pathId(1)));
        router.add("GET", "/api/flights/{id}/seats", r -> seatMap.getSeatMap((int) r.pathId(1)));

        BookingService bookings = new BookingService();
        router.add("POST", "/api/bookings", r -> bookings.create(
                r.requireRole("PASSENGER", "AGENT", "ADMIN"), r.body(CreateBookingRequest.class)));
        router.add("GET", "/api/bookings/my", r -> bookings.my(r.requireRole("PASSENGER")));
        router.add("GET", "/api/bookings", r -> {
            r.requireRole("AGENT", "ADMIN");
            return bookings.find(r.query("query"));
        });
        router.add("POST", "/api/bookings/{id}/cancel", r -> bookings.cancel(r.user(), (int) r.pathId(1)));
        router.add("PUT", "/api/bookings/{id}/seat", r -> bookings.changeSeat(
                r.user(), (int) r.pathId(1), r.body(SeatChangeRequest.class).seatNumber()));

        CheckInService checkIns = new CheckInService(bookings);
        router.add("POST", "/api/bookings/{id}/check-in", r -> checkIns.checkIn(
                r.user(), (int) r.pathId(1), r.body(CheckInRequest.class)));
        router.add("GET", "/api/bookings/{id}/boarding-pass", r -> checkIns.boardingPass(
                r.user(), (int) r.pathId(1)));

        BaggageService baggage = new BaggageService(bookings);
        router.add("GET", "/api/bookings/{id}/baggage", r -> baggage.list(r.user(), (int) r.pathId(1)));
        router.add("GET", "/api/bookings/{id}/baggage/quote", r -> {
            r.requireRole("AGENT", "ADMIN");
            return baggage.quote(r.user(), (int) r.pathId(1), parseWeight(r.query("weight")));
        });
        router.add("POST", "/api/bookings/{id}/baggage", r -> baggage.add(
                r.user(), (int) r.pathId(1), r.body(AddBagRequest.class)));
        router.add("DELETE", "/api/baggage/{id}", r -> {
            baggage.remove(r.user(), (int) r.pathId(1));
            return Map.of();
        });

        router.add("POST", "/api/flights/{id}/boarding/start", r -> boarding.startBoarding(
                r.requireRole("AGENT", "ADMIN"), (int) r.pathId(1)));
        router.add("POST", "/api/flights/{id}/boarding/scan", r -> boarding.scan(
                r.requireRole("AGENT", "ADMIN"), (int) r.pathId(1), r.body(ScanRequest.class).code()));
        router.add("POST", "/api/flights/{id}/boarding/close", r -> {
            Session s = r.requireRole("AGENT", "ADMIN");
            return boarding.closeBoarding((int) r.pathId(1), LocalDateTime.now(), s.userId(), false);
        });
        router.add("GET", "/api/flights/{id}/load-sheet", r -> boarding.loadSheet(
                r.requireRole("AGENT", "ADMIN"), (int) r.pathId(1)));

        PassengerService passengers = new PassengerService();
        router.add("GET", "/api/passengers", r -> {
            r.requireRole("AGENT", "ADMIN");
            return passengers.search(r.query("query"));
        });
        router.add("POST", "/api/passengers", r -> {
            r.requireRole("AGENT", "ADMIN");
            return passengers.create(r.body(PassengerRequest.class));
        });
        router.add("PUT", "/api/passengers/{id}", r -> {
            r.requireRole("AGENT", "ADMIN");
            return passengers.update((int) r.pathId(1), r.body(PassengerRequest.class));
        });

        FlightOpsService flights = new FlightOpsService();
        router.add("GET", "/api/admin/aircraft-types", r -> flights.aircraftTypes(r.requireRole("ADMIN")));
        router.add("GET", "/api/admin/flights", r -> flights.list(r.requireRole("ADMIN"), parseDay(r.query("date"))));
        router.add("POST", "/api/admin/flights", r -> flights.create(r.requireRole("ADMIN"), r.body(FlightForm.class)));
        router.add("PUT", "/api/admin/flights/{id}", r -> flights.update(
                r.requireRole("ADMIN"), (int) r.pathId(1), r.body(FlightForm.class)));
        router.add("DELETE", "/api/admin/flights/{id}", r -> {
            flights.delete(r.requireRole("ADMIN"), (int) r.pathId(1));
            return Map.of();
        });
        router.add("POST", "/api/admin/flights/{id}/delay", r -> flights.delay(
                r.requireRole("ADMIN"), (int) r.pathId(1), r.body(DelayRequest.class)));
        router.add("PUT", "/api/admin/flights/{id}/resources", r -> flights.setResources(
                r.requireRole("ADMIN"), (int) r.pathId(1), r.body(ResourcesRequest.class)));
        router.add("POST", "/api/admin/flights/{id}/cancel", r -> flights.cancel(
                r.requireRole("ADMIN"), (int) r.pathId(1)));
        router.add("POST", "/api/admin/flights/{id}/arrive", r -> {
            Session s = r.requireRole("ADMIN");
            ArriveRequest body = r.body(ArriveRequest.class);
            LocalDateTime time = body.actualArrival() == null || body.actualArrival().isBlank()
                    ? LocalDateTime.now() : Times.parse(body.actualArrival());
            return flights.arrive((int) r.pathId(1), time, true, s.userId());
        });
        return router;
    }

    private static LocalDate parseDay(String text) {
        if (text == null || text.isBlank()) {
            return LocalDate.now();
        }
        try {
            return LocalDate.parse(text.trim());
        } catch (DateTimeParseException e) {
            throw new ApiException(400, "Неверная дата");
        }
    }

    private static double parseWeight(String text) {
        try {
            double v = Double.parseDouble(text == null ? "" : text.trim().replace(',', '.'));
            if (!Double.isNaN(v) && !Double.isInfinite(v)) {
                return v;
            }
        } catch (NumberFormatException ignored) {
            // ниже общий текст
        }
        throw new ApiException(400, "Введите вес в килограммах");
    }
}
