package airport.client.ui;

import airport.client.api.ApiClient;
import airport.client.api.ApiException;
import airport.client.api.UiAsync;
import airport.client.ui.theme.Buttons;
import airport.client.ui.theme.Card;
import airport.client.ui.theme.Forms;
import airport.client.ui.theme.Motion;
import airport.client.ui.theme.StatusChip;
import airport.client.ui.theme.Theme;
import airport.client.ui.theme.UiScale;
import airport.common.dto.AddBagRequest;
import airport.common.dto.BaggageQuote;
import airport.common.dto.BookingView;
import airport.common.model.Bag;
import com.google.gson.reflect.TypeToken;
import net.miginfocom.swing.MigLayout;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JOptionPane;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.Timer;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.math.BigDecimal;
import java.util.List;

// Карточка «Багаж» стойки: вес, расчёт доплаты на лету (через 300 мс после ввода), приём и список мест.
class BaggageCard extends Card {
    private static final int DEBOUNCE_MS = 300;

    private final JPanel owner;
    private final JTextField weightField = Forms.placeholder(new JTextField(8), "Вес, кг");
    private final StatusChip chip = new StatusChip("DONE", "");
    private final FeeBadge feeBadge = new FeeBadge();
    private final JLabel reasonLabel = new JLabel();
    private final JCheckBox paidBox = new JCheckBox("Доплата получена");
    private final JButton addButton = Buttons.primary("Принять багаж");
    private final JPanel bagList = new JPanel(new MigLayout("insets 0, fillx, wrap 4, gap 12 4",
            "[][][grow,fill][]"));
    private final JLabel totals = new JLabel();
    private final Timer debounce = new Timer(DEBOUNCE_MS, e -> requestQuote());

    private BookingView booking;
    private BaggageQuote quote;
    private int quoteSeq;
    private double shownFee = Double.NaN;
    private boolean adding;
    private boolean removing;

    BaggageCard(JPanel owner, BookingView booking) {
        super("Багаж");
        this.owner = owner;
        debounce.setRepeats(false);
        chip.setVisible(false);
        feeBadge.setVisible(false);
        paidBox.setOpaque(false);
        paidBox.setVisible(false);
        reasonLabel.setFont(Theme.smallFont());
        reasonLabel.setForeground(Theme.TEXT_MUTED);
        totals.setFont(Theme.semibold(13));
        bagList.setOpaque(false);
        addButton.setEnabled(false);

        JPanel input = new JPanel(new MigLayout("insets 0, fillx, gap 12, hidemode 3", "[][][][]push[]", "[center]"));
        input.setOpaque(false);
        input.add(weightField, "w 110!");
        input.add(chip);
        input.add(feeBadge);
        input.add(paidBox);
        input.add(addButton);

        JPanel body = new JPanel(new MigLayout("insets 0, fillx, wrap 1, gap 0 12, hidemode 3", "[grow,fill]"));
        body.setOpaque(false);
        body.add(input);
        body.add(reasonLabel);
        body.add(bagList);
        body.add(totals);
        setContent(body);

        weightField.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                weightChanged();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                weightChanged();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                weightChanged();
            }
        });
        paidBox.addActionListener(e -> updateAddEnabled());
        addButton.addActionListener(e -> addBag());
        weightField.addActionListener(e -> {
            if (addButton.isEnabled()) {
                addBag();
            }
        });
        this.booking = booking;
        showNoQuote();
        loadBags();
    }

    // «1 место», «2 места», «5 мест».
    static String places(int n) {
        int m100 = n % 100;
        int m10 = n % 10;
        String word = m10 == 1 && m100 != 11 ? "место"
                : m10 >= 2 && m10 <= 4 && (m100 < 12 || m100 > 14) ? "места" : "мест";
        return n + " " + word;
    }

    private static String kg(double v) {
        return String.format("%.1f", v).replace('.', ',') + " кг";
    }

    private void weightChanged() {
        quote = null;
        quoteSeq++;
        updateAddEnabled();
        if (weightField.getText().isBlank()) {
            debounce.stop();
            showNoQuote();
        } else {
            debounce.restart();
        }
    }

    private void showNoQuote() {
        shownFee = Double.NaN;
        chip.setVisible(false);
        feeBadge.setVisible(false);
        paidBox.setVisible(false);
        reasonLabel.setText(" ");
        updateAddEnabled();
    }

    private void requestQuote() {
        String text = weightField.getText();
        double weight;
        try {
            weight = Inputs.parseDecimal(text);
        } catch (IllegalArgumentException e) {
            showMessage("Введите вес в килограммах");
            return;
        }
        int seq = ++quoteSeq;
        String path = "/api/bookings/" + booking.id() + "/baggage/quote?weight="
                + BigDecimal.valueOf(weight).toPlainString();
        UiAsync.run(owner, () -> ApiClient.get().get(path, BaggageQuote.class),
                q -> {
                    if (seq == quoteSeq) {
                        showQuote(q);
                    }
                },
                (ApiException ex) -> {
                    if (seq == quoteSeq) {
                        showMessage(ex.getMessage());
                    }
                },
                null);
    }

    private void showMessage(String text) {
        quote = null;
        shownFee = Double.NaN;
        chip.setVisible(false);
        feeBadge.setVisible(false);
        paidBox.setVisible(false);
        reasonLabel.setText(text);
        updateAddEnabled();
    }

    private void showQuote(BaggageQuote q) {
        double previousFee = shownFee;
        quote = q;
        shownFee = q.allowed() ? q.fee() : Double.NaN;
        if (!q.allowed()) {
            chip.setStatus("BAD", "Не принимается");
            chip.setVisible(true);
            feeBadge.setVisible(false);
            paidBox.setVisible(false);
            paidBox.setSelected(false);
            reasonLabel.setText(q.reason());
            updateAddEnabled();
            return;
        }
        if (!q.inAllowance()) {
            chip.setStatus("WARN", "Сверх нормы");
        } else if (q.overweight()) {
            chip.setStatus("WARN", "Перевес");
        } else {
            chip.setStatus("OK", "В норме");
        }
        chip.setVisible(true);
        feeBadge.setFee(q.fee());
        feeBadge.setVisible(true);
        reasonLabel.setText(!q.inAllowance() && q.overweight() ? "Сверх нормы и перевес"
                : !q.inAllowance() ? "Место сверх нормы тарифа"
                : q.overweight() ? "Вес выше лимита тарифа" : " ");
        boolean needsPayment = q.fee() > 0;
        paidBox.setVisible(needsPayment);
        if (!needsPayment) {
            paidBox.setSelected(false);
        }
        if (Double.isNaN(previousFee) ? q.fee() > 0 : previousFee != q.fee()) {
            feeBadge.flash();
        }
        updateAddEnabled();
    }

    private void updateAddEnabled() {
        addButton.setEnabled(!adding && quote != null && quote.allowed()
                && (quote.fee() == 0 || paidBox.isSelected()));
    }

    private void addBag() {
        if (adding || quote == null) {
            return;
        }
        double weight;
        try {
            weight = Inputs.parseDecimal(weightField.getText());
        } catch (IllegalArgumentException e) {
            return;
        }
        AddBagRequest request = new AddBagRequest(weight, paidBox.isSelected());
        adding = true;
        updateAddEnabled();
        UiAsync.run(owner,
                () -> ApiClient.get().post("/api/bookings/" + booking.id() + "/baggage", request, Bag.class),
                bag -> {
                    weightField.setText("");
                    paidBox.setSelected(false);
                    loadBags();
                },
                ex -> JOptionPane.showMessageDialog(owner, ex.getMessage(), "Ошибка",
                        JOptionPane.ERROR_MESSAGE),
                () -> {
                    adding = false;
                    updateAddEnabled();
                });
    }

    private void loadBags() {
        BookingView b = booking;
        UiAsync.run(owner,
                () -> ApiClient.get().get("/api/bookings/" + b.id() + "/baggage",
                        new TypeToken<List<Bag>>() { }.getType()),
                (List<Bag> bags) -> {
                    if (b == booking) {
                        showBags(bags);
                    }
                });
    }

    private void showBags(List<Bag> bags) {
        bagList.removeAll();
        double totalKg = 0;
        double totalFee = 0;
        for (Bag bag : bags) {
            totalKg += bag.getWeightKg();
            totalFee += bag.getFee();
            JLabel tag = new JLabel(bag.getTagNumber());
            tag.setFont(Theme.semibold(13));
            JButton remove = Buttons.danger("Удалить");
            remove.setEnabled(!removing);
            remove.addActionListener(e -> removeBag(bag, remove));
            bagList.add(tag);
            bagList.add(new JLabel(kg(bag.getWeightKg())));
            bagList.add(new JLabel(Money.format(bag.getFee())));
            bagList.add(remove);
        }
        totals.setText(bags.isEmpty() ? "Багаж ещё не принят"
                : "Итого: " + places(bags.size()) + ", " + kg(totalKg)
                        + (totalFee > 0 ? ", доплаты " + Money.format(totalFee) : ""));
        revalidate();
        repaint();
        if (!weightField.getText().isBlank()) {
            requestQuote();
        }
    }

    private void removeBag(Bag bag, JButton button) {
        removing = true;
        button.setEnabled(false);
        UiAsync.run(owner, () -> ApiClient.get().delete("/api/baggage/" + bag.getId(), Void.class),
                r -> loadBags(),
                ex -> JOptionPane.showMessageDialog(owner, ex.getMessage(), "Ошибка",
                        JOptionPane.ERROR_MESSAGE),
                () -> {
                    removing = false;
                    button.setEnabled(true);
                });
    }

    @Override
    public void removeNotify() {
        debounce.stop();
        feeBadge.stop();
        super.removeNotify();
    }

    // Сумма доплаты на скруглённой плашке; при изменении суммы плашка коротко подсвечивается (DS §7, 400 мс).
    private static class FeeBadge extends JLabel {
        private float flash;
        private Motion.Handle motion = new Motion.Handle();

        FeeBadge() {
            setFont(Theme.semibold(13));
            setBorder(BorderFactory.createEmptyBorder(UiScale.px(3), UiScale.px(10), UiScale.px(3), UiScale.px(10)));
            setOpaque(false);
        }

        void setFee(double fee) {
            setText(fee > 0 ? "Доплата " + Money.format(fee) : "Без доплаты");
        }

        void flash() {
            motion.cancel();
            motion = Motion.animate(400, p -> {
                flash = (float) (1 - p);
                repaint();
            }, null);
        }

        void stop() {
            motion.cancel();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            Color base = Theme.CANVAS;
            g2.setColor(Motion.mix(base, Theme.WARN[1], flash));
            int arc = UiScale.px(Theme.ARC_CONTROL);
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), arc, arc);
            g2.dispose();
            super.paintComponent(g);
        }
    }
}
