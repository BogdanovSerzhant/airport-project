package airport.server.http;

import airport.common.dto.LoginRequest;
import airport.common.dto.RegisterRequest;
import airport.server.service.AuthService;
import airport.server.service.BoardService;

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
        return router;
    }
}
