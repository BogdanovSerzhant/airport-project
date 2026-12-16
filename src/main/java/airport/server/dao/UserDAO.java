
package airport.server.dao;

import airport.server.database.DatabaseConnection;
import airport.common.model.User;

import java.sql.*;

// Класс UserDAO отвечает за работу с таблицей users в базе данных.
// Он позволяет находить существующих пользователей и создавать новые учётные записи.
public class UserDAO {

    // Ищет пользователя в базе данных по его имени.
    // Метод используется при авторизации и проверке существования логина.
    public User findByUsername(String username) {

        // SQL-запрос для поиска пользователя с указанным именем.
        // Знак вопроса обозначает место, куда будет передано значение username.
        String sql =
                "SELECT * FROM users WHERE username = ?";

        // Открываем соединение с базой данных и подготавливаем SQL-запрос.
        // Конструкция try-with-resources автоматически закрывает используемые ресурсы.
        try (Connection connection =
                     DatabaseConnection.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            // Передаём имя пользователя в первый параметр SQL-запроса.
            statement.setString(1, username);

            // Выполняем запрос и получаем результат поиска из базы данных.
            ResultSet rs = statement.executeQuery();

            // Проверяем, существует ли запись с указанным именем пользователя.
            if (rs.next()) {

                // Если пользователь найден, создаём объект User
                // и заполняем его данными из соответствующей строки таблицы.
                return new User(
                        rs.getInt("id"),
                        rs.getString("username"),
                        rs.getString("password_hash"),
                        rs.getString("salt"),
                        rs.getString("role")
                );
            }

        } catch (SQLException e) {
            // Выводим информацию об ошибке, если не удалось выполнить запрос.
            e.printStackTrace();
        }

        // Возвращаем null, если пользователь не найден
        // или во время обращения к базе данных произошла ошибка.
        return null;
    }

    // Создаёт новую учётную запись и сохраняет её в таблице users.
    // В качестве параметра получает объект User со всеми необходимыми данными.
    public boolean create(User user) {

        // SQL-запрос для добавления новой записи в таблицу users.
        // Сохраняются имя пользователя, хеш пароля, соль и роль.
        String sql = """
                INSERT INTO users
                (username, password_hash, salt, role)
                VALUES (?, ?, ?, ?)
                """;

        // Открываем соединение с базой данных и подготавливаем запрос на добавление.
        try (Connection connection =
                     DatabaseConnection.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            // Передаём значения из объекта User в соответствующие параметры запроса.
            statement.setString(1, user.getUsername());
            statement.setString(2, user.getPasswordHash());
            statement.setString(3, user.getSalt());
            statement.setString(4, user.getRole());

            // Выполняем запрос на добавление пользователя.
            // Если добавлена хотя бы одна запись, возвращаем true.
            return statement.executeUpdate() > 0;

        } catch (SQLException e) {
            // Выводим информацию об ошибке, если создать пользователя не удалось.
            // Например, причиной может быть попытка повторно использовать существующий логин.
            e.printStackTrace();

            // Сообщаем вызывающему коду, что создать учётную запись не удалось.
            return false;
        }
    }
}
