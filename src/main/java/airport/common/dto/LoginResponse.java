package airport.common.dto;

public record LoginResponse(String token, int userId, String username, String role, Integer passengerId,
                            String displayName) {
}
