package airport.server.http;

public record Session(int userId, String username, String role, Integer passengerId) {
}
