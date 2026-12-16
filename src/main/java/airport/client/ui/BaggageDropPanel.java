package airport.client.ui;

import airport.client.ui.theme.Card;
import airport.common.dto.BookingView;
import airport.common.dto.FareView;

import javax.swing.JPanel;

// «Сдача багажа»: приём багажа у пассажиров, уже прошедших регистрацию (без блока регистрации).
public class BaggageDropPanel extends CounterPanel {

    public BaggageDropPanel() {
        super("Сдача багажа", "Приём багажа у зарегистрированных пассажиров");
    }

    @Override
    protected void buildSections(JPanel sections, BookingView b, FareView fare) {
        if ("CHECKED_IN".equals(b.status())) {
            sections.add(new BaggageCard(this, b));
            return;
        }
        Card card = new Card();
        card.setContent(muted("Багаж принимают после регистрации. Статус брони: "
                + Labels.bookingStatus(b.status())));
        sections.add(card);
    }
}
