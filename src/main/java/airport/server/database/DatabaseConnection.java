
package airport.server.database;

import java.sql.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.charset.StandardCharsets;

// Класс DatabaseConnection отвечает за подключение к базе данных SQLite
// и её первоначальную настройку с помощью SQL-скрипта.
public class DatabaseConnection {

    // Указываем путь к файлу, в котором будет храниться база данных.
    private static final String DB_PATH = "database/airport.db";

    // Формируем строку подключения, добавляя путь к файлу базы данных.
    private static final String URL = "jdbc:sqlite:" + DB_PATH;

    // Блок работы с соединением: может бросать любые исключения.
    @FunctionalInterface
    public interface SqlWork<T> {
        T run(Connection c) throws Exception;
    }

    // Выполняет работу в одной транзакции: commit при успехе, rollback при любом исключении.
    // Непроверяемые исключения (например, ApiException) пробрасываются как есть,
    // проверяемые оборачиваются в RuntimeException.
    public static <T> T inTransaction(SqlWork<T> work) {
        try (Connection c = getConnection()) {
            c.setAutoCommit(false);
            try {
                T result = work.run(c);
                c.commit();
                return result;
            } catch (Throwable e) {
                try {
                    c.rollback();
                } catch (SQLException rollbackError) {
                    e.addSuppressed(rollbackError);
                }
                throw sneak(e);
            }
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    // Выполняет чтение на отдельном соединении без транзакции.
    public static <T> T read(SqlWork<T> work) {
        try (Connection c = getConnection()) {
            return work.run(c);
        } catch (Throwable e) {
            throw sneak(e);
        }
    }

    private static RuntimeException sneak(Throwable e) {
        if (e instanceof RuntimeException re) {
            throw re;
        }
        if (e instanceof Error err) {
            throw err;
        }
        return new RuntimeException(e);
    }

    // Удаляет файл базы данных вместе с файлами WAL (для сброса демо-данных).
    public static void deleteDatabaseFile() {
        try {
            for (String suffix : new String[]{"", "-wal", "-shm"}) {
                Files.deleteIfExists(Path.of(DB_PATH + suffix));
            }
        } catch (java.io.IOException e) {
            throw new RuntimeException("Не удалось удалить файл базы данных: " + e.getMessage(), e);
        }
    }

    // Создаёт и возвращает новое подключение к базе данных SQLite.
    public static Connection getConnection() throws SQLException {

        // Устанавливаем соединение с базой данных через JDBC.
        Connection connection = DriverManager.getConnection(URL);

        // Включаем проверку внешних ключей для текущего подключения.
        // Это позволяет SQLite контролировать связи между таблицами.
        try (Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA foreign_keys = ON");
            // При одновременной записи SQLite подождёт до 5 секунд, а не упадёт с ошибкой.
            statement.execute("PRAGMA busy_timeout = 5000");
        }

        // Возвращаем готовое подключение для дальнейшей работы с базой данных.
        return connection;
    }

    // Выполняет первоначальную инициализацию базы данных.
    // Создаёт необходимую папку, загружает SQL-скрипт и выполняет его команды.
    public static void initializeDatabase() {

        try {

            // Создаём папку database, если она ещё не существует.
            // Если папка уже есть, повторное создание не приведёт к ошибке.
            Path databaseFolder = Path.of("database");
            Files.createDirectories(databaseFolder);

            // Открываем подключение к базе данных для выполнения SQL-команд.
            try (Connection connection = getConnection()) {

                // Режим WAL включается один раз: чтение не блокируется записью.
                try (Statement wal = connection.createStatement()) {
                    wal.execute("PRAGMA journal_mode = WAL");
                }

                // Объявляем переменную для хранения содержимого SQL-скрипта.
                String sql;

                // Загружаем файл database.sql из папки resources проекта.
                try (var inputStream =
                             DatabaseConnection.class.getResourceAsStream("/database.sql")) {

                    // Проверяем, удалось ли найти файл с описанием структуры базы данных.
                    if (inputStream == null) {
                        throw new RuntimeException(
                                "Файл database.sql не найден в resources!"
                        );
                    }

                    // Считываем всё содержимое файла и преобразуем его в строку.
                    // Кодировка UTF-8 обеспечивает корректное чтение русского текста.
                    sql = new String(
                            inputStream.readAllBytes(),
                            StandardCharsets.UTF_8
                    );
                }

                // Разделяем общий SQL-скрипт на отдельные команды по символу ';'.
                String[] commands = sql.split(";");

                // Создаём объект Statement для последовательного выполнения SQL-команд.
                try (Statement statement = connection.createStatement()) {

                    // Счётчик используется для определения номера выполняемой команды.
                    int commandNumber = 0;

                    // Перебираем все команды, полученные из SQL-скрипта.
                    for (String command : commands) {

                        // Удаляем лишние пробелы и символы переноса строк в начале и конце команды.
                        command = command.trim();

                        // Пропускаем пустые элементы, которые могут появиться при разделении скрипта.
                        if (command.isEmpty()) {
                            continue;
                        }

                        // Увеличиваем номер команды перед её выполнением.
                        commandNumber++;

                        try {

                            // Выполняем текущую SQL-команду.
                            // Например, создание таблицы или добавление начальных данных.
                            statement.execute(command);

                        } catch (SQLException e) {

                            // Если команда завершилась ошибкой, формируем подробное сообщение.
                            // Указываем номер команды, её содержимое и причину возникновения ошибки.
                            throw new RuntimeException(
                                    "Ошибка SQL-команды №" + commandNumber
                                            + ":\n" + command
                                            + "\nПричина: " + e.getMessage(),
                                    e
                            );
                        }
                    }
                }
            }

            // Выводим сообщение в консоль, если все команды скрипта выполнены успешно.
            System.out.println("Схема базы данных применена.");

        } catch (Exception e) {

            // Выводим подробную информацию об ошибке для упрощения поиска неисправности.
            e.printStackTrace();

            // Передаём информацию об ошибке вызывающему коду.
            // Это позволяет основной программе узнать, что инициализация не удалась.
            throw new RuntimeException(
                    "Ошибка создания базы данных: " + e.getMessage(),
                    e
            );
        }
    }
}
