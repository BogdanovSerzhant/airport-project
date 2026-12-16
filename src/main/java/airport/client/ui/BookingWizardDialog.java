package airport.client.ui;

import airport.client.ClientMain;
import airport.client.api.ApiClient;
import airport.client.api.UiAsync;
import airport.client.ui.theme.Buttons;
import airport.client.ui.theme.Card;
import airport.client.ui.theme.FlightStrip;
import airport.client.ui.theme.Forms;
import airport.client.ui.theme.Motion;
import airport.client.ui.theme.Theme;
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
import net.miginfocom.swing.MigLayout;

import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JLayer;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.plaf.LayerUI;
import java.awt.AlphaComposite;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Window;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

// Мастер бронирования: [Пассажир (агент)] → Тариф → Место → Подтверждение. Гостю предлагается вход (§7.5).
// Сверху полоса рейса и «Шаг N из M», шаги — карточки, стоимость — отдельная карточка внизу.
public class BookingWizardDialog extends JDialog {
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final Map<String, String> STEP_NAMES = Map.of(
            "passenger", "пассажир", "fare", "тариф", "seat", "место", "confirm", "подтверждение");

    private final FlightSearchResult flight;
    private final boolean agent;
    private final List<String> steps = new ArrayList<>();
    private final CardLayout cards = new CardLayout();
    private final JPanel body = new JPanel(cards);
    private final StepSlide slide = new StepSlide();
    private final JLayer<JComponent> stepLayer = new JLayer<>(body, slide);
    private final JLabel stepLabel = new JLabel();
    private final JButton backButton = Buttons.secondary("Назад");
    private final JButton nextButton = Buttons.primary("Далее");
    private final JButton confirmButton = Buttons.primary("Забронировать");

    private final DefaultListModel<Passenger> passengerModel = new DefaultListModel<>();
    private final JList<Passenger> passengerList = new JList<>(passengerModel);
    private final JTextField passengerQuery = Forms.placeholder(new JTextField(20), "Фамилия или номер паспорта");
    private final JButton passengerSearchButton = Buttons.secondary("Найти");
    private final JButton newButton = Buttons.secondary("Новый пассажир");
    private final JPanel farePanel = new JPanel(new MigLayout("insets 0, fillx, wrap 1, gap 0", "[grow,fill]"));
    private final ButtonGroup fareGroup = new ButtonGroup();
    private final JLabel seatLabel = new JLabel("Место не выбрано");
    private final JLabel seatFeeNote = muted(" ");
    private final JButton seatButton = Buttons.secondary("Выбрать на схеме");
    private final JButton noSeatButton = Buttons.secondary("Без выбора места");
    private final JPanel summary = Forms.panel();
    private final JPanel cost = new JPanel(new MigLayout("insets 0, fillx, gap 12 4", "[grow][right]"));

    private FlightDetails details;
    private FareView fare;
    private String seat;
    private String seatCabin;
    private int step;
    private boolean booked;

    private BookingWizardDialog(Window owner, FlightSearchResult flight, LoginResponse user) {
        super(owner, "Бронирование рейса " + flight.flightNumber(), ModalityType.APPLICATION_MODAL);
        this.flight = flight;
        this.agent = !"PASSENGER".equals(user.role());

        int pad = UiScale.px(Theme.PAD_PAGE);
        JPanel root = new JPanel(new BorderLayout(0, UiScale.px(12)));
        root.setBorder(BorderFactory.createEmptyBorder(pad, pad, pad, pad));

        JPanel top = new JPanel(new MigLayout("insets 0, fillx, wrap 1, gap 0 16", "[grow,fill]"));
        top.setOpaque(false);
        Card flightCard = new Card();
        flightCard.setBorder(BorderFactory.createEmptyBorder(UiScale.px(4), UiScale.px(Theme.PAD_CARD),
                UiScale.px(4), UiScale.px(Theme.PAD_CARD)));
        flightCard.setContent(flightStrip());
        top.add(flightCard);
        stepLabel.setFont(Theme.cardTitleFont());
        top.add(stepLabel);
        root.add(top, BorderLayout.NORTH);

        if (agent) {
            steps.add("passenger");
            body.add(stepCard(buildPassengerStep()), "passenger");
        }
        steps.add("fare");
        JScrollPane fareScroll = new JScrollPane(farePanel);
        fareScroll.setBorder(BorderFactory.createEmptyBorder());
        fareScroll.getViewport().setOpaque(false);
        fareScroll.setOpaque(false);
        farePanel.setOpaque(false);
        farePanel.add(muted("Загрузка тарифов…"));
        body.add(stepCard(fareScroll), "fare");
        steps.add("seat");
        body.add(stepCard(buildSeatStep()), "seat");
        steps.add("confirm");
        body.add(stepCard(summary), "confirm");
        body.setOpaque(false);
        root.add(stepLayer, BorderLayout.CENTER);

        JPanel south = new JPanel(new MigLayout("insets 0, fillx, wrap 1, gap 0 16", "[grow,fill]"));
        south.setOpaque(false);
        Card costCard = new Card("Стоимость");
        cost.setOpaque(false);
        costCard.setContent(cost);
        south.add(costCard);
        JButton cancel = Buttons.secondary("Отмена");
        cancel.addActionListener(e -> dispose());
        JPanel buttons = new JPanel(new MigLayout("insets 0, gap 8", "push[][][][]"));
        buttons.setOpaque(false);
        buttons.add(cancel);
        buttons.add(backButton);
        buttons.add(nextButton, "hidemode 3");
        buttons.add(confirmButton, "hidemode 3");
        south.add(buttons);
        root.add(south, BorderLayout.SOUTH);
        setContentPane(root);

        backButton.addActionListener(e -> go(step - 1));
        nextButton.addActionListener(e -> go(step + 1));
        confirmButton.addActionListener(e -> confirm());
        nextButton.setEnabled(false);
        UiScale.sizeToScreen(this, 0.75);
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

    @Override
    public void removeNotify() {
        slide.cancel();
        super.removeNotify();
    }

    private FlightStrip flightStrip() {
        LocalDateTime dep = Times.parse(flight.departureTime());
        LocalDateTime arr = Times.parse(flight.arrivalTime());
        boolean scheduled = "SCHEDULED".equals(flight.status());
        return new FlightStrip(dep.format(CLOCK), arr.format(CLOCK), flight.from(), flight.to(),
                flight.flightNumber(), dep.format(DATE), scheduled ? null : Labels.flightStatus(flight.status()),
                Labels.flightStatusCode(flight.status()));
    }

    private static Card stepCard(JComponent content) {
        Card card = new Card();
        card.setContent(content);
        return card;
    }

    // ---- шаги ----

    private JPanel buildPassengerStep() {
        JPanel p = new JPanel(new MigLayout("insets 0, fill, gap 8 12", "[grow,fill][][]", "[][grow,fill]"));
        p.setOpaque(false);
        p.add(passengerQuery);
        p.add(passengerSearchButton);
        p.add(newButton, "wrap");
        passengerList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        passengerList.setSelectionBackground(Theme.ACCENT_SOFT);
        passengerList.setSelectionForeground(Theme.TEXT);
        passengerList.setCellRenderer((list, v, i, sel, foc) -> {
            JLabel l = new JLabel(v.getLastName() + " " + v.getFirstName() + ", паспорт " + v.getPassportNumber());
            l.setOpaque(true);
            l.setBorder(BorderFactory.createEmptyBorder(UiScale.px(6), UiScale.px(8), UiScale.px(6), UiScale.px(8)));
            l.setBackground(sel ? list.getSelectionBackground() : list.getBackground());
            l.setForeground(sel ? list.getSelectionForeground() : list.getForeground());
            return l;
        });
        JScrollPane scroll = new JScrollPane(passengerList);
        scroll.setBorder(BorderFactory.createLineBorder(Theme.BORDER));
        p.add(scroll, "span 3");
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
                        JOptionPane.showMessageDialog(this, "Пассажиры не найдены. Создайте нового", "Пассажир",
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
        JTextField passport = Forms.placeholder(new JTextField(18), "Серия и номер");
        JTextField phone = Forms.placeholder(new JTextField(18), "+375 29 000-00-00");
        JTextField email = Forms.placeholder(new JTextField(18), "name@example.com");
        JPanel form = Forms.panel();
        Forms.row(form, "Имя", first);
        Forms.row(form, "Фамилия", last);
        Forms.row(form, "Паспорт", passport);
        Forms.row(form, "Телефон", phone);
        Forms.row(form, "Email", email);
        String[] options = {"Создать пассажира", "Отмена"};
        if (JOptionPane.showOptionDialog(this, form, "Новый пассажир", JOptionPane.DEFAULT_OPTION,
                JOptionPane.PLAIN_MESSAGE, null, options, options[0]) != 0) {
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

    // Тариф — строка: переключатель с названием, цена справа, правила строкой ниже. Щелчок по строке выбирает тариф.
    private void showFares(FlightDetails d) {
        details = d;
        farePanel.removeAll();
        for (int i = 0; i < d.fares().size(); i++) {
            FareView f = d.fares().get(i);
            int free = "BUSINESS".equals(f.cabinClass()) ? flight.freeBusiness() : flight.freeEconomy();
            JRadioButton rb = new JRadioButton(f.name());
            rb.setFont(Theme.semibold(13));
            rb.setOpaque(false);
            rb.setEnabled(free > 0);
            rb.addActionListener(e -> {
                fare = f;
                if (seat != null && !seatFitsFare()) {
                    seat = null;
                }
                updateButtons();
                updateCost();
            });
            fareGroup.add(rb);
            JLabel price = new JLabel(money(f.price()) + " BYN");
            price.setFont(Theme.semibold(13));
            String rules = Labels.cabin(f.cabinClass()) + ", багаж " + f.checkedBags() + " × " + f.bagMaxKg()
                    + " кг, ручная кладь " + f.carryOnKg() + " кг, выбор места "
                    + (f.freeSeatChoice() ? "бесплатно" : money(Fees.SEAT_FEE) + " BYN") + ", "
                    + (f.refundable() ? "возврат возможен" : "деньги не возвращаются")
                    + (free > 0 ? "" : ". Нет свободных мест");

            JPanel row = new JPanel(new MigLayout("insets 10 0 10 0, fillx, gap 8 2", "[grow][right]", "[][]"));
            row.setOpaque(false);
            if (i > 0) {
                row.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.BORDER));
            }
            row.add(rb, "cell 0 0");
            row.add(price, "cell 1 0");
            row.add(muted(rules), "cell 0 1, span 2, gapleft 26");
            row.addMouseListener(new MouseAdapter() {
                @Override
                public void mouseReleased(MouseEvent e) {
                    if (rb.isEnabled() && !rb.isSelected()) {
                        rb.doClick();
                    }
                }
            });
            farePanel.add(row);
            if (fare == null && free > 0) {
                rb.setSelected(true);
                fare = f;
            }
        }
        farePanel.revalidate();
        farePanel.repaint();
        updateButtons();
        updateCost();
    }

    private JPanel buildSeatStep() {
        JPanel p = new JPanel(new MigLayout("insets 0, gap 8 8", "[][]", "[][]12[]"));
        p.setOpaque(false);
        seatLabel.setFont(Theme.semibold(13));
        p.add(seatLabel, "span 2, wrap");
        p.add(seatFeeNote, "span 2, wrap");
        p.add(seatButton);
        p.add(noSeatButton);
        seatButton.addActionListener(e -> {
            String chosen = SeatMapDialog.choose(this, flight.flightId(), fare.cabinClass(), seat);
            if (chosen != null) {
                seat = chosen;
                seatCabin = fare.cabinClass();
                updateSeat();
            }
        });
        noSeatButton.addActionListener(e -> {
            seat = null;
            updateSeat();
        });
        return p;
    }

    private void updateSeat() {
        seatLabel.setText(seat == null ? "Место не выбрано" : "Выбрано место " + seat);
        seatFeeNote.setText(fare == null ? " " : fare.freeSeatChoice()
                ? "Для тарифа «" + fare.name() + "» выбор места бесплатный"
                : "Для тарифа «" + fare.name() + "» выбор места стоит " + money(Fees.SEAT_FEE) + " BYN");
        noSeatButton.setEnabled(seat != null);
        updateCost();
    }

    // Карточка стоимости: тариф, плата за место, итого и предупреждение о невозвратном тарифе.
    private void updateCost() {
        cost.removeAll();
        if (fare == null) {
            cost.add(muted("Тариф не выбран"), "span 2");
        } else {
            double fee = seatFee();
            cost.add(new JLabel("Тариф «" + fare.name() + "»"));
            cost.add(new JLabel(money(fare.price()) + " BYN"), "wrap");
            if (fee > 0) {
                cost.add(new JLabel("Выбор места " + seat));
                cost.add(new JLabel(money(fee) + " BYN"), "wrap");
            }
            JLabel total = new JLabel("Итого");
            JLabel totalValue = new JLabel(money(fare.price() + fee) + " BYN");
            total.setFont(Theme.semibold(15));
            totalValue.setFont(Theme.semibold(15));
            cost.add(total, "gaptop 4");
            cost.add(totalValue, "gaptop 4, wrap");
            if (!fare.refundable()) {
                JLabel note = new JLabel("Деньги при отмене не возвращаются");
                note.setFont(Theme.smallFont());
                note.setForeground(Theme.BAD[0]);
                cost.add(note, "span 2");
            }
        }
        cost.revalidate();
        cost.repaint();
    }

    private double seatFee() {
        return seat != null && fare != null && !fare.freeSeatChoice() ? Fees.SEAT_FEE : 0;
    }

    private void updateSummary() {
        summary.removeAll();
        if (agent) {
            Passenger p = passengerList.getSelectedValue();
            Forms.row(summary, "Пассажир", new JLabel(p.getLastName() + " " + p.getFirstName()
                    + ", паспорт " + p.getPassportNumber()));
        }
        Forms.row(summary, "Рейс", new JLabel(flight.flightNumber() + ", " + flight.from() + " → " + flight.to()));
        Forms.row(summary, "Вылет", new JLabel(Times.parse(flight.departureTime())
                .format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm"))));
        Forms.row(summary, "Тариф", new JLabel(fare.name() + ", " + Labels.cabin(fare.cabinClass()).toLowerCase()));
        Forms.row(summary, "Место", new JLabel(seat == null ? "не выбрано" : seat));
        summary.revalidate();
        summary.repaint();
    }

    // ---- навигация ----

    // Новый шаг сдвигается на 12 px и проявляется; «Назад» — сдвиг в обратную сторону (DS §7).
    private void go(int target) {
        if (target < 0 || target >= steps.size()) {
            return;
        }
        int direction = Integer.compare(target, step);
        step = target;
        String name = steps.get(step);
        if ("seat".equals(name) && seat != null && fare != null && !seatFitsFare()) {
            seat = null;
        }
        if ("seat".equals(name)) {
            updateSeat();
        }
        if ("confirm".equals(name)) {
            updateSummary();
        }
        stepLabel.setText("Шаг " + (step + 1) + " из " + steps.size() + ": " + STEP_NAMES.get(name));
        cards.show(body, name);
        if (direction != 0) {
            slide.start(stepLayer, direction);
        }
        updateButtons();
    }

    // Выбранное место остаётся только в том же классе салона.
    private boolean seatFitsFare() {
        return seatCabin != null && seatCabin.equals(fare.cabinClass());
    }

    private void updateButtons() {
        String name = steps.get(step);
        backButton.setEnabled(step > 0);
        boolean last = "confirm".equals(name);
        nextButton.setVisible(!last);
        confirmButton.setVisible(last);
        getRootPane().setDefaultButton(last ? confirmButton : nextButton);
        boolean ready = switch (name) {
            case "passenger" -> passengerList.getSelectedValue() != null;
            case "fare" -> fare != null && details != null;
            default -> true;
        };
        nextButton.setEnabled(ready);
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
                    String what = created.seatNumber() == null ? "Рейс " + flight.flightNumber() + " забронирован"
                            : "Место " + created.seatNumber() + " забронировано";
                    String sum = "Тариф " + money(created.farePrice()) + " BYN + место " + money(created.seatFee())
                            + " BYN, итого " + money(created.total()) + " BYN";
                    JOptionPane.showMessageDialog(this, what + ", код брони " + created.pnr() + "\n" + sum,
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

    private static JLabel muted(String text) {
        JLabel l = new JLabel(text);
        l.setFont(Theme.smallFont());
        l.setForeground(Theme.TEXT_MUTED);
        return l;
    }

    private static String money(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.format("%.2f", v);
    }

    // Проявление шага со сдвигом: direction 1 — справа налево (вперёд), -1 — слева направо (назад).
    private static class StepSlide extends LayerUI<JComponent> {
        private double progress = 1;
        private int direction;
        private Motion.Handle motion = new Motion.Handle();

        void start(JComponent layer, int direction) {
            motion.cancel();
            this.direction = direction;
            progress = 0;
            motion = Motion.animate(160, p -> {
                progress = p;
                layer.repaint();
            }, null);
        }

        void cancel() {
            motion.cancel();
            progress = 1;
        }

        @Override
        public void paint(Graphics g, JComponent c) {
            if (progress >= 1) {
                super.paint(g, c);
                return;
            }
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setComposite(AlphaComposite.SrcOver.derive((float) progress));
            g2.translate(direction * UiScale.px(12) * (1 - progress), 0);
            super.paint(g2, c);
            g2.dispose();
        }
    }
}
