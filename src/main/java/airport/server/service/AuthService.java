
package airport.server.service;

import airport.server.dao.UserDAO;
import airport.server.database.DatabaseConnection;
import airport.common.model.User;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.SecureRandom;
import java.util.Base64;

// Класс AuthService отвечает за авторизацию и регистрацию пользователей.
// Также он обеспечивает безопасное хранение паролей и создание администратора.
public class AuthService {

    // Создаём объект UserDAO для поиска пользователей и сохранения их в базе данных.
    private final UserDAO userDAO = new UserDAO();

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

    // Регистрирует нового пользователя в системе.
    // Получает логин и пароль, проверяет их и сохраняет учётную запись в базе данных.
    public boolean register(
            String username,
            String password) {

        // Проверяем, что логин и пароль переданы и не содержат недопустимых значений.
        // Также устанавливаем минимальную длину пароля — 8 символов.
        if (username == null || password == null ||
                username.isBlank() || password.length() < 8) {
            return false;
        }

        // Проверяем, существует ли пользователь с таким логином в базе данных.
        // Если запись найдена, регистрация с этим именем запрещается.
        if (DatabaseConnection.read(c -> userDAO.findByUsername(c, username)) != null) {
            return false;
        }

        try {

            // Генерируем индивидуальную случайную соль для нового пользователя.
            String salt = generateSalt();

            // Формируем хеш пароля с использованием созданной соли.
            String hash = hashPassword(password, salt);

            // Создаём объект нового пользователя.
            // При обычной регистрации ему автоматически назначается роль USER.
            User user = new User();
            user.setUsername(username);
            user.setPasswordHash(hash);
            user.setSalt(salt);
            user.setRole("PASSENGER");

            // Передаём созданный объект в UserDAO для сохранения в базе данных.
            // Возвращаем результат операции добавления пользователя.
            DatabaseConnection.inTransaction(c -> userDAO.insert(c, user));
            return true;

        } catch (Exception e) {

            // Выводим информацию об ошибке, если регистрация завершилась неудачно.
            e.printStackTrace();

            // Сообщаем, что создать учётную запись не удалось.
            return false;
        }
    }

    // Выполняет вход пользователя в систему.
    // Проверяет существование учётной записи и правильность введённого пароля.
    public User login(
            String username,
            String password) {

        // Ищем пользователя в базе данных по указанному логину.
        User user = DatabaseConnection.read(c -> userDAO.findByUsername(c, username));

        // Если пользователь не найден, прекращаем проверку и возвращаем null.
        if (user == null) {
            return null;
        }

        try {

            // Повторно формируем хеш введённого пароля.
            // Используем соль, которая была сохранена при регистрации пользователя.
            String hash = hashPassword(
                    password,
                    user.getSalt()
            );

            // Сравниваем полученный хеш с хешем, сохранённым в базе данных.
            // Если значения совпадают, пароль введён правильно.
            if (hash.equals(user.getPasswordHash())) {

                // Возвращаем объект пользователя после успешной авторизации.
                return user;
            }

        } catch (Exception e) {

            // Выводим информацию об ошибке во время проверки пароля.
            e.printStackTrace();
        }

        // Возвращаем null, если пароль оказался неправильным
        // или во время проверки произошла ошибка.
        return null;
    }

    // Создаёт первоначальную учётную запись администратора системы.
    // Метод вызывается при запуске программы для обеспечения доступа администратора.
    public boolean createInitialAdmin() {

        // Проверяем, существует ли уже пользователь с логином admin.
        // Если он существует, повторно создавать его не требуется.
        if (DatabaseConnection.read(c -> userDAO.findByUsername(c, "admin")) != null) {
            return true;
        }

        try {

            // Генерируем случайную соль для учётной записи администратора.
            String salt = generateSalt();

            // Формируем хеш первоначального пароля администратора с использованием соли.
            String hash = hashPassword("admin123", salt);

            // Создаём объект администратора с соответствующими данными.
            // В отличие от обычной регистрации, здесь назначается роль ADMIN.
            User admin = new User();
            admin.setUsername("admin");
            admin.setPasswordHash(hash);
            admin.setSalt(salt);
            admin.setRole("ADMIN");

            // Сохраняем первоначальную учётную запись администратора в базе данных.
            DatabaseConnection.inTransaction(c -> userDAO.insert(c, admin));
            return true;

        } catch (Exception e) {

            // Выводим информацию об ошибке при создании администратора.
            e.printStackTrace();

            // Возвращаем false, если создать учётную запись не удалось.
            return false;
        }
    }
}
