package airport.server;

import java.time.Duration;

// Константы бизнес-правил аэропорта.
public final class Config {
    private Config() {
    }

    public static final String HOME_CITY = "Минск";
    public static final Duration ONLINE_OPEN   = Duration.ofHours(24);
    public static final Duration ONLINE_CLOSE  = Duration.ofHours(1);
    public static final Duration COUNTER_OPEN  = Duration.ofHours(3);
    public static final Duration COUNTER_CLOSE = Duration.ofMinutes(40);
    public static final Duration BOARDING_BEFORE = Duration.ofMinutes(40); // время посадки на талоне
    public static final Duration BOOKING_CLOSE = Duration.ofHours(1);
    public static final double SEAT_FEE = airport.common.Fees.SEAT_FEE; // выбор места на ECO_LIGHT
    public static final double OVERWEIGHT_FEE = 50;    // место тяжелее лимита
    public static final double EXTRA_BAG_FEE = 60;     // место сверх нормы
    public static final double MAX_BAG_KG = 32;
    public static final double DEFAULT_BAG_LIMIT_KG = 23; // лимит для мест сверх нормы
    // Ресурсы аэропорта (FR-12)
    public static final int GATES = 10, DESKS = 20, BELTS = 4;
    public static final Duration GATE_BEFORE = Duration.ofMinutes(50), GATE_AFTER = Duration.ofMinutes(10);
    public static final Duration BELT_DURATION = Duration.ofMinutes(40);
    public static final Duration LANDED_LABEL = Duration.ofMinutes(10);   // «Совершил посадку»
    public static final Duration BOARDING_ENDING = Duration.ofMinutes(20); // «Посадка заканчивается»
    // Табло (FR-11)
    public static final Duration BOARD_PAST = Duration.ofHours(1), BOARD_AHEAD = Duration.ofHours(12);
    public static final Duration TICKER_PERIOD = Duration.ofHours(2);
    // Автопилот (FR-13)
    public static final Duration AUTO_DEPART_AFTER = Duration.ofMinutes(30);
    public static final long AUTOPILOT_PERIOD_SEC = 60;
}
