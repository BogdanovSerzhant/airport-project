package airport.common.dto;

public record PassengerRequest(String firstName, String lastName, String passportNumber, String phone,
                               String email) {
}
