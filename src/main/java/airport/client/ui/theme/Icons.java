package airport.client.ui.theme;

import com.formdev.flatlaf.extras.FlatSVGIcon;

import java.awt.Color;
import java.awt.Component;

// SVG-иконки из resources/icons. Иконка рисуется цветом текста компонента (аналог currentColor).
public final class Icons {
    private Icons() {
    }

    public static FlatSVGIcon get(String name, int size) {
        FlatSVGIcon icon = new FlatSVGIcon("icons/" + name + ".svg", size, size);
        icon.setColorFilter(new FlatSVGIcon.ColorFilter((Component c, Color color) ->
                recolor(c == null ? Theme.TEXT_MUTED : c.getForeground(), color)));
        return icon;
    }

    public static FlatSVGIcon get(String name, int size, Color fixed) {
        FlatSVGIcon icon = new FlatSVGIcon("icons/" + name + ".svg", size, size);
        icon.setColorFilter(new FlatSVGIcon.ColorFilter(color -> recolor(fixed, color)));
        return icon;
    }

    private static Color recolor(Color target, Color original) {
        return new Color(target.getRed(), target.getGreen(), target.getBlue(), original.getAlpha());
    }
}
