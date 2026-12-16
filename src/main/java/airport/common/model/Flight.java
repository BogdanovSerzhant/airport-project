
package airport.common.model;

// Класс Flight представляет модель авиарейса.
// Он хранит основную информацию о рейсе: маршрут, авиакомпанию,
// время вылета и прилёта, статус, номер выхода и количество мест.
public class Flight {

    // Уникальный идентификатор рейса в базе данных.
    private int id;

    // Номер рейса, присвоенный авиакомпанией.
    private String flightNumber;

    // Название авиакомпании, выполняющей данный рейс.
    private String airline;

    // Город, из которого отправляется самолёт.
    private String departureCity;

    // Город, в который прибывает самолёт.
    private String arrivalCity;

    // Название аэропорта, из которого осуществляется вылет.
    private String departureAirport;

    // Название аэропорта, в который осуществляется прилёт.
    private String arrivalAirport;

    // Дата и время запланированного вылета.
    private String departureTime;

    // Дата и время запланированного прибытия.
    private String arrivalTime;

    // Текущий статус рейса, например «Запланирован», «Задержан» или «Отменён».
    private String status;

    // Номер выхода на посадку, через который пассажиры проходят в самолёт.
    private String gate;

    // Модель или название воздушного судна, выполняющего рейс.
    private String aircraft;

    // Общее количество пассажирских мест в самолёте.
    private int totalSeats;

    // Пустой конструктор для создания объекта рейса без первоначального заполнения полей.
    public Flight() {
    }

    // Конструктор для создания объекта рейса с одновременной передачей всех его характеристик.
    public Flight(int id, String flightNumber,
                  String airline,
                  String departureCity,
                  String arrivalCity,
                  String departureAirport,
                  String arrivalAirport,
                  String departureTime,
                  String arrivalTime,
                  String status,
                  String gate,
                  String aircraft,
                  int totalSeats) {

        // Сохраняем уникальный идентификатор рейса.
        this.id = id;

        // Устанавливаем номер рейса.
        this.flightNumber = flightNumber;

        // Указываем авиакомпанию, выполняющую рейс.
        this.airline = airline;

        // Сохраняем город отправления.
        this.departureCity = departureCity;

        // Сохраняем город назначения.
        this.arrivalCity = arrivalCity;

        // Указываем аэропорт отправления.
        this.departureAirport = departureAirport;

        // Указываем аэропорт прибытия.
        this.arrivalAirport = arrivalAirport;

        // Устанавливаем дату и время вылета.
        this.departureTime = departureTime;

        // Устанавливаем дату и время прибытия.
        this.arrivalTime = arrivalTime;

        // Сохраняем текущий статус рейса.
        this.status = status;

        // Указываем номер выхода на посадку.
        this.gate = gate;

        // Сохраняем информацию о воздушном судне.
        this.aircraft = aircraft;

        // Устанавливаем общее количество пассажирских мест.
        this.totalSeats = totalSeats;
    }

    // Возвращает уникальный идентификатор рейса.
    public int getId() { return id; }

    // Изменяет идентификатор рейса.
    public void setId(int id) { this.id = id; }

    // Возвращает номер рейса.
    public String getFlightNumber() { return flightNumber; }

    // Устанавливает номер рейса.
    public void setFlightNumber(String value) { flightNumber = value; }

    // Возвращает название авиакомпании.
    public String getAirline() { return airline; }

    // Устанавливает название авиакомпании.
    public void setAirline(String value) { airline = value; }

    // Возвращает город отправления.
    public String getDepartureCity() { return departureCity; }

    // Устанавливает город отправления.
    public void setDepartureCity(String value) { departureCity = value; }

    // Возвращает город назначения.
    public String getArrivalCity() { return arrivalCity; }

    // Устанавливает город назначения.
    public void setArrivalCity(String value) { arrivalCity = value; }

    // Возвращает название аэропорта отправления.
    public String getDepartureAirport() { return departureAirport; }

    // Устанавливает аэропорт отправления.
    public void setDepartureAirport(String value) { departureAirport = value; }

    // Возвращает название аэропорта прибытия.
    public String getArrivalAirport() { return arrivalAirport; }

    // Устанавливает аэропорт прибытия.
    public void setArrivalAirport(String value) { arrivalAirport = value; }

    // Возвращает дату и время вылета.
    public String getDepartureTime() { return departureTime; }

    // Устанавливает дату и время вылета.
    public void setDepartureTime(String value) { departureTime = value; }

    // Возвращает дату и время прибытия.
    public String getArrivalTime() { return arrivalTime; }

    // Устанавливает дату и время прибытия.
    public void setArrivalTime(String value) { arrivalTime = value; }

    // Возвращает текущий статус рейса.
    public String getStatus() { return status; }

    // Изменяет статус рейса.
    public void setStatus(String value) { status = value; }

    // Возвращает номер выхода на посадку.
    public String getGate() { return gate; }

    // Устанавливает номер выхода на посадку.
    public void setGate(String value) { gate = value; }

    // Возвращает название или модель воздушного судна.
    public String getAircraft() { return aircraft; }

    // Устанавливает информацию о воздушном судне.
    public void setAircraft(String value) { aircraft = value; }

    // Возвращает общее количество пассажирских мест в самолёте.
    public int getTotalSeats() { return totalSeats; }

    // Изменяет общее количество пассажирских мест.
    public void setTotalSeats(int value) { totalSeats = value; }
}
