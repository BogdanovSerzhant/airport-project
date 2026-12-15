package airport;

import airport.database.DatabaseConnection;
import airport.service.AuthService;
import airport.ui.LoginFrame;

import javax.swing.*;

public class Main {

    // Главный метод программы, с которого начинается её выполнение.
    public static void main(String[] args) {

        // Запускаем создание графического интерфейса в специальном
        // потоке Swing, предназначенном для обработки пользовательских действий.
        SwingUtilities.invokeLater(() -> {

            // Блок try используется для перехвата ошибок,
            // которые могут возникнуть во время запуска приложения.
            try {

                // Настраиваем внешний вид элементов Swing в соответствии
                // со стилем операционной системы пользователя.
                UIManager.setLookAndFeel(
                        UIManager.getSystemLookAndFeelClassName()
                );

                // Инициализируем базу данных SQLite:
                // создаём необходимые таблицы и подготавливаем подключение.
                DatabaseConnection.initializeDatabase();

                // Создаём объект сервиса авторизации.
                // Он отвечает за регистрацию, вход и управление учётными записями.
                AuthService authService = new AuthService();

                // Проверяем наличие начальной учётной записи администратора.
                // Если создать администратора не удалось, запуск программы
                // прекращается с сообщением об ошибке.
                if (!authService.createInitialAdmin()) {
                    throw new RuntimeException(
                            "Не удалось создать администратора"
                    );
                }

                // Создаём главное окно авторизации,
                // в котором пользователь сможет войти в систему или зарегистрироваться.
                LoginFrame loginFrame = new LoginFrame();

                // Делаем окно авторизации видимым для пользователя.
                loginFrame.setVisible(true);

            } catch (Exception e) {

                // Если во время запуска возникла ошибка,
                // отображаем диалоговое окно с её описанием.
                JOptionPane.showMessageDialog(
                        null,
                        "Ошибка запуска программы:\n" + e.getMessage(),
                        "Ошибка",
                        JOptionPane.ERROR_MESSAGE
                );

                // Выводим подробную информацию об ошибке в консоль.
                // Это помогает разработчику определить место возникновения проблемы.
                e.printStackTrace();
            }
        });
    }
}
