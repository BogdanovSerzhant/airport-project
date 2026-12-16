package airport.client.api;

import airport.common.dto.ErrorResponse;
import com.google.gson.Gson;

import java.io.IOException;
import java.lang.reflect.Type;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

// Единственная точка связи клиента с сервером: java.net.http + Gson.
public class ApiClient {
    private static final ApiClient INSTANCE = new ApiClient();

    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5)).build();
    private final Gson gson = new Gson();
    private volatile String baseUrl = "http://localhost:8080";
    private volatile String token;

    private ApiClient() {
    }

    public static ApiClient get() {
        return INSTANCE;
    }

    public void setBaseUrl(String baseUrl) {
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
    }

    public void setToken(String token) {
        this.token = token;
    }

    public boolean hasToken() {
        return token != null;
    }

    public static String enc(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }

    public <T> T get(String path, Class<T> type) {
        return send("GET", path, null, type);
    }

    public <T> T get(String path, Type type) {
        return send("GET", path, null, type);
    }

    public <T> T post(String path, Object body, Class<T> type) {
        return send("POST", path, body, type);
    }

    public <T> T put(String path, Object body, Class<T> type) {
        return send("PUT", path, body, type);
    }

    public <T> T delete(String path, Class<T> type) {
        return send("DELETE", path, null, type);
    }

    private <T> T send(String method, String path, Object body, Type type) {
        HttpRequest.BodyPublisher publisher = body == null
                ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(gson.toJson(body), StandardCharsets.UTF_8);
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(baseUrl + path))
                .timeout(Duration.ofSeconds(15))
                .header("Content-Type", "application/json; charset=utf-8")
                .method(method, publisher);
        String t = token;
        if (t != null) {
            b.header("Authorization", "Bearer " + t);
        }
        HttpResponse<String> resp;
        try {
            resp = http.send(b.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ApiException(0, "Запрос прерван");
        } catch (IOException e) {
            throw new ApiException(0, "Нет связи с сервером");
        }
        if (resp.statusCode() >= 400) {
            throw new ApiException(resp.statusCode(), errorText(resp));
        }
        if (type == Void.class || resp.body() == null || resp.body().isBlank()) {
            return null;
        }
        return gson.fromJson(resp.body(), type);
    }

    private String errorText(HttpResponse<String> resp) {
        try {
            ErrorResponse e = gson.fromJson(resp.body(), ErrorResponse.class);
            if (e != null && e.error() != null) {
                return e.error();
            }
        } catch (RuntimeException ignored) {
            // тело не JSON — ниже общий текст
        }
        return "Ошибка сервера (код " + resp.statusCode() + ")";
    }
}
