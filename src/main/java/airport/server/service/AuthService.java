
package airport.server.service;

import airport.common.dto.LoginResponse;
import airport.common.dto.RegisterRequest;
import airport.common.dto.RegisterResponse;
import airport.common.model.Passenger;
import airport.common.model.User;
import airport.server.dao.BookingDAO;
import airport.server.dao.PassengerDAO;
import airport.server.dao.UserDAO;
import airport.server.database.DatabaseConnection;
import airport.server.http.ApiException;
import airport.server.http.Session;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

// Класс AuthService отвечает за авторизацию и регистрацию пользователей.
// Также он обеспечивает безопасное хранение паролей и создание администратора.
public class AuthService {

    // Создаём объект UserDAO для поиска пользователей и сохранения их в базе данных.
    private final UserDAO userDAO = new UserDAO();
    private final PassengerDAO passengerDAO = new PassengerDAO();
    private final BookingDAO bookingDAO = new BookingDAO();

    // Активные сеансы: токен -> сеанс.
    private final Map<String, Session> sessions = new ConcurrentHashMap<>();

    // Количество повторений криптографической операции при формировании хеша пароля.
    // Чем больше повторений, тем сложнее подобрать пароль методом перебора.
    private static final int ITERATIONS = 120000;

    // Длина итогового хеша пароля в битах.
    private static final int KEY_LENGTH = 256;

    // Генерирует случайную соль, которая используется при обработке пароля.
    private String generateSalt() {

        // Создаём массив из 16 байтов для хранения случайной соли.
        byte[] salt = new byte[16];

        // Заполняем массив случайными значениями с помощью криптографического генератора.
        new SecureRandom().nextBytes(salt);

        // Преобразуем массив байтов в строку Base64 для удобного хранения в базе данных.
        return Base64.getEncoder().encodeToString(salt);
    }

    // Формирует криптографический хеш пароля с использованием соли.
    // Метод применяется как при регистрации, так и при проверке пароля во время входа.
    private String hashPassword(
            String password,
            String salt) throws Exception {

        // Преобразуем сохранённую соль из строки Base64 обратно в массив байтов.
        byte[] saltBytes =
                Base64.getDecoder().decode(salt);

        // Создаём спецификацию обработки пароля.
        // Передаём исходный пароль, соль, количество повторений и длину будущего хеша.
        PBEKeySpec spec = new PBEKeySpec(
                password.toCharArray(),
                saltBytes,
                ITERATIONS,
                KEY_LENGTH
        );

        // Получаем реализацию алгоритма PBKDF2 с использованием HMAC и SHA-256.
        // Этот алгоритм предназначен для безопасного формирования хешей паролей.
        SecretKeyFactory factory =
                SecretKeyFactory.getInstance(
                        "PBKDF2WithHmacSHA256"
                );

        // Выполняем обработку пароля и получаем итоговый хеш в виде массива байтов.
        byte[] hash =
                factory.generateSecret(spec).getEncoded();

        // Очищаем массив символов с паролем, который хранится внутри объекта спецификации.
        spec.clearPassword();

        // Преобразуем полученный хеш в строку Base64 для дальнейшего хранения.
        return Base64.getEncoder().encodeToString(hash);
    }

    // Создаёт объект пользователя с хешем пароля (id задаётся при вставке).
    // displayName — «Фамилия Имя», которое видит клиент вместо логина.
    public User newUser(String username, String password, String role, Integer passengerId, String displayName) {
        if (displayName == null || displayName.isBlank()) {
            throw new IllegalArgumentException("Укажите имя");
        }
        try {
            String salt = generateSalt();
            User user = new User();
            user.setUsername(username);
            user.setDisplayName(displayName.trim());
            user.setSalt(salt);
            user.setPasswordHash(hashPassword(password, salt));
            user.setRole(role);
            user.setPassengerId(passengerId);
            return user;
        } catch (Exception e) {
            throw new IllegalStateException("Не удалось сформировать хеш пароля", e);
        }
    }

    // Выполняет вход: 401 при неверной паре логин/пароль, 403 для заблокированной записи.
    public LoginResponse login(String username, String password) {
        if (username == null || password == null) {
            throw new ApiException(401, "Неверный логин или пароль");
        }
        User user = DatabaseConnection.read(c -> userDAO.findByUsername(c, username));
        if (user == null || !passwordMatches(user, password)) {
            throw new ApiException(401, "Неверный логин или пароль");
        }
        if (user.isBlocked()) {
            throw new ApiException(403, "Учётная запись заблокирована");
        }
        return openSession(user);
    }

    private boolean passwordMatches(User user, String password) {
        try {
            return hashPassword(password, user.getSalt()).equals(user.getPasswordHash());
        } catch (Exception e) {
            return false;
        }
    }

    private LoginResponse openSession(User user) {
        String token = UUID.randomUUID().toString();
        sessions.put(token, new Session(user.getId(), user.getUsername(), user.getRole(), user.getPassengerId()));
        return new LoginResponse(token, user.getId(), user.getUsername(), user.getRole(), user.getPassengerId(),
                user.getDisplayName());
    }

    // Регистрация пассажира: новая запись или привязка к существующему по паспорту и фамилии.
    public RegisterResponse register(RegisterRequest req) {
        String username = trim(req.username());
        String password = req.password();
        String firstName = trim(req.firstName());
        String lastName = trim(req.lastName());
        String passport = trim(req.passport());
        if (username.isEmpty()) {
            throw new IllegalArgumentException("Введите логин");
        }
        if (password == null || password.length() < 8) {
            throw new IllegalArgumentException("Пароль должен быть не короче 8 символов");
        }
        if (firstName.isEmpty() || lastName.isEmpty() || passport.isEmpty()) {
            throw new IllegalArgumentException("Заполните имя, фамилию и паспорт");
        }
        String phone = trim(req.phone());
        String email = trim(req.email());

        String message = DatabaseConnection.inTransaction(c -> {
            if (userDAO.findByUsername(c, username) != null) {
                throw new ApiException(409, "Логин занят");
            }
            Passenger p = passengerDAO.findByPassport(c, passport);
            if (p == null) {
                Passenger created = new Passenger();
                created.setFirstName(firstName);
                created.setLastName(lastName);
                created.setPassportNumber(passport);
                created.setPhone(phone.isEmpty() ? null : phone);
                created.setEmail(email.isEmpty() ? null : email);
                int passengerId = passengerDAO.insert(c, created);
                userDAO.insert(c, newUser(username, password, "PASSENGER", passengerId,
                        lastName + " " + firstName));
                return "Регистрация завершена";
            }
            if (!isLinkable(c, p, lastName)) {
                throw new ApiException(409, "Пассажир с таким паспортом уже зарегистрирован. "
                        + "Обратитесь к сотруднику аэропорта");
            }
            userDAO.insert(c, newUser(username, password, "PASSENGER", p.getId(),
                    p.getLastName().trim() + " " + p.getFirstName().trim()));
            // TODO Task 20: заменить прямое обновление вызовом PassengerService.update (правила 6.15).
            boolean changed = false;
            if (!firstName.equals(p.getFirstName())) {
                p.setFirstName(firstName);
                changed = true;
            }
            if (!phone.isEmpty() && !phone.equals(p.getPhone())) {
                p.setPhone(phone);
                changed = true;
            }
            if (!email.isEmpty() && !email.equals(p.getEmail())) {
                p.setEmail(email);
                changed = true;
            }
            if (changed) {
                passengerDAO.update(c, p);
            }
            return "Мы нашли ваши поездки (" + bookingDAO.countByPassenger(c, p.getId()) + " броней)";
        });
        return new RegisterResponse(message, login(username, password));
    }

    private boolean isLinkable(java.sql.Connection c, Passenger p, String lastName) throws java.sql.SQLException {
        if (p.isAnonymized() || !lastName.equalsIgnoreCase(p.getLastName().trim())) {
            return false;
        }
        try (java.sql.PreparedStatement st = c.prepareStatement(
                "SELECT 1 FROM users WHERE passenger_id = ?")) {
            st.setInt(1, p.getId());
            try (java.sql.ResultSet rs = st.executeQuery()) {
                return !rs.next();
            }
        }
    }

    private static String trim(String s) {
        return s == null ? "" : s.trim();
    }

    public void logout(String token) {
        if (token != null) {
            sessions.remove(token);
        }
    }

    public Session session(String token) {
        return token == null ? null : sessions.get(token);
    }

    // Удаляет все сеансы пользователя (блокировка, смена пароля).
    public void dropSessions(int userId) {
        sessions.values().removeIf(s -> s.userId() == userId);
    }
}
