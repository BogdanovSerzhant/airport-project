
package airport.server.dao;

import airport.server.database.DatabaseConnection;
import airport.common.model.Passenger;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

// Класс PassengerDAO отвечает за взаимодействие с таблицей passengers.
// Содержит методы для получения, добавления, изменения и удаления сведений о пассажирах,
// а также подсчёта их общего количества.
public class PassengerDAO {

    // Получает список всех пассажиров из базы данных.
    // Записи сортируются по фамилии в алфавитном порядке.
    public List<Passenger> getAll() {

        // Создаём список для хранения полученных данных о пассажирах.
        List<Passenger> passengers = new ArrayList<>();

        // Запрашиваем все записи из таблицы passengers
        // и сортируем их по фамилии.
        String sql = "SELECT * FROM passengers ORDER BY last_name";

        // Открываем соединение с базой данных и выполняем запрос.
        // try-with-resources автоматически закрывает использованные ресурсы.
        try (Connection connection =
                     DatabaseConnection.getConnection();
             Statement statement =
                     connection.createStatement();
             ResultSet rs = statement.executeQuery(sql)) {

            // Перебираем найденные записи и создаём для каждой объект Passenger.
            while (rs.next()) {

                // Получаем значения столбцов текущей записи
                // и передаём их конструктору модели Passenger.
                passengers.add(new Passenger(
                        rs.getInt("id"),
                        rs.getString("first_name"),
                        rs.getString("last_name"),
                        rs.getString("passport_number"),
                        rs.getString("phone"),
                        rs.getString("email")
                ));
            }

        } catch (SQLException e) {
            // Выводим информацию об ошибке при загрузке списка пассажиров.
            e.printStackTrace();
        }

        // Возвращаем список пассажиров.
        return passengers;
    }

    // Добавляет нового пассажира в таблицу passengers.
    public boolean add(Passenger p) {

        // SQL-запрос для добавления новой записи.
        // Идентификатор пассажира создаётся базой данных автоматически.
        // Знаки вопроса обозначают параметры, значения которых передаются отдельно.
        String sql = """
                INSERT INTO passengers
                (first_name, last_name, passport_number, phone, email)
                VALUES (?, ?, ?, ?, ?)
                """;

        // Подготавливаем запрос для безопасной передачи значений.
        try (Connection connection =
                     DatabaseConnection.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            // Заполняем параметры запроса данными нового пассажира.
            // Используем вспомогательный метод fill(), чтобы не дублировать код.
            fill(statement, p);

            // Выполняем добавление и проверяем, была ли создана запись.
            // Если количество добавленных строк больше нуля, возвращаем true.
            return statement.executeUpdate() > 0;

        } catch (SQLException e) {
            // Выводим ошибку, если добавить пассажира не удалось.
            e.printStackTrace();
            return false;
        }
    }

    // Обновляет сведения о существующем пассажире.
    // Запись определяется по уникальному идентификатору.
    public boolean update(Passenger p) {

        // SQL-запрос изменяет основные сведения о пассажире.
        // Условие WHERE id = ? указывает, какую запись необходимо обновить.
        String sql = """
                UPDATE passengers SET
                first_name = ?,
                last_name = ?,
                passport_number = ?,
                phone = ?,
                email = ?
                WHERE id = ?
                """;

        try (Connection connection =
                     DatabaseConnection.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            // Заполняем первые пять параметров новыми данными пассажира.
            fill(statement, p);

            // Передаём ID пассажира, запись которого нужно изменить.
            statement.setInt(6, p.getId());

            // Выполняем обновление и проверяем результат операции.
            return statement.executeUpdate() > 0;

        } catch (SQLException e) {
            // Обрабатываем возможную ошибку при изменении данных пассажира.
            e.printStackTrace();
            return false;
        }
    }

    // Удаляет пассажира из базы данных по его идентификатору.
    public boolean delete(int id) {

        // SQL-запрос для удаления записи с указанным идентификатором.
        String sql = "DELETE FROM passengers WHERE id = ?";

        try (Connection connection =
                     DatabaseConnection.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            // Указываем ID пассажира, которого необходимо удалить.
            statement.setInt(1, id);

            // Выполняем удаление и проверяем, была ли изменена хотя бы одна строка.
            return statement.executeUpdate() > 0;

        } catch (SQLException e) {
            // Ошибка может возникнуть, если с пассажиром связаны бронирования
            // и ограничения внешних ключей запрещают удаление записи.
            e.printStackTrace();
            return false;
        }
    }

    // Подсчитывает общее количество пассажиров в базе данных.
    public int count() {

        // COUNT(*) возвращает общее количество записей в таблице passengers.
        String sql = "SELECT COUNT(*) FROM passengers";

        try (Connection connection =
                     DatabaseConnection.getConnection();
             Statement statement =
                     connection.createStatement();
             ResultSet rs = statement.executeQuery(sql)) {

            // Получаем результат подсчёта из первой строки результата запроса.
            // Если результат отсутствует, возвращаем ноль.
            return rs.next() ? rs.getInt(1) : 0;

        } catch (SQLException e) {
            // При ошибке выводим её описание и возвращаем ноль.
            e.printStackTrace();
            return 0;
        }
    }

    // Заполняет параметры PreparedStatement данными объекта Passenger.
    // Метод используется при добавлении и обновлении сведений о пассажирах.
    // Позволяет не повторять одинаковые операции передачи данных в SQL-запрос.
    private void fill(
            PreparedStatement statement,
            Passenger p) throws SQLException {

        // Передаём значения полей объекта Passenger
        // в соответствующие параметры SQL-запроса.
        statement.setString(1, p.getFirstName());
        statement.setString(2, p.getLastName());
        statement.setString(3, p.getPassportNumber());
        statement.setString(4, p.getPhone());
        statement.setString(5, p.getEmail());
    }
}
