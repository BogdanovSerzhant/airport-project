package airport.client.ui;

// Единый вид сумм на экране: «132 BYN» для целых, «132,50 BYN» для остальных.
public final class Money {
    private Money() {
    }

    public static String format(double v) {
        String number = v == Math.rint(v) ? String.valueOf((long) v) : String.format("%.2f", v).replace('.', ',');
        return number + " BYN";
    }
}
