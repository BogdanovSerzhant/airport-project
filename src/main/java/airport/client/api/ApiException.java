package airport.client.api;

// Ошибка обращения к серверу: HTTP-код (0 — нет связи) и русское сообщение.
public class ApiException extends RuntimeException {
    private final int status;

    public ApiException(int status, String message) {
        super(message);
        this.status = status;
    }

    public int getStatus() {
        return status;
    }
}
