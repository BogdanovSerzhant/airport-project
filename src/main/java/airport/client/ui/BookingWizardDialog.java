package airport.client.ui;

import airport.client.ClientMain;
import airport.client.api.ApiClient;
import airport.client.api.UiAsync;
import airport.client.ui.theme.UiScale;
import airport.common.Fees;
import airport.common.Times;
import airport.common.dto.BookingCreated;
import airport.common.dto.CreateBookingRequest;
import airport.common.dto.FareView;
import airport.common.dto.FlightDetails;
import airport.common.dto.FlightSearchResult;
import airport.common.dto.LoginResponse;
import airport.common.dto.PassengerRequest;
import airport.common.model.Passenger;
import com.google.gson.reflect.TypeToken;

import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.Window;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

// Мастер бронирования: [Пассажир (агент)] → Тариф → Место → Подтверждение. Гостю предлагается вход (§7.5).
public class BookingWizardDialog extends JDialog {
    private final FlightSearchResult flight;
    private final boolean agent;
    private final List<String> steps = new ArrayList<>();
    private final CardLayout cards = new CardLayout();
    private final JPanel body = new JPanel(cards);
    private final JButton backButton = new JButton("◄ Назад");
    private final JButton nextButton = new JButton("Далее ►");
    private final JButton confirmButton = new JButton("Подтвердить");

    private final DefaultListModel<Passenger> passengerModel = new DefaultListModel<>();
    private final JList<Passenger> passengerList = new JList<>(passengerModel);
    private final JTextField passengerQuery = new JTextField(20);
    private final JButton passengerSearchButton = new JButton("Найти");
    private final JButton newButton = new JButton("Новый пассажир");
    private final JPanel farePanel = new JPanel(new GridLayout(0, 1, 0, 6));
    private final ButtonGroup fareGroup = new ButtonGroup();
    private final JLabel seatLabel = new JLabel("Место не выбрано");
    private final JButton seatButton = new JButton("Выбрать место…");
    private final JButton noSeatButton = new JButton("Без выбора места");
    private final JLabel summary = new JLabel();

    private FlightDetails details;
    private FareView fare;
    private String seat;
    private String seatCabin;
    private int step;
    private boolean booked;

    private BookingWizardDialog(Window owner, FlightSearchResult flight, LoginResponse user) {
        super(owner, "Бронирование · " + flight.flightNumber(), ModalityType.APPLICATION_MODAL);
        this.flight = flight;
        this.agent = !"PASSENGER".equals(user.role());
        setLayout(new BorderLayout());

        JLabel header = new JLabel("<html><b>" + flight.flightNumber() + "</b> · " + flight.from() + " → "
                + flight.to() + " · " + Times.parse(flight.departureTime())
                .format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")) + "</html>");
        header.setBorder(BorderFactory.createEmptyBorder(8, 12, 8, 12));
        add(header, BorderLayout.NORTH);

        if (agent) {
            steps.add("passenger");
            body.add(buildPassengerStep(), "passenger");
        }
        steps.add("fare");
        body.add(new JScrollPane(farePanel), "fare");
        steps.add("seat");
        body.add(buildSeatStep(), "seat");
        steps.add("confirm");
        JPanel confirm = new JPanel(new BorderLayout());
        confirm.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        confirm.add(summary, BorderLayout.NORTH);
        body.add(confirm, "confirm");
        add(body, BorderLayout.CENTER);

        JButton cancel = new JButton("Отмена");
        cancel.addActionListener(e -> dispose());
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttons.add(cancel);
        buttons.add(backButton);
        buttons.add(nextButton);
        buttons.add(confirmButton);
        add(buttons, BorderLayout.SOUTH);

        backButton.addActionListener(e -> go(step - 1));
        nextButton.addActionListener(e -> next());
        confirmButton.addActionListener(e -> confirm());
        nextButton.setEnabled(false);
        setSize(640, 480);
        setLocationRelativeTo(owner);
        go(0);

        UiAsync.run(this,
                () -> ApiClient.get().get("/api/flights/" + flight.flightId(), FlightDetails.class),
                this::showFares,
                ex -> {
                    JOptionPane.showMessageDialog(this, ex.getMessage(), "Ошибка", JOptionPane.ERROR_MESSAGE);
                    dispose();
                },
                null);
    }

    // true, если бронь создана. Гость: открывается вход, после успеха — новое главное окно на поиске.
    public static boolean open(Window owner, FlightSearchResult flight, LoginResponse user) {
        if (user == null) {
            showGuestLogin(owner);
            return false;
        }
        BookingWizardDialog d = new BookingWizardDialog(owner, flight, user);
        d.setVisible(true);
        return d.booked;
    }

    private static void showGuestLogin(Window owner) {
        JDialog d = new JDialog(owner, "Вход для бронирования", java.awt.Dialog.ModalityType.APPLICATION_MODAL);
        d.setLayout(new BorderLayout());
        JLabel note = new JLabel("Чтобы забронировать рейс, войдите в систему", JLabel.CENTER);
        note.setBorder(BorderFactory.createEmptyBorder(10, 10, 0, 10));
        d.add(note, BorderLayout.NORTH);
        LoginForm form = new LoginForm(ClientMain::openMain);
        int pad = UiScale.px(16);
        form.setBorder(BorderFactory.createEmptyBorder(pad, pad, pad, pad));
        d.add(form, BorderLayout.CENTER);
        d.getRootPane().setDefaultButton(form.getLoginButton());
        d.pack();
        d.setLocationRelativeTo(owner);
        d.setVisible(true);
    }

    // ---- шаги ----

    private JPanel buildPassengerStep() {
        JPanel p = new JPanel(new BorderLayout(0, 6));
        p.setBorder(BorderFactory.createEmptyBorder(8, 12, 8, 12));
        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT));
        top.add(new JLabel("Фамилия или паспорт:"));
        top.add(passengerQuery);
        top.add(passengerSearchButton);
        top.add(newButton);
        p.add(top, BorderLayout.NORTH);
        passengerList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        passengerList.setCellRenderer((list, v, i, sel, foc) -> {
            JLabel l = new JLabel(v.getLastName() + " " + v.getFirstName() + " · паспорт " + v.getPassportNumber());
            l.setOpaque(true);
            l.setBorder(BorderFactory.createEmptyBorder(3, 6, 3, 6));
            if (sel) {
                l.setBackground(list.getSelectionBackground());
                l.setForeground(list.getSelectionForeground());
            }
            return l;
        });
        p.add(new JScrollPane(passengerList), BorderLayout.CENTER);
        passengerSearchButton.addActionListener(e -> searchPassengers());
        passengerQuery.addActionListener(e -> searchPassengers());
        newButton.addActionListener(e -> newPassenger());
        passengerList.addListSelectionListener(e -> updateButtons());
        return p;
    }

    private void searchPassengers() {
        String q = passengerQuery.getText().trim();
        if (q.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Введите фамилию или номер паспорта", "Пассажир",
                    JOptionPane.WARNING_MESSAGE);
            return;
        }
        passengerSearchButton.setEnabled(false);
        UiAsync.run(this,
                () -> ApiClient.get().get("/api/passengers?query=" + ApiClient.enc(q),
                        new TypeToken<List<Passenger>>() { }.getType()),
                (List<Passenger> found) -> {
                    passengerModel.clear();
                    found.forEach(passengerModel::addElement);
                    if (found.isEmpty()) {
                        JOptionPane.showMessageDialog(this, "Пассажиры не найдены. Создайте нового.", "Пассажир",
                                JOptionPane.INFORMATION_MESSAGE);
                    } else {
                        passengerList.setSelectedIndex(0);
                    }
                },
                () -> passengerSearchButton.setEnabled(true));
    }

    private void newPassenger() {
        JTextField first = new JTextField(18);
        JTextField last = new JTextField(18);
        JTextField passport = new JTextField(18);
        JTextField phone = new JTextField(18);
        JTextField email = new JTextField(18);
        JPanel form = new JPanel(new GridBagLayout());
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(4, 4, 4, 4);
        g.fill = GridBagConstraints.HORIZONTAL;
        String[] labels = {"Имя:", "Фамилия:", "Паспорт:", "Телефон:", "Email:"};
        JTextField[] fields = {first, last, passport, phone, email};
        for (int i = 0; i < labels.length; i++) {
            g.gridy = i;
            g.gridx = 0;
            form.add(new JLabel(labels[i]), g);
            g.gridx = 1;
            form.add(fields[i], g);
        }
        if (JOptionPane.showConfirmDialog(this, form, "Новый пассажир", JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) {
            return;
        }
        PassengerRequest req = new PassengerRequest(first.getText().trim(), last.getText().trim(),
                passport.getText().trim(), phone.getText().trim(), email.getText().trim());
        nextButton.setEnabled(false);
        newButton.setEnabled(false);
        UiAsync.run(this,
                () -> ApiClient.get().post("/api/passengers", req, Passenger.class),
                p -> {
                    passengerModel.addElement(p);
                    passengerList.setSelectedIndex(passengerModel.size() - 1);
                },
                () -> {
                    newButton.setEnabled(true);
                    updateButtons();
                });
    }

    private void showFares(FlightDetails d) {
        details = d;
        farePanel.removeAll();
        for (FareView f : d.fares()) {
            int free = "BUSINESS".equals(f.cabinClass()) ? flight.freeBusiness() : flight.freeEconomy();
            JRadioButton rb = new JRadioButton("<html><b>" + f.name() + "</b> · " + Labels.cabin(f.cabinClass())
                    + " · <b>" + money(f.price()) + " BYN</b><br>"
                    + "багаж " + f.checkedBags() + " × " + f.bagMaxKg() + " кг, ручная кладь " + f.carryOnKg()
                    + " кг · выбор места " + (f.freeSeatChoice() ? "бесплатно" : "+" + money(Fees.SEAT_FEE) + " BYN")
                    + " · " + (f.refundable() ? "возврат возможен" : "деньги не возвращаются")
                    + (free > 0 ? "" : "<br><font color='red'>нет свободных мест</font>") + "</html>");
            rb.setEnabled(free > 0);
            rb.addActionListener(e -> {
                fare = f;
                updateButtons();
            });
            fareGroup.add(rb);
            farePanel.add(rb);
            if (fare == null && free > 0) {
                rb.setSelected(true);
                fare = f;
            }
        }
        farePanel.revalidate();
        farePanel.repaint();
        updateButtons();
    }

    private JPanel buildSeatStep() {
        JPanel p = new JPanel(new GridLayout(0, 1, 0, 8));
        p.setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));
        p.add(seatLabel);
        p.add(seatButton);
        p.add(noSeatButton);
        seatButton.addActionListener(e -> {
            String chosen = SeatMapDialog.choose(this, flight.flightId(), fare.cabinClass());
            if (chosen != null) {
                seat = chosen;
                seatCabin = fare.cabinClass();
                updateSeatLabel();
            }
        });
        noSeatButton.addActionListener(e -> {
            seat = null;
            updateSeatLabel();
        });
        return p;
    }

    private void updateSeatLabel() {
        seatLabel.setText(seat == null ? "Место не выбрано" : "Выбрано место " + seat
                + (fare != null && !fare.freeSeatChoice() ? " (+" + money(Fees.SEAT_FEE) + " BYN)" : ""));
    }

    // ---- навигация ----

    private void go(int target) {
        if (target < 0 || target >= steps.size()) {
            return;
        }
        step = target;
        String name = steps.get(step);
        if ("seat".equals(name) && seat != null && fare != null && !seatFitsFare()) {
            seat = null;
        }
        if ("seat".equals(name)) {
            updateSeatLabel();
        }
        if ("confirm".equals(name)) {
            summary.setText(summaryHtml());
        }
        cards.show(body, name);
        updateButtons();
    }

    // Выбранное место остаётся только в том же классе салона.
    private boolean seatFitsFare() {
        return seatCabin != null && seatCabin.equals(fare.cabinClass());
    }

    private void next() {
        go(step + 1);
    }

    private void updateButtons() {
        String name = steps.get(step);
        backButton.setEnabled(step > 0);
        boolean last = "confirm".equals(name);
        nextButton.setVisible(!last);
        confirmButton.setVisible(last);
        boolean ready = switch (name) {
            case "passenger" -> passengerList.getSelectedValue() != null;
            case "fare" -> fare != null && details != null;
            default -> true;
        };
        nextButton.setEnabled(ready);
    }

    private String summaryHtml() {
        double fee = seat != null && !fare.freeSeatChoice() ? Fees.SEAT_FEE : 0;
        StringBuilder sb = new StringBuilder("<html>");
        if (agent) {
            Passenger p = passengerList.getSelectedValue();
            sb.append("Пассажир: <b>").append(p.getLastName()).append(' ').append(p.getFirstName()).append("</b><br>");
        }
        sb.append("Рейс: <b>").append(flight.flightNumber()).append("</b> ").append(flight.from()).append(" → ")
                .append(flight.to()).append("<br>")
                .append("Тариф: <b>").append(fare.name()).append("</b> (").append(Labels.cabin(fare.cabinClass()))
                .append(")<br>")
                .append("Место: <b>").append(seat == null ? "не выбрано" : seat).append("</b><br><br>")
                .append("Тариф ").append(money(fare.price()));
        if (fee > 0) {
            sb.append(" + выбор места ").append(money(fee));
        }
        sb.append(" BYN = итого <b>").append(money(fare.price() + fee)).append(" BYN</b>");
        if (!fare.refundable()) {
            sb.append("<br><font color='red'>Деньги при отмене не возвращаются.</font>");
        }
        return sb.append("</html>").toString();
    }

    private void confirm() {
        CreateBookingRequest req = new CreateBookingRequest(flight.flightId(), fare.code(), seat,
                agent ? passengerList.getSelectedValue().getId() : null);
        confirmButton.setEnabled(false);
        backButton.setEnabled(false);
        UiAsync.run(this,
                () -> ApiClient.get().post("/api/bookings", req, BookingCreated.class),
                created -> {
                    booked = true;
                    JOptionPane.showMessageDialog(this, "Бронь создана. Код брони: " + created.pnr()
                            + "\nМесто: " + (created.seatNumber() == null ? "не выбрано" : created.seatNumber())
                            + "\nТариф " + money(created.farePrice()) + " + место " + money(created.seatFee())
                            + " = итого " + money(created.total()) + " BYN",
                            "Бронирование", JOptionPane.INFORMATION_MESSAGE);
                    dispose();
                },
                null,
                () -> {
                    if (!booked) {
                        confirmButton.setEnabled(true);
                        backButton.setEnabled(true);
                    }
                });
    }

    private static String money(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.format("%.2f", v);
    }
}
