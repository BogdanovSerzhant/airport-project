
package airport.common.model;

// Класс Passenger представляет модель пассажира аэропорта.
// Он хранит личные данные пассажира, необходимые для оформления авиабилетов и бронирований.
public class Passenger {

    // Уникальный идентификатор пассажира в базе данных.
    private int id;

    // Имя пассажира.
    private String firstName;

    // Фамилия пассажира.
    private String lastName;

    // Номер паспорта, используемый для идентификации пассажира.
    private String passportNumber;

    // Контактный номер телефона пассажира.
    private String phone;

    // Адрес электронной почты пассажира.
    private String email;

    // Пустой конструктор для создания объекта пассажира без первоначального заполнения полей.
    public Passenger() {
    }

    // Конструктор для создания объекта пассажира с одновременным заполнением всех его данных.
    public Passenger(int id, String firstName,
                     String lastName,
                     String passportNumber,
                     String phone,
                     String email) {

        // Сохраняем уникальный идентификатор пассажира.
        this.id = id;

        // Устанавливаем имя пассажира.
        this.firstName = firstName;

        // Устанавливаем фамилию пассажира.
        this.lastName = lastName;

        // Сохраняем номер паспорта пассажира.
        this.passportNumber = passportNumber;

        // Сохраняем контактный номер телефона.
        this.phone = phone;

        // Сохраняем адрес электронной почты.
        this.email = email;
    }

    // Возвращает уникальный идентификатор пассажира.
    public int getId() { return id; }

    // Изменяет идентификатор пассажира.
    public void setId(int id) { this.id = id; }

    // Возвращает имя пассажира.
    public String getFirstName() { return firstName; }

    // Устанавливает имя пассажира.
    public void setFirstName(String value) { firstName = value; }

    // Возвращает фамилию пассажира.
    public String getLastName() { return lastName; }

    // Устанавливает фамилию пассажира.
    public void setLastName(String value) { lastName = value; }

    // Возвращает номер паспорта пассажира.
    public String getPassportNumber() { return passportNumber; }

    // Устанавливает номер паспорта пассажира.
    public void setPassportNumber(String value) { passportNumber = value; }

    // Возвращает контактный номер телефона пассажира.
    public String getPhone() { return phone; }

    // Устанавливает контактный номер телефона пассажира.
    public void setPhone(String value) { phone = value; }

    // Возвращает адрес электронной почты пассажира.
    public String getEmail() { return email; }

    // Устанавливает адрес электронной почты пассажира.
    public void setEmail(String value) { email = value; }
}
