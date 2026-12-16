package airport.server.http;

import airport.common.dto.ErrorResponse;
import com.google.gson.JsonSyntaxException;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class Router implements HttpHandler {
    public interface Action {
        Object handle(Request r) throws Exception;
    }

    private record Route(String method, Pattern pattern, Action action) {
    }

    private final List<Route> routes = new ArrayList<>();

    public void add(String method, String path, Action action) {
        String regex = "^" + path.replaceAll("\\{\\w+}", "(\\\\d+)") + "$";
        routes.add(new Route(method, Pattern.compile(regex), action));
    }

    @Override
    public void handle(HttpExchange ex) throws IOException {
        try {
            for (Route r : routes) {
                Matcher m = r.pattern().matcher(ex.getRequestURI().getPath());
                if (r.method().equals(ex.getRequestMethod()) && m.matches()) {
                    Json.send(ex, 200, r.action().handle(new Request(ex, m)));
                    return;
                }
            }
            Json.send(ex, 404, new ErrorResponse("Маршрут не найден"));
        } catch (Exception e) {
            Throwable t = unwrap(e);
            if (t instanceof ApiException api) {
                Json.send(ex, api.getStatus(), new ErrorResponse(api.getMessage()));
            } else if (t instanceof IllegalArgumentException || t instanceof JsonSyntaxException) {
                String msg = t.getMessage();
                Json.send(ex, 400, new ErrorResponse(msg == null || t instanceof JsonSyntaxException
                        ? "Неверный формат запроса" : msg));
            } else {
                e.printStackTrace();
                Json.send(ex, 500, new ErrorResponse("Внутренняя ошибка сервера"));
            }
        }
    }

    /** Transactions wrap checked exceptions in RuntimeException; find the meaningful cause. */
    private static Throwable unwrap(Throwable e) {
        Throwable t = e;
        while (t != null) {
            if (t instanceof ApiException || t instanceof IllegalArgumentException || t instanceof JsonSyntaxException) {
                return t;
            }
            if (!(t instanceof RuntimeException) || t.getCause() == null) {
                break;
            }
            t = t.getCause();
        }
        return e;
    }
}
