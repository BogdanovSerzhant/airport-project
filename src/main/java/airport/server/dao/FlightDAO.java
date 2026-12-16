
package airport.server.dao;

import airport.server.database.DatabaseConnection;
import airport.common.model.Flight;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

// Класс FlightDAO отвечает за взаимодействие с таблицей flights.
// Содержит методы для получения, поиска, добавления, изменения и удаления авиарейсов,
// а также подсчитывает их общее количество.
public class FlightDAO {

    // Получает список всех авиарейсов из базы данных.
    // Результаты сортируются по времени вылета.
    public List<Flight> getAll() {

        // Создаём список для хранения полученных авиарейсов.
        List<Flight> flights = new ArrayList<>();

        // SQL-запрос получает все рейсы и сортирует их по времени вылета.
        String sql = "SELECT * FROM flights ORDER BY departure_time";

        // Открываем соединение с базой данных и выполняем SQL-запрос.
        // try-with-resources автоматически закрывает использованные ресурсы.
        try (Connection connection =
                     DatabaseConnection.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql);
             ResultSet rs = statement.executeQuery()) {

            // Перебираем найденные записи и преобразуем их в объекты Flight.
            while (rs.next()) {
                flights.add(mapFlight(rs));
            }

        } catch (SQLException e) {
            // Выводим информацию об ошибке при получении списка рейсов.
            e.printStackTrace();
        }

        // Возвращаем список загруженных авиарейсов.
        return flights;
    }

    // Выполняет поиск авиарейсов по номеру, авиакомпании
    // или городам отправления и прибытия.
    public List<Flight> search(String query) {

        // Создаём список для хранения результатов поиска.
        List<Flight> flights = new ArrayList<>();

        // SQL-запрос ищет совпадения сразу по четырём полям таблицы.
        // Оператор LIKE позволяет находить не только полные совпадения,
        // но и отдельные части текста.
        String sql = """
                SELECT * FROM flights
                WHERE flight_number LIKE ?
                OR airline LIKE ?
                OR departure_city LIKE ?
                OR arrival_city LIKE ?
                ORDER BY departure_time
                """;

        try (Connection connection =
                     DatabaseConnection.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            // Добавляем символы % в начало и конец поискового значения.
            // Это позволяет находить совпадения внутри текста.
            String value = "%" + query + "%";

            // Передаём поисковое значение во все четыре параметра запроса.
            for (int i = 1; i <= 4; i++) {
                statement.setString(i, value);
            }

            // Выполняем поиск и получаем найденные записи.
            ResultSet rs = statement.executeQuery();

            // Преобразуем каждую найденную запись в объект Flight.
            while (rs.next()) {
                flights.add(mapFlight(rs));
            }

        } catch (SQLException e) {
            // Выводим ошибку, если выполнить поисковый запрос не удалось.
            e.printStackTrace();
        }

        // Возвращаем список найденных авиарейсов.
        return flights;
    }

    // Добавляет новый авиарейс в таблицу flights.
    public boolean add(Flight flight) {

        // SQL-запрос для добавления нового рейса.
        // Знаки вопроса обозначают параметры, значения которых передаются отдельно.
        String sql = """
                INSERT INTO flights (
                    flight_number, airline,
                    departure_city, arrival_city,
                    departure_airport, arrival_airport,
                    departure_time, arrival_time,
                    status, gate, aircraft, total_seats
                )
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;

        try (Connection connection =
                     DatabaseConnection.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            // Заполняем параметры запроса данными объекта Flight.
            // Для этого используется отдельный вспомогательный метод fillStatement().
            fillStatement(statement, flight);

            // Выполняем добавление и проверяем количество изменённых строк.
            // Если добавлена хотя бы одна запись, возвращаем true.
            return statement.executeUpdate() > 0;

        } catch (SQLException e) {
            // Выводим ошибку при невозможности добавить новый авиарейс.
            e.printStackTrace();
            return false;
        }
    }

    // Обновляет информацию о существующем авиарейсе.
    // Запись определяется по уникальному идентификатору id.
    public boolean update(Flight flight) {

        // SQL-запрос изменяет основные характеристики выбранного рейса.
        // Условие WHERE id = ? определяет, какую именно запись необходимо обновить.
        String sql = """
                UPDATE flights SET
                    flight_number = ?,
                    airline = ?,
                    departure_city = ?,
                    arrival_city = ?,
                    departure_airport = ?,
                    arrival_airport = ?,
                    departure_time = ?,
                    arrival_time = ?,
                    status = ?,
                    gate = ?,
                    aircraft = ?,
                    total_seats = ?
                WHERE id = ?
                """;

        try (Connection connection =
                     DatabaseConnection.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            // Заполняем первые 12 параметров новыми данными авиарейса.
            fillStatement(statement, flight);

            // В тринадцатый параметр передаём ID изменяемого рейса.
            statement.setInt(13, flight.getId());

            // Выполняем обновление и проверяем его результат.
            return statement.executeUpdate() > 0;

        } catch (SQLException e) {
            // Обрабатываем возможную ошибку при изменении данных рейса.
            e.printStackTrace();
            return false;
        }
    }

    // Удаляет авиарейс из базы данных по его идентификатору.
    public boolean delete(int id) {

        // SQL-запрос удаляет запись из таблицы flights с указанным ID.
        String sql = "DELETE FROM flights WHERE id = ?";

        try (Connection connection =
                     DatabaseConnection.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            // Указываем идентификатор рейса, который необходимо удалить.
            statement.setInt(1, id);

            // Выполняем удаление и проверяем, была ли удалена запись.
            return statement.executeUpdate() > 0;

        } catch (SQLException e) {
            // Ошибка может возникнуть, например, если с рейсом связаны бронирования.
            // В таком случае ограничения внешнего ключа могут запретить удаление.
            e.printStackTrace();
            return false;
        }
    }

    // Подсчитывает общее количество авиарейсов в базе данных.
    public int count() {

        // COUNT(*) возвращает количество всех записей в таблице flights.
        String sql = "SELECT COUNT(*) FROM flights";

        try (Connection connection =
                     DatabaseConnection.getConnection();
             Statement statement =
                     connection.createStatement();
             ResultSet rs = statement.executeQuery(sql)) {

            // Получаем результат подсчёта из первой строки результата запроса.
            if (rs.next()) {
                return rs.getInt(1);
            }

        } catch (SQLException e) {
            // Выводим ошибку, если подсчитать количество рейсов не удалось.
            e.printStackTrace();
        }

        // Возвращаем 0, если результат получить не удалось.
        return 0;
    }

    // Находит авиарейс по его уникальному идентификатору.
    public Flight findById(int id) {

        // SQL-запрос выбирает запись из таблицы flights по указанному ID.
        String sql = "SELECT * FROM flights WHERE id = ?";

        try (Connection connection =
                     DatabaseConnection.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            // Передаём идентификатор искомого авиарейса.
            statement.setInt(1, id);

            // Выполняем запрос и получаем результат.
            ResultSet rs = statement.executeQuery();

            // Если запись найдена, преобразуем её в объект Flight.
            if (rs.next()) {
                return mapFlight(rs);
            }

        } catch (SQLException e) {
            // Выводим ошибку при поиске авиарейса.
            e.printStackTrace();
        }

        // Возвращаем null, если запись не найдена или произошла ошибка.
        return null;
    }

    // Преобразует строку результата SQL-запроса в объект Flight.
    // Значения столбцов таблицы записываются в соответствующие поля модели.
    private Flight mapFlight(ResultSet rs)
            throws SQLException {

        // Считываем данные из текущей строки результата запроса.
        // Затем передаём их конструктору, который создаёт объект Flight.
        return new Flight(
                rs.getInt("id"),
                rs.getString("flight_number"),
                rs.getString("airline"),
                rs.getString("departure_city"),
                rs.getString("arrival_city"),
                rs.getString("departure_airport"),
                rs.getString("arrival_airport"),
                rs.getString("departure_time"),
                rs.getString("arrival_time"),
                rs.getString("status"),
                rs.getString("gate"),
                rs.getString("aircraft"),
                rs.getInt("total_seats")
        );
    }

    // Заполняет параметры PreparedStatement данными объекта Flight.
    // Метод используется при добавлении и обновлении авиарейсов,
    // чтобы не дублировать одинаковый код в двух методах.
    private void fillStatement(
            PreparedStatement statement,
            Flight f) throws SQLException {

        // Передаём значения полей объекта Flight в соответствующие параметры SQL-запроса.
        statement.setString(1, f.getFlightNumber());
        statement.setString(2, f.getAirline());
        statement.setString(3, f.getDepartureCity());
        statement.setString(4, f.getArrivalCity());
        statement.setString(5, f.getDepartureAirport());
        statement.setString(6, f.getArrivalAirport());
        statement.setString(7, f.getDepartureTime());
        statement.setString(8, f.getArrivalTime());
        statement.setString(9, f.getStatus());
        statement.setString(10, f.getGate());
        statement.setString(11, f.getAircraft());
        statement.setInt(12, f.getTotalSeats());
    }
}
