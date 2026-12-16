package airport.client.ui;

import airport.client.api.ApiClient;
import airport.client.api.UiAsync;
import airport.client.ui.theme.Buttons;
import airport.client.ui.theme.Card;
import airport.client.ui.theme.Theme;
import airport.common.dto.BoardingPassDto;
import airport.common.dto.BookingView;
import airport.common.dto.CheckInRequest;
import airport.common.dto.FareView;
import net.miginfocom.swing.MigLayout;

import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

// «Стойка регистрации»: поиск брони, регистрация с проверкой документа, приём багажа, посадочный талон.
public class CheckInCounterPanel extends CounterPanel {

    public CheckInCounterPanel() {
        super("Стойка регистрации", "Регистрация пассажира, приём багажа и посадочный талон");
    }

    @Override
    protected void buildSections(JPanel sections, BookingView b, FareView fare) {
        boolean registered = "CHECKED_IN".equals(b.status());
        if ("CONFIRMED".equals(b.status())) {
            sections.add(checkInCard(b));
        } else if (!registered) {
            sections.add(note("Регистрация недоступна: бронь в статусе «" + Labels.bookingStatus(b.status()) + "»"));
        }
        if (registered) {
            sections.add(new BaggageCard(this, b));
            JButton pass = Buttons.secondary("Посадочный талон");
            pass.addActionListener(e -> showBoardingPass(b, pass));
            JPanel passRow = new JPanel(new MigLayout("insets 0", "push[]"));
            passRow.setOpaque(false);
            passRow.add(pass);
            sections.add(passRow);
        }
    }

    private Card checkInCard(BookingView b) {
        Card card = new Card("Регистрация");
        if (!b.checkInAvailable()) {
            card.setContent(muted(b.checkInNote() == null ? "Регистрация на этот рейс недоступна" : b.checkInNote()));
            return card;
        }
        String[] seat = {b.seatNumber()};
        JCheckBox docBox = new JCheckBox("Документ проверен");
        docBox.setOpaque(false);
        JLabel seatLabel = new JLabel();
        seatLabel.setFont(Theme.semibold(13));
        showSeat(seatLabel, seat[0]);
        JButton changeSeat = Buttons.secondary("Сменить");
        JButton register = Buttons.primary("Зарегистрировать");
        register.setEnabled(false);
        docBox.addActionListener(e -> register.setEnabled(docBox.isSelected()));
        changeSeat.addActionListener(e -> {
            String chosen = SeatMapDialog.choose(SwingUtilities.getWindowAncestor(this), b.flightId(),
                    b.cabinClass(), seat[0]);
            if (chosen != null) {
                seat[0] = chosen;
                showSeat(seatLabel, chosen);
            }
        });
        register.addActionListener(e -> {
            register.setEnabled(false);
            changeSeat.setEnabled(false);
            CheckInRequest request = new CheckInRequest("COUNTER", seat[0], docBox.isSelected());
            UiAsync.run(this,
                    () -> ApiClient.get().post("/api/bookings/" + b.id() + "/check-in", request,
                            BoardingPassDto.class),
                    pass -> {
                        reload();
                        BoardingPassDialog.show(SwingUtilities.getWindowAncestor(this), pass);
                    },
                    ex -> {
                        register.setEnabled(docBox.isSelected());
                        changeSeat.setEnabled(true);
                        javax.swing.JOptionPane.showMessageDialog(this, ex.getMessage(), "Ошибка",
                                javax.swing.JOptionPane.ERROR_MESSAGE);
                    },
                    null);
        });

        JPanel row = new JPanel(new MigLayout("insets 0, fillx, gap 12", "[][]16[]push[]", "[center]"));
        row.setOpaque(false);
        row.add(docBox);
        row.add(seatLabel);
        row.add(changeSeat);
        row.add(register);
        card.setContent(row);
        return card;
    }

    private static void showSeat(JLabel label, String seat) {
        label.setText("Место: " + (seat == null ? "назначится автоматически" : seat));
    }

    private void showBoardingPass(BookingView b, JButton button) {
        button.setEnabled(false);
        UiAsync.run(this,
                () -> ApiClient.get().get("/api/bookings/" + b.id() + "/boarding-pass", BoardingPassDto.class),
                pass -> BoardingPassDialog.show(SwingUtilities.getWindowAncestor(this), pass),
                () -> button.setEnabled(true));
    }

    private static Card note(String text) {
        Card card = new Card();
        card.setContent(muted(text));
        return card;
    }
}
