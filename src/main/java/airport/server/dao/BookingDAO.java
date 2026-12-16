package airport.server.dao;

import airport.server.database.DatabaseConnection;
import airport.common.model.Booking;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

// Класс BookingDAO отвечает за взаимодействие с таблицей bookings.
// Содержит методы для получения, добавления и отмены бронирований,
// подсчёта записей и проверки занятых мест.
public class BookingDAO {

    // Получает все бронирования из базы данных.
    // Записи сортируются по дате: сначала отображаются последние.
    public List<Booking> getAll() {

        // Создаём список, в который будут добавляться найденные бронирования.
        List<Booking> bookings = new ArrayList<>();

        // SQL-запрос для получения всех бронирований с сортировкой по дате.
        // DESC означает сортировку по убыванию, то есть новые записи идут первыми.
        String sql = "SELECT * FROM bookings ORDER BY booking_date DESC";

        // Открываем соединение с базой данных и выполняем запрос.
        // try-with-resources автоматически закрывает использованные ресурсы.
        try (Connection connection =
                     DatabaseConnection.getConnection();
             Statement statement =
                     connection.createStatement();
             ResultSet rs = statement.executeQuery(sql)) {

            // Перебираем все полученные записи из таблицы.
            while (rs.next()) {

                // Преобразуем текущую запись базы данных в объект Booking.
                // Получаем значения из соответствующих столбцов таблицы.
                bookings.add(new Booking(
                        rs.getInt("id"),
                        rs.getInt("passenger_id"),
                        rs.getInt("flight_id"),
                        rs.getString("seat_number"),
                        rs.getString("booking_date"),
                        rs.getString("status")
                ));
            }

        } catch (SQLException e) {
            // Выводим информацию об ошибке при получении бронирований.
            e.printStackTrace();
        }

        // Возвращаем список найденных бронирований.
        return bookings;
    }

    // Добавляет новое бронирование в базу данных.
    public boolean add(Booking booking) {

        // SQL-запрос для добавления новой записи в таблицу bookings.
        // Знаки вопроса обозначают параметры, значения которых передаются отдельно.
        String sql = """
                INSERT INTO bookings (
                    passenger_id, flight_id,
                    seat_number, booking_date, status
                )
                VALUES (?, ?, ?, ?, ?)
                """;

        // Подготавливаем SQL-запрос для безопасной передачи значений.
        // PreparedStatement позволяет отдельно задавать параметры запроса.
        try (Connection connection =
                     DatabaseConnection.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            // Передаём значения полей объекта Booking в SQL-запрос.
            // Числа обозначают порядковые номера параметров, начиная с единицы.
            statement.setInt(1, booking.getPassengerId());
            statement.setInt(2, booking.getFlightId());
            statement.setString(3, booking.getSeatNumber());
            statement.setString(4, booking.getBookingDate());
            statement.setString(5, booking.getStatus());

            // Выполняем запрос и проверяем, была ли добавлена хотя бы одна запись.
            // Если количество изменённых строк больше нуля, возвращаем true.
            return statement.executeUpdate() > 0;

        } catch (SQLException e) {
            // Выводим сообщение, если при добавлении бронирования возникла ошибка.
            System.err.println(
                    "Ошибка бронирования: " + e.getMessage()
            );
            return false;
        }
    }

    // Отменяет бронирование по его идентификатору.
    // Запись остаётся в базе данных, но получает статус «Отменено».
    public boolean cancel(int id) {

        // SQL-запрос изменяет статус выбранного бронирования.
        // Используем UPDATE, чтобы сохранить запись в истории базы данных.
        String sql = """
                UPDATE bookings
                SET status = 'Отменено'
                WHERE id = ?
                """;

        try (Connection connection =
                     DatabaseConnection.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            // Указываем идентификатор бронирования, которое нужно отменить.
            statement.setInt(1, id);

            // Выполняем обновление и проверяем результат операции.
            // Если запись была изменена, возвращаем true.
            return statement.executeUpdate() > 0;

        } catch (SQLException e) {
            // Обрабатываем возможную ошибку при отмене бронирования.
            e.printStackTrace();
            return false;
        }
    }

    // Подсчитывает количество действующих бронирований.
    // Отменённые записи не включаются в результат.
    public int count() {

        // COUNT(*) подсчитывает количество записей в таблице.
        // Условие WHERE исключает бронирования со статусом «Отменено».
        String sql = """
                SELECT COUNT(*) FROM bookings
                WHERE status != 'Отменено'
                """;

        try (Connection connection =
                     DatabaseConnection.getConnection();
             Statement statement =
                     connection.createStatement();
             ResultSet rs = statement.executeQuery(sql)) {

            // Получаем результат подсчёта из первой строки результата запроса.
            // Если результат отсутствует, возвращаем ноль.
            return rs.next() ? rs.getInt(1) : 0;

        } catch (SQLException e) {
            // В случае ошибки выводим её описание и возвращаем ноль.
            e.printStackTrace();
            return 0;
        }
    }

    // Получает список занятых мест на конкретном авиарейсе.
    // Отменённые бронирования при проверке не учитываются.
    public List<String> getBookedSeats(int flightId) {

        // Создаём список для хранения номеров занятых мест.
        List<String> seats = new ArrayList<>();

        // Выбираем номера мест для указанного рейса.
        // Отменённые бронирования исключаются из результата.
        String sql = """
                SELECT seat_number FROM bookings
                WHERE flight_id = ?
                AND status != 'Отменено'
                """;

        try (Connection connection =
                     DatabaseConnection.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            // Указываем идентификатор рейса, для которого проверяются места.
            statement.setInt(1, flightId);

            // Выполняем запрос и получаем список занятых мест.
            ResultSet rs = statement.executeQuery();

            // Перебираем найденные записи и добавляем номера мест в список.
            while (rs.next()) {
                seats.add(rs.getString("seat_number"));
            }

        } catch (SQLException e) {
            // Обрабатываем ошибку при получении информации о занятых местах.
            e.printStackTrace();
        }

        // Возвращаем список занятых мест для дальнейшей проверки.
        return seats;
    }
}