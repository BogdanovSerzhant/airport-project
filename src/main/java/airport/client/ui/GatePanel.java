package airport.client.ui;

import airport.client.api.ApiClient;
import airport.client.api.UiAsync;
import airport.client.ui.theme.Buttons;
import airport.client.ui.theme.Card;
import airport.client.ui.theme.Dialogs;
import airport.client.ui.theme.EmptyState;
import airport.client.ui.theme.FlightStrip;
import airport.client.ui.theme.Forms;
import airport.client.ui.theme.Motion;
import airport.client.ui.theme.PageHeader;
import airport.client.ui.theme.Tables;
import airport.client.ui.theme.Theme;
import airport.client.ui.theme.UiScale;
import airport.common.Times;
import airport.common.dto.CloseBoardingResult;
import airport.common.dto.GateFlight;
import airport.common.dto.LoadSheet;
import airport.common.dto.ScanRequest;
import airport.common.dto.ScanResult;
import com.google.gson.reflect.TypeToken;
import net.miginfocom.swing.MigLayout;

import javax.swing.BorderFactory;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Window;
import java.time.format.DateTimeFormatter;
import java.util.List;

// «Гейт»: начало и завершение посадки, проверка талонов по коду, счётчик «На борту X из Y».
public class GatePanel extends JPanel {
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final String MAIN = "main";
    private static final String EMPTY = "empty";

    private final JComboBox<GateFlight> selector = new JComboBox<>();
    private final JButton sheetButton = Buttons.secondary("Ведомость загрузки");
    private final JButton startButton = Buttons.primary("Начать посадку");
    private final JButton closeButton = Buttons.danger("Завершить посадку");
    private final JTextField codeField = Forms.placeholder(new JTextField(), "Код посадочного талона");
    private final JPanel stripHolder = new JPanel(new BorderLayout());
    private final ResultPlate plate = new ResultPlate();
    private final CountLabel counter = new CountLabel();
    private final CardLayout cards = new CardLayout();
    private final JPanel body = new JPanel(cards);
    private final Timer timer = new Timer(15_000, e -> {
        if (isShowing() && !this.busy) {
            reloadFlights(false);
        }
    });
    private boolean updating;
    private boolean busy;
    private GateFlight current;

    public GatePanel() {
        setLayout(new BorderLayout());
        setOpaque(false);
        PageHeader header = new PageHeader("Гейт", "Посадка пассажиров на рейс");
        selector.setRenderer(new javax.swing.DefaultListCellRenderer() {
            @Override
            public java.awt.Component getListCellRendererComponent(javax.swing.JList<?> list, Object value, int index,
                                                                   boolean selected, boolean focus) {
                String text = value instanceof GateFlight f ? f.flightNumber() + "  " + f.to() + ", "
                        + Times.parse(f.estimatedDeparture() != null ? f.estimatedDeparture() : f.departureTime())
                        .format(CLOCK) : "";
                return super.getListCellRendererComponent(list, text, index, selected, focus);
            }
        });
        selector.setPrototypeDisplayValue(new GateFlight(0, "B2 000", "", "Нижний Новгород", "2000-01-01T00:00", null, "", "", null));
        header.addAction(selector);
        header.addAction(sheetButton);

        JPanel main = new JPanel(new MigLayout("insets 0, fillx, wrap 1, gap 0 16", "[grow,fill]"));
        main.setOpaque(false);
        Card stripCard = new Card();
        stripHolder.setOpaque(false);
        stripCard.setContent(stripHolder);
        main.add(stripCard);

        codeField.setFont(Theme.semibold(18));
        codeField.setColumns(24);
        Card scanCard = new Card("Проверка талона");
        JPanel scan = new JPanel(new MigLayout("insets 0, fillx, wrap 1, gap 0 16", "[grow,fill]"));
        scan.setOpaque(false);
        JPanel row = new JPanel(new MigLayout("insets 0, fillx, gap 16", "[grow,fill][]", "[center]"));
        row.setOpaque(false);
        // Числа MigLayout без единиц уже масштабируются; размер из UiScale.px — в «px», иначе масштаб дважды.
        row.add(codeField, "w 100:300:, h " + UiScale.px(44) + "px!");
        row.add(counter);
        scan.add(row);
        scan.add(plate, "growx, h " + UiScale.px(120) + "px!");
        scanCard.setContent(scan);
        main.add(scanCard);

        body.setOpaque(false);
        body.add(main, MAIN);
        body.add(new EmptyState("gate", "Нет рейсов для посадки: вылеты из Минска в ближайшие 3 часа появятся здесь",
                "Обновить", () -> reloadFlights(true)), EMPTY);
        add(header, BorderLayout.NORTH);
        add(body, BorderLayout.CENTER);

        selector.addActionListener(e -> {
            if (!updating && selector.getSelectedItem() instanceof GateFlight f) {
                select(f, true);
            }
        });
        codeField.addActionListener(e -> scan());
        startButton.addActionListener(e -> start());
        closeButton.addActionListener(e -> close());
        sheetButton.addActionListener(e -> showSheet());
        setFlightControls(null);
        reloadFlights(false);
    }

    @Override
    public void addNotify() {
        super.addNotify();
        timer.start();
        reloadFlights(false);
    }

    @Override
    public void removeNotify() {
        timer.stop();
        plate.cancel();
        counter.cancel();
        super.removeNotify();
    }

    // Загружает список рейсов, сохраняя выбранный. Автообновление молчит при ошибках.
    private void reloadFlights(boolean manual) {
        int keepId = current == null ? -1 : current.flightId();
        UiAsync.run(this,
                () -> ApiClient.get().<List<GateFlight>>get("/api/flights/gate-list",
                        new TypeToken<List<GateFlight>>() { }.getType()),
                list -> applyFlights(list, keepId),
                ex -> {
                    if (manual) {
                        JOptionPane.showMessageDialog(this, ex.getMessage(), "Ошибка", JOptionPane.ERROR_MESSAGE);
                    }
                }, null);
    }

    private void applyFlights(List<GateFlight> list, int keepId) {
        updating = true;
        DefaultComboBoxModel<GateFlight> model = new DefaultComboBoxModel<>();
        GateFlight keep = null;
        for (GateFlight f : list) {
            model.addElement(f);
            if (f.flightId() == keepId) {
                keep = f;
            }
        }
        selector.setModel(model);
        GateFlight target = keep != null ? keep : list.isEmpty() ? null : list.get(0);
        selector.setSelectedItem(target);
        updating = false;
        if (target == null) {
            current = null;
            setFlightControls(null);
            cards.show(body, EMPTY);
            return;
        }
        cards.show(body, MAIN);
        // Тот же рейс в том же статусе: не сбрасываем плашку результата, только обновляем счётчик.
        boolean same = current != null && current.flightId() == target.flightId()
                && current.status().equals(target.status());
        current = target;
        if (same) {
            loadSheet(false);
        } else {
            select(target, true);
        }
    }

    private void select(GateFlight f, boolean resetPlate) {
        current = f;
        FlightStrip strip = new FlightStrip(
                Times.parse(f.estimatedDeparture() != null ? f.estimatedDeparture() : f.departureTime()).format(CLOCK),
                Times.parse(f.arrivalTime()).format(CLOCK), f.from(), f.to(), f.flightNumber(),
                Times.parse(f.departureTime()).format(DATE), Labels.flightStatus(f.status()),
                Labels.flightStatusCode(f.status()));
        strip.setCompact(true);
        JPanel trailing = new JPanel(new MigLayout("insets 0, gap 8", "", "[center]"));
        trailing.setOpaque(false);
        trailing.add(new JLabel(f.gate() == null ? "Выход не назначен" : "Выход " + f.gate()));
        trailing.add(startButton);
        trailing.add(closeButton);
        strip.setTrailing(trailing);
        stripHolder.removeAll();
        stripHolder.add(strip, BorderLayout.CENTER);
        stripHolder.revalidate();
        stripHolder.repaint();
        setFlightControls(f);
        if (resetPlate) {
            plate.showIdle(f.status());
            counter.reset();
        }
        loadSheet(false);
        if ("BOARDING".equals(f.status())) {
            SwingUtilities.invokeLater(codeField::requestFocusInWindow);
        }
    }

    private void setFlightControls(GateFlight f) {
        boolean boarding = f != null && "BOARDING".equals(f.status());
        boolean waiting = f != null && ("SCHEDULED".equals(f.status()) || "DELAYED".equals(f.status()));
        startButton.setVisible(waiting);
        closeButton.setVisible(boarding);
        codeField.setEnabled(boarding && !busy);
        sheetButton.setEnabled(f != null);
        startButton.setEnabled(!busy);
        closeButton.setEnabled(!busy);
    }

    private void setBusy(boolean value) {
        busy = value;
        setFlightControls(current);
    }

    // animated: счётчик досчитывает до нового значения.
    private void loadSheet(boolean animated) {
        if (current == null) {
            return;
        }
        int id = current.flightId();
        UiAsync.run(this, () -> ApiClient.get().get("/api/flights/" + id + "/load-sheet", LoadSheet.class),
                s -> {
                    if (current != null && current.flightId() == id) {
                        counter.setCounts(s.boarded(), s.checkedIn(), animated);
                    }
                }, ex -> { }, null);
    }

    private void start() {
        GateFlight f = current;
        setBusy(true);
        UiAsync.run(this, () -> ApiClient.get().post("/api/flights/" + f.flightId() + "/boarding/start", null,
                        airport.common.model.Flight.class),
                r -> reloadFlights(false), () -> setBusy(false));
    }

    private void close() {
        GateFlight f = current;
        int answer = JOptionPane.showConfirmDialog(this,
                "Завершить посадку? Незарегистрированные на посадку получат статус «Не явился»",
                "Завершить посадку", JOptionPane.OK_CANCEL_OPTION, JOptionPane.QUESTION_MESSAGE);
        if (answer != JOptionPane.OK_OPTION) {
            return;
        }
        setBusy(true);
        UiAsync.run(this, () -> ApiClient.get().post("/api/flights/" + f.flightId() + "/boarding/close", null,
                        CloseBoardingResult.class),
                r -> {
                    reloadFlights(false);
                    showCloseResult(f, r);
                }, () -> setBusy(false));
    }

    private void scan() {
        String code = codeField.getText().trim();
        if (code.isEmpty() || current == null || busy) {
            return;
        }
        GateFlight f = current;
        setBusy(true);
        UiAsync.run(this, () -> ApiClient.get().post("/api/flights/" + f.flightId() + "/boarding/scan",
                        new ScanRequest(code), ScanResult.class),
                r -> {
                    codeField.setText("");
                    plate.showResult(r);
                    if (r.ok()) {
                        loadSheet(true);
                    }
                }, () -> {
                    setBusy(false);
                    codeField.requestFocusInWindow();
                });
    }

    private void showSheet() {
        GateFlight f = current;
        sheetButton.setEnabled(false);
        UiAsync.run(this, () -> ApiClient.get().get("/api/flights/" + f.flightId() + "/load-sheet", LoadSheet.class),
                s -> LoadSheetDialog.show(SwingUtilities.getWindowAncestor(this),
                        f.flightNumber() + " " + f.from() + " → " + f.to(), s),
                () -> sheetButton.setEnabled(current != null));
    }

    private void showCloseResult(GateFlight f, CloseBoardingResult r) {
        Window owner = SwingUtilities.getWindowAncestor(this);
        JDialog dialog = new JDialog(owner, "Посадка завершена", java.awt.Dialog.ModalityType.APPLICATION_MODAL);
        JPanel body = new JPanel(new MigLayout("insets 0, fill, wrap 1, gap 0 16", "[grow,fill]", "[][grow,fill][grow,fill]"));
        body.setOpaque(false);
        JLabel title = new JLabel(f.flightNumber() + " вылетел");
        title.setFont(Theme.pageTitleFont());
        body.add(title);

        DefaultTableModel noShow = new DefaultTableModel(new Object[]{"Пассажир", "Место"}, 0);
        r.noShow().forEach(n -> noShow.addRow(new Object[]{n.name(), n.seat()}));
        body.add(section("Не явились", noShow, "Все зарегистрированные пассажиры сели на борт"), "grow");
        DefaultTableModel bags = new DefaultTableModel(new Object[]{"Бирка", "Вес"}, 0);
        r.offload().forEach(o -> bags.addRow(new Object[]{o.tag(), Money.format(o.weightKg()).replace(" BYN", " кг")}));
        body.add(section("Снять с борта", bags, "Багаж снимать не нужно"), "grow");

        JButton ok = Buttons.primary("Готово");
        ok.addActionListener(e -> dialog.dispose());
        JPanel buttons = new JPanel(new MigLayout("insets 0", "push[]"));
        buttons.setOpaque(false);
        buttons.add(ok);
        dialog.setContentPane(Dialogs.content(body, buttons));
        dialog.getRootPane().setDefaultButton(ok);
        Dialogs.fitToScreen(dialog);
        dialog.setVisible(true);
    }

    private static Card section(String title, DefaultTableModel model, String emptyText) {
        Card card = new Card(title + " (" + model.getRowCount() + ")");
        if (model.getRowCount() == 0) {
            JLabel l = new JLabel(emptyText);
            l.setForeground(Theme.TEXT_MUTED);
            card.setContent(l);
            return card;
        }
        JTable table = new JTable(model) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        Tables.style(table);
        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setPreferredSize(new Dimension(UiScale.px(420), UiScale.px(120)));
        card.setContent(scroll);
        return card;
    }

    // Крупная плашка результата: зелёная «Можно на борт» или красная с причиной; проявляется с масштабом 0.96 → 1 (DS §7).
    private static class ResultPlate extends JPanel {
        private final JLabel main = new JLabel();
        private final JLabel sub = new JLabel(" ");
        private Color[] colors = Theme.DONE;
        private double scale = 1;
        private Motion.Handle handle;

        ResultPlate() {
            super(new MigLayout("insets 0 20 0 20, fill, wrap 1, gap 0 4", "[grow,fill]", "push[][]push"));
            setOpaque(false);
            main.setFont(Theme.semibold(24));
            sub.setFont(Theme.bodyFont());
            add(main);
            add(sub);
            showIdle(null);
        }

        void showIdle(String flightStatus) {
            cancel();
            colors = Theme.DONE;
            main.setForeground(Theme.TEXT_MUTED);
            sub.setForeground(Theme.TEXT_MUTED);
            main.setText("BOARDING".equals(flightStatus) ? "Отсканируйте талон" : "Посадка не начата");
            sub.setText("BOARDING".equals(flightStatus) ? "Введите код посадочного талона и нажмите Enter"
                    : "Нажмите «Начать посадку», чтобы проверять талоны");
            scale = 1;
            repaint();
        }

        void showResult(ScanResult r) {
            colors = Theme.status(r.ok() ? "OK" : "BAD");
            main.setForeground(colors[0]);
            sub.setForeground(colors[0]);
            if (r.ok()) {
                main.setText("Можно на борт");
                sub.setText(r.passengerName() + ", место " + r.seat());
            } else {
                main.setText(r.message());
                sub.setText(" ");
            }
            cancel();
            handle = Motion.animate(200, t -> {
                scale = 0.96 + 0.04 * t;
                repaint();
            }, null);
        }

        void cancel() {
            if (handle != null) {
                handle.cancel();
            }
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(colors[1]);
            int arc = UiScale.px(Theme.ARC_CARD);
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), arc, arc);
            g2.dispose();
        }

        @Override
        public void paint(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.translate(getWidth() / 2.0, getHeight() / 2.0);
            g2.scale(scale, scale);
            g2.translate(-getWidth() / 2.0, -getHeight() / 2.0);
            super.paint(g2);
            g2.dispose();
        }
    }

    // «На борту X из Y» с досчитыванием до нового значения (DS §7).
    private static class CountLabel extends JLabel {
        private double shown;
        private int boarded;
        private int total;
        private Motion.Handle handle;

        CountLabel() {
            setFont(Theme.semibold(24));
            reset();
        }

        void reset() {
            cancel();
            boarded = 0;
            total = 0;
            shown = 0;
            render();
        }

        void setCounts(int newBoarded, int newTotal, boolean animated) {
            cancel();
            double from = shown;
            total = newTotal;
            boarded = newBoarded;
            if (!animated) {
                shown = newBoarded;
                render();
                return;
            }
            handle = Motion.animate(300, t -> {
                shown = from + (boarded - from) * t;
                render();
            }, null);
        }

        void cancel() {
            if (handle != null) {
                handle.cancel();
            }
        }

        private void render() {
            setText("На борту " + (int) Math.round(shown) + " из " + total);
        }
    }
}
