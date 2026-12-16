package airport.client;

import airport.client.api.ApiClient;
import airport.client.ui.LoginFrame;
import airport.client.ui.MainFrame;
import airport.client.ui.theme.Motion;
import airport.client.ui.theme.Theme;
import airport.client.ui.theme.UiScale;
import airport.common.dto.LoginResponse;
import com.formdev.flatlaf.FlatLightLaf;

import javax.swing.SwingUtilities;
import java.awt.Frame;
import java.io.FileInputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.Properties;

public class ClientMain {

    public static void main(String[] args) {
        setupLookAndFeel();
        Properties config = readConfig();
        ApiClient.get().setBaseUrl(config.getProperty("server.url", "http://localhost:8080").trim());
        Motion.setEnabled(Boolean.parseBoolean(config.getProperty("ui.animations", "true").trim()));
        boolean board = Arrays.asList(args).contains("--board");
        SwingUtilities.invokeLater(() -> {
            if (board) {
                openBoardScreen();
            } else {
                showLogin(null);
            }
        });
    }

    // Вся настройка внешнего вида в одном месте, до создания любых окон.
    // Порядок важен: масштаб и шрифт FlatLaf читает при setup(), ключи темы ставятся после него.
    private static void setupLookAndFeel() {
        UiScale.apply();
        Theme.preSetup();
        FlatLightLaf.setup();
        Theme.install();
    }

    // Единственное место для флага --board: полноэкранное табло появится в Task 18.
    private static void openBoardScreen() {
        showLogin(null);
    }

    private static Properties readConfig() {
        Properties p = new Properties();
        try (FileInputStream in = new FileInputStream("client.properties")) {
            p.load(in);
        } catch (IOException ignored) {
            // файла нет — настройки по умолчанию
        }
        return p;
    }

    // Закрывает все окна, сбрасывает токен и показывает экран входа (message может быть null).
    public static void showLogin(String message) {
        closeAllFrames();
        ApiClient.get().setToken(null);
        new LoginFrame(message).setVisible(true);
    }

    // user == null — гость.
    public static void openMain(LoginResponse user) {
        closeAllFrames();
        ApiClient.get().setToken(user == null ? null : user.token());
        new MainFrame(user).setVisible(true);
    }

    private static void closeAllFrames() {
        for (Frame f : Frame.getFrames()) {
            f.dispose();
        }
    }
}
