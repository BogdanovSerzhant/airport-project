package airport.client.ui.theme;

import com.formdev.flatlaf.FlatLaf;

import javax.swing.UIManager;
import javax.swing.plaf.ColorUIResource;
import java.awt.Color;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.util.Arrays;
import java.util.Map;

// Токены дизайн-системы (DS §2) и настройка FlatLaf.
public final class Theme {
    public static final Color CANVAS = new Color(0xF7F8FA);
    public static final Color SURFACE = Color.WHITE;
    public static final Color BORDER = new Color(0xE5E7EB);
    public static final Color SIDEBAR = new Color(0xF1F3F6);
    public static final Color SIDEBAR_HOVER = new Color(0xE9ECF1);
    public static final Color TEXT = new Color(0x1F2937);
    public static final Color TEXT_MUTED = new Color(0x6B7280);
    public static final Color ACCENT = new Color(0x2563EB);
    public static final Color ACCENT_SOFT = new Color(0xE8EFFD);
    public static final Color ROW_ALT = new Color(0xFAFBFC);
    public static final Color HIGHLIGHT = new Color(0xFEF3C7);

    // Семантика статусов: {текст, фон}.
    public static final Color[] OK = {new Color(0x15803D), new Color(0xDCFCE7)};
    public static final Color[] WARN = {new Color(0xB45309), new Color(0xFEF3C7)};
    public static final Color[] BAD = {new Color(0xB91C1C), new Color(0xFEE2E2)};
    public static final Color[] INFO = {new Color(0x1D4ED8), new Color(0xDBEAFE)};
    public static final Color[] DONE = {new Color(0x4B5563), new Color(0xF3F4F6)};

    // Отступы и скругления до масштаба (UiScale.px).
    public static final int PAD_PAGE = 20;
    public static final int PAD_CARD = 16;
    public static final int GAP_CARDS = 16;
    public static final int ARC_CONTROL = 8;
    public static final int ARC_CARD = 12;

    private static final String FONT = "Segoe UI";
    private static final String FONT_SEMIBOLD = "Segoe UI Semibold";
    private static boolean semiboldAvailable;

    private Theme() {
    }

    // Вызывается до FlatLightLaf.setup(): шрифт по умолчанию Segoe UI 13 в синтаксисе FlatLaf.
    // FlatLaf сам применяет масштаб и, если Segoe UI нет в системе, оставляет свой шрифт по умолчанию.
    public static void preSetup() {
        FlatLaf.setGlobalExtraDefaults(Map.of("defaultFont", "13 \"" + FONT + "\""));
    }

    // Вызывается сразу после FlatLightLaf.setup().
    public static void install() {
        semiboldAvailable = Arrays.asList(
                GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()).contains(FONT_SEMIBOLD);

        UIManager.put("Button.arc", ARC_CONTROL);
        UIManager.put("Component.arc", ARC_CONTROL);
        UIManager.put("TextComponent.arc", ARC_CONTROL);
        UIManager.put("Component.focusColor", res(ACCENT));
        UIManager.put("Component.borderColor", res(BORDER));
        UIManager.put("Panel.background", res(CANVAS));
        UIManager.put("Label.foreground", res(TEXT));

        UIManager.put("Table.rowHeight", 32);
        UIManager.put("Table.showVerticalLines", false);
        UIManager.put("Table.showHorizontalLines", true);
        UIManager.put("Table.gridColor", res(BORDER));
        UIManager.put("Table.alternateRowColor", res(ROW_ALT));
        UIManager.put("Table.selectionBackground", res(ACCENT_SOFT));
        UIManager.put("Table.selectionForeground", res(TEXT));
        UIManager.put("Table.selectionInactiveBackground", res(ACCENT_SOFT));
        UIManager.put("Table.selectionInactiveForeground", res(TEXT));
        UIManager.put("Table.foreground", res(TEXT));
        UIManager.put("TableHeader.height", 32);
        UIManager.put("TableHeader.background", res(SURFACE));
        UIManager.put("TableHeader.foreground", res(TEXT_MUTED));
        UIManager.put("TableHeader.separatorColor", res(SURFACE));
        UIManager.put("TableHeader.bottomSeparatorColor", res(BORDER));
        UIManager.put("TabbedPane.background", res(CANVAS));
        UIManager.put("TabbedPane.underlineColor", res(ACCENT));
    }

    public static Font font(int size) {
        return UiScale.font(UIManager.getFont("defaultFont").deriveFont(Font.PLAIN, size));
    }

    public static Font semibold(int size) {
        Font base = semiboldAvailable ? new Font(FONT_SEMIBOLD, Font.PLAIN, size)
                : UIManager.getFont("defaultFont").deriveFont(Font.BOLD, size);
        return UiScale.font(base);
    }

    // Заголовок страницы 20, заголовок карточки 15, текст 13, подписи 12 (DS §2).
    public static Font pageTitleFont() {
        return semibold(20);
    }

    public static Font cardTitleFont() {
        return semibold(15);
    }

    public static Font bodyFont() {
        return font(13);
    }

    public static Font smallFont() {
        return font(12);
    }

    public static Color[] status(String code) {
        return switch (code == null ? "" : code) {
            case "OK" -> OK;
            case "WARN" -> WARN;
            case "BAD" -> BAD;
            case "INFO" -> INFO;
            default -> DONE;
        };
    }

    private static ColorUIResource res(Color c) {
        return new ColorUIResource(c);
    }
}
