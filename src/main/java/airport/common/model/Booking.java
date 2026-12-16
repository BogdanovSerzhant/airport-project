
package airport.common.model;

// Класс Booking представляет модель бронирования авиабилета.
// Он хранит информацию о пассажире, рейсе, выбранном месте,
// дате оформления бронирования и его текущем статусе.
public class Booking {

    // Уникальный идентификатор бронирования в базе данных.
    private int id;

    // Идентификатор пассажира, на которого оформлено бронирование.
    private int passengerId;

    // Идентификатор рейса, для которого оформлено бронирование.
    private int flightId;

    // Номер места, которое закреплено за пассажиром.
    private String seatNumber;

    // Дата, когда было оформлено бронирование.
    private String bookingDate;

    // Текущий статус бронирования, например «Активно» или «Отменено».
    private String status;

    // Пустой конструктор для создания объекта без первоначального заполнения полей.
    public Booking() {
    }

    // Конструктор для создания бронирования с одновременной передачей всех необходимых данных.
    public Booking(int id, int passengerId,
                   int flightId,
                   String seatNumber,
                   String bookingDate,
                   String status) {

        // Сохраняем переданный идентификатор бронирования.
        this.id = id;

        // Указываем, к какому пассажиру относится бронирование.
        this.passengerId = passengerId;

        // Указываем рейс, на который оформляется бронирование.
        this.flightId = flightId;

        // Сохраняем номер выбранного пассажиром места.
        this.seatNumber = seatNumber;

        // Сохраняем дату оформления бронирования.
        this.bookingDate = bookingDate;

        // Устанавливаем первоначальный статус бронирования.
        this.status = status;
    }

    // Возвращает уникальный идентификатор бронирования.
    public int getId() {
        return id;
    }

    // Изменяет идентификатор бронирования.
    public void setId(int id) {
        this.id = id;
    }

    // Возвращает идентификатор пассажира, которому принадлежит бронирование.
    public int getPassengerId() {
        return passengerId;
    }

    // Устанавливает идентификатор пассажира.
    public void setPassengerId(int value) {
        passengerId = value;
    }

    // Возвращает идентификатор рейса, на который оформлено бронирование.
    public int getFlightId() {
        return flightId;
    }

    // Устанавливает идентификатор рейса.
    public void setFlightId(int value) {
        flightId = value;
    }

    // Возвращает номер места, выбранного пассажиром.
    public String getSeatNumber() {
        return seatNumber;
    }

    // Устанавливает номер забронированного места.
    public void setSeatNumber(String value) {
        seatNumber = value;
    }

    // Возвращает дату оформления бронирования.
    public String getBookingDate() {
        return bookingDate;
    }

    // Устанавливает дату оформления бронирования.
    public void setBookingDate(String value) {
        bookingDate = value;
    }

    // Возвращает текущий статус бронирования.
    public String getStatus() {
        return status;
    }

    // Изменяет статус бронирования, например при его отмене.
    public void setStatus(String value) {
        status = value;
    }
}
