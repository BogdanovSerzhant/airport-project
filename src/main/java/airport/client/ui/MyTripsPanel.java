package airport.client.ui;

import airport.client.api.ApiClient;
import airport.client.api.UiAsync;
import airport.common.Times;
import airport.common.dto.BookingView;
import airport.common.dto.CancelResult;
import airport.common.dto.FareView;
import airport.common.dto.FlightDetails;
import airport.common.dto.SeatChangeRequest;
import com.google.gson.reflect.TypeToken;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.event.HierarchyEvent;
import java.time.format.DateTimeFormatter;
import java.util.List;

// «Мои поездки»: карточки броней пассажира с отменой и сменой места.
public class MyTripsPanel extends JPanel {
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");

    private final JPanel list = new JPanel();
    private final JButton refreshButton = new JButton("Обновить");

    public MyTripsPanel() {
        setLayout(new BorderLayout());
        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT));
        top.add(refreshButton);
        add(top, BorderLayout.NORTH);
        list.setLayout(new BoxLayout(list, BoxLayout.Y_AXIS));
        JPanel wrap = new JPanel(new BorderLayout());
        wrap.add(list, BorderLayout.NORTH);
        add(new JScrollPane(wrap), BorderLayout.CENTER);

        refreshButton.addActionListener(e -> refresh());
        // Брони меняются в других разделах (поиск), поэтому обновляем при каждом показе вкладки.
        addHierarchyListener(e -> {
            if ((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0 && isShowing()) {
                refresh();
            }
        });
    }

    private void refresh() {
        refreshButton.setEnabled(false);
        UiAsync.run(this,
                () -> ApiClient.get().get("/api/bookings/my", new TypeToken<List<BookingView>>() { }.getType()),
                (List<BookingView> bookings) -> showTrips(bookings),
                () -> refreshButton.setEnabled(true));
    }

    private void showTrips(List<BookingView> bookings) {
        list.removeAll();
        if (bookings.isEmpty()) {
            JLabel empty = new JLabel("Броней нет", JLabel.CENTER);
            empty.setBorder(BorderFactory.createEmptyBorder(40, 0, 0, 0));
            empty.setAlignmentX(CENTER_ALIGNMENT);
            list.add(empty);
        }
        for (BookingView b : bookings) {
            list.add(card(b));
        }
        list.revalidate();
        list.repaint();
    }

    private JPanel card(BookingView b) {
        JPanel card = new JPanel(new BorderLayout(10, 4));
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createEmptyBorder(6, 10, 0, 10),
                BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(Color.LIGHT_GRAY),
                        BorderFactory.createEmptyBorder(8, 10, 8, 10))));
        StringBuilder sb = new StringBuilder("<html><b>").append(b.pnr()).append("</b> · ")
                .append(b.flightNumber()).append(" · ").append(b.from()).append(" → ").append(b.to())
                .append("<br>Вылет ").append(Times.parse(b.departureTime()).format(DATE_TIME))
                .append(" · рейс: ").append(Labels.flightStatus(b.flightStatus()))
                .append("<br>").append(b.passengerName()).append(" · ").append(Labels.fare(b.fareCode()))
                .append(" · место ").append(b.seatNumber() == null ? "не выбрано" : b.seatNumber())
                .append("<br>Статус: <b>").append(Labels.bookingStatus(b.status())).append("</b> · итого ")
                .append(String.format("%.2f", b.total())).append(" BYN");
        if (b.refund() != null) {
            sb.append(" · возврат ").append(String.format("%.2f", b.refund())).append(" BYN");
        }
        if (b.checkInNote() != null && !b.checkInNote().isBlank()) {
            sb.append("<br><font color='#b45000'>").append(b.checkInNote()).append("</font>");
        }
        card.add(new JLabel(sb.append("</html>").toString()), BorderLayout.CENTER);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        // Task 13: сюда добавляются кнопки онлайн-регистрации и посадочного талона.
        if ("CONFIRMED".equals(b.status())) {
            JButton changeSeat = new JButton("Сменить место");
            JButton cancel = new JButton("Отменить");
            changeSeat.addActionListener(e -> changeSeat(b, changeSeat));
            cancel.addActionListener(e -> cancel(b, cancel));
            actions.add(changeSeat);
            actions.add(cancel);
        }
        card.add(actions, BorderLayout.EAST);
        return card;
    }

    private void changeSeat(BookingView b, JButton button) {
        String seat = SeatMapDialog.choose(SwingUtilities.getWindowAncestor(this), b.flightId(), b.cabinClass());
        if (seat == null || seat.equals(b.seatNumber())) {
            return;
        }
        button.setEnabled(false);
        UiAsync.run(this,
                () -> ApiClient.get().put("/api/bookings/" + b.id() + "/seat", new SeatChangeRequest(seat),
                        BookingView.class),
                v -> refresh(),
                () -> button.setEnabled(true));
    }

    // Сначала узнаём, возвратен ли тариф (в BookingView этого нет), затем спрашиваем подтверждение.
    private void cancel(BookingView b, JButton button) {
        button.setEnabled(false);
        UiAsync.run(this,
                () -> ApiClient.get().get("/api/flights/" + b.flightId(), FlightDetails.class),
                d -> {
                    boolean refundable = d.fares().stream()
                            .filter(f -> f.code().equals(b.fareCode())).findFirst()
                            .map(FareView::refundable).orElse(false);
                    String text = "Отменить бронь " + b.pnr() + "?"
                            + (refundable ? "\nБудет возвращено " + String.format("%.2f", b.total()) + " BYN."
                            : "\nДеньги не возвращаются.");
                    if (JOptionPane.showConfirmDialog(this, text, "Отмена брони", JOptionPane.YES_NO_OPTION,
                            JOptionPane.WARNING_MESSAGE) == JOptionPane.YES_OPTION) {
                        doCancel(b, button);
                    } else {
                        button.setEnabled(true);
                    }
                },
                ex -> {
                    button.setEnabled(true);
                    JOptionPane.showMessageDialog(this, ex.getMessage(), "Ошибка", JOptionPane.ERROR_MESSAGE);
                },
                null);
    }

    private void doCancel(BookingView b, JButton button) {
        UiAsync.run(this,
                () -> ApiClient.get().post("/api/bookings/" + b.id() + "/cancel", null, CancelResult.class),
                r -> {
                    JOptionPane.showMessageDialog(this, r.refund() > 0
                            ? "Бронь отменена. Возврат: " + String.format("%.2f", r.refund()) + " BYN"
                            : "Бронь отменена. Деньги не возвращаются.", "Отмена брони",
                            JOptionPane.INFORMATION_MESSAGE);
                    refresh();
                },
                ex -> {
                    button.setEnabled(true);
                    JOptionPane.showMessageDialog(this, ex.getMessage(), "Ошибка", JOptionPane.ERROR_MESSAGE);
                },
                null);
    }
}
