package airport.client.ui;

import airport.client.api.ApiClient;
import airport.client.api.UiAsync;
import airport.client.ui.theme.Buttons;
import airport.client.ui.theme.Card;
import airport.client.ui.theme.EmptyState;
import airport.client.ui.theme.FlightStrip;
import airport.client.ui.theme.Icons;
import airport.client.ui.theme.ListPanel;
import airport.client.ui.theme.PageHeader;
import airport.client.ui.theme.Theme;
import airport.client.ui.theme.UiScale;
import airport.common.Times;
import airport.common.dto.BookingView;
import airport.common.dto.CancelResult;
import airport.common.dto.FareView;
import airport.common.dto.FlightDetails;
import airport.common.dto.SeatChangeRequest;
import com.google.gson.reflect.TypeToken;
import net.miginfocom.swing.MigLayout;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.event.HierarchyEvent;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

// «Мои поездки»: по полосе рейса на бронь (код брони, место, статус, действия справа), отмена и смена места.
public class MyTripsPanel extends JPanel {
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private final Runnable onFindFlight;
    private final ListPanel content = new ListPanel(new MigLayout("insets 0, fillx, wrap 1, gap 0 12", "[grow]"));
    private final JButton refreshButton = Buttons.secondary("Обновить");

    // onFindFlight — переход к поиску из пустого состояния.
    public MyTripsPanel(Runnable onFindFlight) {
        this.onFindFlight = onFindFlight;
        setLayout(new BorderLayout());
        setOpaque(false);
        refreshButton.setIcon(Icons.get("refresh", 16));
        PageHeader header = new PageHeader("Мои поездки", "Ваши брони: смена места и отмена");
        header.addAction(refreshButton);
        add(header, BorderLayout.NORTH);
        add(content.scroll(), BorderLayout.CENTER);

        refreshButton.addActionListener(e -> refresh());
        // Брони меняются в других разделах (поиск), поэтому обновляем при каждом показе раздела.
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
                ex -> show(new EmptyState("ticket", ex.getMessage(), "Обновить", this::refresh)),
                () -> refreshButton.setEnabled(true));
    }

    private void showTrips(List<BookingView> bookings) {
        if (bookings.isEmpty()) {
            show(new EmptyState("ticket", "Броней пока нет", "Найти рейс", onFindFlight));
            return;
        }
        JPanel list = new JPanel(new MigLayout("insets 0, fillx, wrap 1, gap 0", "[grow,fill]"));
        list.setOpaque(false);
        for (int i = 0; i < bookings.size(); i++) {
            JPanel trip = trip(bookings.get(i));
            if (i > 0) {
                trip.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.BORDER));
            }
            list.add(trip);
        }
        Card card = new Card();
        int pad = UiScale.px(Theme.PAD_CARD);
        card.setBorder(BorderFactory.createEmptyBorder(UiScale.px(4), pad, UiScale.px(4), pad));
        card.setContent(list);
        content.removeAll();
        content.add(card, "growx");
        content.revalidate();
        content.repaint();
    }

    private void show(JComponent state) {
        content.removeAll();
        content.add(state, "growx, gaptop 40");
        content.revalidate();
        content.repaint();
    }

    // Полоса рейса с плашкой статуса брони и действиями; ниже — код брони, место, тариф и сумма.
    private JPanel trip(BookingView b) {
        LocalDateTime dep = Times.parse(b.departureTime());
        LocalDateTime arr = Times.parse(b.arrivalTime());
        FlightStrip strip = new FlightStrip(dep.format(CLOCK), arr.format(CLOCK), b.from(), b.to(),
                b.flightNumber(), dep.format(DATE), Labels.bookingStatus(b.status()),
                Labels.bookingStatusCode(b.status()));
        // Task 13: сюда добавляются кнопки онлайн-регистрации и посадочного талона.
        if ("CONFIRMED".equals(b.status())) {
            JButton changeSeat = Buttons.secondary("Сменить место");
            JButton cancel = Buttons.danger("Отменить");
            changeSeat.addActionListener(e -> changeSeat(b, changeSeat));
            cancel.addActionListener(e -> cancel(b, cancel));
            JPanel actions = new JPanel(new MigLayout("insets 0, gap 8", "", "[center]"));
            actions.setOpaque(false);
            actions.add(changeSeat);
            actions.add(cancel);
            strip.setTrailing(actions);
        }

        StringBuilder sb = new StringBuilder(b.passengerName()).append(", код брони ").append(b.pnr())
                .append(", место ").append(b.seatNumber() == null ? "не выбрано" : b.seatNumber())
                .append(", ").append(Labels.fare(b.fareCode()))
                .append(", итого ").append(String.format("%.2f", b.total())).append(" BYN");
        if (b.refund() != null) {
            sb.append(", возврат ").append(String.format("%.2f", b.refund())).append(" BYN");
        }
        if (!"SCHEDULED".equals(b.flightStatus())) {
            sb.append(", рейс: ").append(Labels.flightStatus(b.flightStatus()).toLowerCase());
        }
        JPanel trip = new JPanel(new MigLayout("insets 0 0 12 0, fillx, wrap 1, gap 0 4", "[grow,fill]"));
        trip.setOpaque(false);
        trip.add(strip);
        trip.add(muted(sb.toString()));
        if (b.checkInNote() != null && !b.checkInNote().isBlank()) {
            trip.add(muted(b.checkInNote()));
        }
        return trip;
    }

    private static JLabel muted(String text) {
        JLabel l = new JLabel(text);
        l.setFont(Theme.smallFont());
        l.setForeground(Theme.TEXT_MUTED);
        return l;
    }

    private void changeSeat(BookingView b, JButton button) {
        String seat = SeatMapDialog.choose(SwingUtilities.getWindowAncestor(this), b.flightId(), b.cabinClass(),
                b.seatNumber());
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
