package airport.client.ui;

import airport.client.ui.theme.Buttons;
import airport.client.ui.theme.Card;
import airport.client.ui.theme.Dialogs;
import airport.client.ui.theme.Theme;
import airport.client.ui.theme.UiScale;
import airport.common.dto.LoadSheet;
import net.miginfocom.swing.MigLayout;

import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.Window;

// «Ведомость загрузки»: сколько пассажиров и багажа на рейсе и вместимость салонов.
public class LoadSheetDialog extends JDialog {

    private LoadSheetDialog(Window owner, String flightTitle, LoadSheet s) {
        super(owner, "Ведомость загрузки", ModalityType.APPLICATION_MODAL);
        JPanel body = new JPanel(new MigLayout("insets 0, fillx, wrap 1, gap 0 16", "[grow,fill]"));
        body.setOpaque(false);

        JLabel title = new JLabel(flightTitle);
        title.setFont(Theme.pageTitleFont());

        JPanel passengers = grid();
        passengers.add(tile("Забронировано", String.valueOf(s.booked())));
        passengers.add(tile("Зарегистрировано", String.valueOf(s.checkedIn())));
        passengers.add(tile("На борту", String.valueOf(s.boarded())));
        passengers.add(tile("Не явились", String.valueOf(s.noShow())));
        Card passengersCard = new Card("Пассажиры");
        passengersCard.setContent(passengers);

        JPanel other = grid();
        other.add(tile("Багаж, мест", String.valueOf(s.bagsCount())));
        other.add(tile("Багаж, вес", kg(s.bagsKg())));
        other.add(tile("Вместимость, эконом", String.valueOf(s.capacityEconomy())));
        other.add(tile("Вместимость, бизнес", String.valueOf(s.capacityBusiness())));
        Card otherCard = new Card("Багаж и салон");
        otherCard.setContent(other);

        JButton close = Buttons.secondary("Закрыть");
        close.addActionListener(e -> dispose());
        JPanel buttons = new JPanel(new MigLayout("insets 0", "push[]"));
        buttons.setOpaque(false);
        buttons.add(close);

        body.add(title);
        body.add(passengersCard, "wmin " + UiScale.px(560) + "px");
        body.add(otherCard);
        setContentPane(Dialogs.content(body, buttons));
        getRootPane().setDefaultButton(close);
        Dialogs.fitToScreen(this);
    }

    public static void show(Window owner, String flightTitle, LoadSheet sheet) {
        new LoadSheetDialog(owner, flightTitle, sheet).setVisible(true);
    }

    private static JPanel grid() {
        JPanel p = new JPanel(new MigLayout("insets 0, fillx, gap 16 0", "[grow,fill][grow,fill][grow,fill][grow,fill]"));
        p.setOpaque(false);
        return p;
    }

    private static JPanel tile(String caption, String value) {
        JPanel t = new JPanel(new MigLayout("insets 0, wrap 1, gap 0 2", "[grow,fill]"));
        t.setOpaque(false);
        JLabel c = new JLabel(caption);
        c.setFont(Theme.smallFont());
        c.setForeground(Theme.TEXT_MUTED);
        JLabel v = new JLabel(value);
        v.setFont(Theme.semibold(20));
        t.add(c);
        t.add(v);
        return t;
    }

    private static String kg(double v) {
        return (v == Math.rint(v) ? String.valueOf((long) v) : String.format("%.1f", v).replace('.', ',')) + " кг";
    }
}
