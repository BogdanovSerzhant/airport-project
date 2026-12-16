package airport.common.dto;

public record RegisterRequest(String username, String password, String firstName, String lastName,
                              String passport, String phone, String email) {
}
