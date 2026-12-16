
package airport.common.model;

// Класс User представляет модель учётной записи пользователя системы.
// Он хранит данные, необходимые для авторизации и определения прав доступа.
public class User {

    // Уникальный идентификатор пользователя в базе данных.
    private int id;

    // Имя пользователя, которое используется для входа в систему.
    private String username;

    // Хеш пароля, полученный в результате обработки исходного пароля.
    // В базе данных хранится хеш, а не исходный пароль пользователя.
    private String passwordHash;

    // Уникальная случайная строка, используемая при формировании хеша пароля.
    // Соль повышает защищённость хранения паролей.
    private String salt;

    // Роль пользователя, определяющая его права в системе.
    // Например, ADMIN — администратор, USER — обычный пользователь.
    private String role;

    // Пустой конструктор для создания объекта пользователя без первоначального заполнения полей.
    public User() {
    }

    // Конструктор для создания объекта пользователя с одновременным заполнением всех его данных.
    public User(int id, String username,
                String passwordHash,
                String salt, String role) {

        // Сохраняем уникальный идентификатор пользователя.
        this.id = id;

        // Устанавливаем имя пользователя для входа в систему.
        this.username = username;

        // Сохраняем хеш пароля вместо исходного пароля.
        this.passwordHash = passwordHash;

        // Сохраняем соль, которая использовалась при формировании хеша.
        this.salt = salt;

        // Устанавливаем роль, определяющую уровень доступа пользователя.
        this.role = role;
    }

    // Возвращает уникальный идентификатор пользователя.
    public int getId() {
        return id;
    }

    // Изменяет идентификатор пользователя.
    public void setId(int id) {
        this.id = id;
    }

    // Возвращает имя пользователя.
    public String getUsername() {
        return username;
    }

    // Устанавливает имя пользователя.
    public void setUsername(String username) {
        this.username = username;
    }

    // Возвращает хеш пароля, сохранённый в объекте.
    public String getPasswordHash() {
        return passwordHash;
    }

    // Устанавливает хеш пароля пользователя.
    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    // Возвращает соль, используемую при формировании хеша пароля.
    public String getSalt() {
        return salt;
    }

    // Устанавливает соль для обработки пароля.
    public void setSalt(String salt) {
        this.salt = salt;
    }

    // Возвращает роль пользователя в системе.
    public String getRole() {
        return role;
    }

    // Изменяет роль пользователя и, соответственно, его уровень доступа.
    public void setRole(String role) {
        this.role = role;
    }
}
