package airport.client;

import airport.client.api.ApiClient;
import airport.client.ui.LoginFrame;
import airport.client.ui.MainFrame;
import airport.common.dto.LoginResponse;
import com.formdev.flatlaf.FlatLightLaf;

import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import java.awt.Color;
import java.awt.Frame;
import java.io.FileInputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.Properties;

public class ClientMain {

    public static void main(String[] args) {
        setupLookAndFeel();
        ApiClient.get().setBaseUrl(readServerUrl());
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
    private static void setupLookAndFeel() {
        FlatLightLaf.setup();
        UIManager.put("Button.arc", 8);
        UIManager.put("Component.arc", 8);
        UIManager.put("TextComponent.arc", 8);
        UIManager.put("Table.alternateRowColor", new Color(0xF7F8FA));
    }

    // Единственное место для флага --board: полноэкранное табло появится в Task 18.
    private static void openBoardScreen() {
        showLogin(null);
    }

    private static String readServerUrl() {
        Properties p = new Properties();
        try (FileInputStream in = new FileInputStream("client.properties")) {
            p.load(in);
        } catch (IOException ignored) {
            // файла нет — адрес по умолчанию
        }
        return p.getProperty("server.url", "http://localhost:8080").trim();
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
