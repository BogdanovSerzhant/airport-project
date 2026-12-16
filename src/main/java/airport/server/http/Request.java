package airport.server.http;

import com.sun.net.httpserver.HttpExchange;

import java.io.IOException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.function.Function;
import java.util.regex.Matcher;

public class Request {
    /** Maps an Authorization token to a Session, or null if unknown; set once by Routes.build(). */
    public static Function<String, Session> sessionLookup = token -> null;

    private final HttpExchange exchange;
    private final Matcher matcher;

    public Request(HttpExchange exchange, Matcher matcher) {
        this.exchange = exchange;
        this.matcher = matcher;
    }

    /** i-th path parameter (1-based, as in Matcher groups). */
    public long pathId(int i) {
        try {
            return Long.parseLong(matcher.group(i));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Неверный идентификатор");
        }
    }

    public String query(String name) {
        String raw = exchange.getRequestURI().getRawQuery();
        if (raw == null || raw.isEmpty()) {
            return null;
        }
        for (String pair : raw.split("&")) {
            int eq = pair.indexOf('=');
            String key = URLDecoder.decode(eq < 0 ? pair : pair.substring(0, eq), StandardCharsets.UTF_8);
            if (key.equals(name)) {
                return eq < 0 ? "" : URLDecoder.decode(pair.substring(eq + 1), StandardCharsets.UTF_8);
            }
        }
        return null;
    }

    public <T> T body(Class<T> type) {
        try {
            String json = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            T value = Json.GSON.fromJson(json, type);
            if (value == null) {
                throw new IllegalArgumentException("Неверный формат запроса");
            }
            return value;
        } catch (IOException e) {
            throw new IllegalArgumentException("Неверный формат запроса");
        }
    }

    /** Bearer token from the Authorization header, or null. */
    public String token() {
        String header = exchange.getRequestHeaders().getFirst("Authorization");
        if (header == null || !header.startsWith("Bearer ")) {
            return null;
        }
        return header.substring("Bearer ".length()).trim();
    }

    public Session optionalUser() {
        String token = token();
        return token == null ? null : sessionLookup.apply(token);
    }

    public Session user() {
        Session session = optionalUser();
        if (session == null) {
            throw new ApiException(401, "Требуется вход");
        }
        return session;
    }

    public Session requireRole(String... roles) {
        Session session = user();
        if (!Arrays.asList(roles).contains(session.role())) {
            throw new ApiException(403, "Недостаточно прав");
        }
        return session;
    }
}
