PRAGMA foreign_keys = ON;

CREATE TABLE IF NOT EXISTS passengers (
    id              INTEGER PRIMARY KEY AUTOINCREMENT,
    first_name      TEXT NOT NULL,
    last_name       TEXT NOT NULL,
    passport_number TEXT NOT NULL UNIQUE,             -- у обезличенного: 'DELETED-<id>'
    phone           TEXT,
    email           TEXT,
    anonymized      INTEGER NOT NULL DEFAULT 0            -- 1 = персональные данные удалены (FR-14.1)
);

CREATE TABLE IF NOT EXISTS users (
    id            INTEGER PRIMARY KEY AUTOINCREMENT,
    username      TEXT NOT NULL UNIQUE,
    display_name  TEXT NOT NULL,                        -- «Фамилия Имя», в интерфейсе вместо логина
    password_hash TEXT NOT NULL,
    salt          TEXT NOT NULL,
    role          TEXT NOT NULL CHECK (role IN ('PASSENGER','AGENT','ADMIN')),
    passenger_id  INTEGER REFERENCES passengers(id),     -- только для PASSENGER
    blocked       INTEGER NOT NULL DEFAULT 0             -- 1 = вход запрещён (FR-14.1, 14.8)
);

CREATE TABLE IF NOT EXISTS aircraft_types (
    id               INTEGER PRIMARY KEY AUTOINCREMENT,
    code             TEXT NOT NULL UNIQUE,                -- 'B738'
    name             TEXT NOT NULL,                       -- 'Boeing 737-800'
    business_rows    INTEGER NOT NULL CHECK (business_rows >= 0),
    business_layout  TEXT NOT NULL,                       -- 'AC-DF'  ('-' = проход)
    economy_rows     INTEGER NOT NULL CHECK (economy_rows > 0),
    economy_layout   TEXT NOT NULL,                       -- 'ABC-DEF'
    exit_rows        TEXT NOT NULL DEFAULT '',            -- '14,15'
    checkin_desks    INTEGER NOT NULL DEFAULT 2           -- сколько стоек нужно рейсу (FR-12.2)
);

CREATE TABLE IF NOT EXISTS flights (
    id                  INTEGER PRIMARY KEY AUTOINCREMENT,
    flight_number       TEXT NOT NULL,
    airline             TEXT NOT NULL,
    departure_city      TEXT NOT NULL,
    arrival_city        TEXT NOT NULL,
    departure_airport   TEXT,
    arrival_airport     TEXT,
    departure_time      TEXT NOT NULL,                    -- по расписанию
    arrival_time        TEXT NOT NULL,
    estimated_departure TEXT,                             -- NULL, если не задержан
    status              TEXT NOT NULL DEFAULT 'SCHEDULED'
        CHECK (status IN ('SCHEDULED','DELAYED','BOARDING','DEPARTED','ARRIVED','CANCELLED')),
    delay_reason        TEXT,                             -- причина последней задержки
    actual_departure    TEXT,                             -- факт, заполняется при «Вылетел»
    actual_arrival      TEXT,                             -- факт, заполняется при «Прибыл»
    gate                TEXT,                             -- '1'..'10', только вылеты из Минска
    desk_from           INTEGER,                          -- блок стоек 11..14, только вылеты из Минска
    desk_to             INTEGER,
    baggage_belt        INTEGER,                          -- 1..4, только прилёты в Минск
    aircraft_type_id    INTEGER NOT NULL REFERENCES aircraft_types(id),
    UNIQUE (flight_number, departure_time)
);

-- Хронология рейса (FR-10): каждое действие диспетчера/системы
CREATE TABLE IF NOT EXISTS flight_events (
    id         INTEGER PRIMARY KEY AUTOINCREMENT,      -- растёт монотонно → курсор для уведомлений
    flight_id  INTEGER NOT NULL REFERENCES flights(id) ON DELETE CASCADE,
    created_at TEXT NOT NULL,
    type       TEXT NOT NULL CHECK (type IN ('CREATED','DELAYED','GATE_CHANGED','GATE_AUTO_CHANGED',
                   'DESKS_CHANGED','RESOURCE_MISSING','BOARDING_STARTED','DEPARTED','ARRIVED',
                   'BELT_ASSIGNED','CANCELLED')),
    message    TEXT NOT NULL,                          -- готовый текст: «Задержан до 10:30 (метеоусловия)»
    user_id    INTEGER REFERENCES users(id)            -- NULL = «система»
);
CREATE INDEX IF NOT EXISTS ix_events_flight ON flight_events(flight_id, id);

CREATE TABLE IF NOT EXISTS fare_types (
    code             TEXT PRIMARY KEY,                    -- 'ECO_LIGHT','ECO_STANDARD','BUSINESS'
    name             TEXT NOT NULL,
    cabin_class      TEXT NOT NULL CHECK (cabin_class IN ('ECONOMY','BUSINESS')),
    checked_bags     INTEGER NOT NULL,                    -- мест багажа в норме
    bag_max_kg       INTEGER NOT NULL,                    -- лимит веса одного места
    carry_on_kg      INTEGER NOT NULL,
    free_seat_choice INTEGER NOT NULL,                    -- 0/1
    refundable       INTEGER NOT NULL                     -- 0/1
);

CREATE TABLE IF NOT EXISTS flight_fares (
    flight_id INTEGER NOT NULL REFERENCES flights(id) ON DELETE CASCADE,
    fare_code TEXT    NOT NULL REFERENCES fare_types(code),
    price     REAL    NOT NULL CHECK (price > 0),
    PRIMARY KEY (flight_id, fare_code)
);

CREATE TABLE IF NOT EXISTS bookings (
    id            INTEGER PRIMARY KEY AUTOINCREMENT,
    pnr           TEXT NOT NULL UNIQUE,
    passenger_id  INTEGER NOT NULL REFERENCES passengers(id),
    flight_id     INTEGER NOT NULL REFERENCES flights(id),
    fare_code     TEXT    NOT NULL REFERENCES fare_types(code),
    seat_number   TEXT,                                   -- NULL = место ещё не выбрано
    fare_price    REAL NOT NULL,
    seat_fee      REAL NOT NULL DEFAULT 0,
    refund        REAL,                                   -- сумма возврата, заполняется при отмене
    cancelled_by_flight INTEGER NOT NULL DEFAULT 0,        -- 1 = отменена вместе с рейсом (6.8)
    status        TEXT NOT NULL DEFAULT 'CONFIRMED'
        CHECK (status IN ('CONFIRMED','CHECKED_IN','BOARDED','NO_SHOW','CANCELLED')),
    created_at    TEXT NOT NULL,
    created_by    INTEGER REFERENCES users(id)
);
-- Защита от двойного бронирования места (FR-3.6) и двойной брони пассажира (FR-4.3)
CREATE UNIQUE INDEX IF NOT EXISTS ux_booking_seat
    ON bookings(flight_id, seat_number)
    WHERE status <> 'CANCELLED' AND seat_number IS NOT NULL;
CREATE UNIQUE INDEX IF NOT EXISTS ux_booking_passenger
    ON bookings(flight_id, passenger_id)
    WHERE status <> 'CANCELLED';

CREATE TABLE IF NOT EXISTS check_ins (
    booking_id         INTEGER PRIMARY KEY REFERENCES bookings(id),
    channel            TEXT NOT NULL CHECK (channel IN ('ONLINE','COUNTER')),
    checked_in_at      TEXT NOT NULL,
    agent_id           INTEGER REFERENCES users(id),
    document_checked   INTEGER NOT NULL DEFAULT 0,
    boarding_pass_code TEXT NOT NULL UNIQUE,
    boarded_at         TEXT
);

CREATE TABLE IF NOT EXISTS baggage (
    id          INTEGER PRIMARY KEY AUTOINCREMENT,
    booking_id  INTEGER NOT NULL REFERENCES bookings(id),
    tag_number  TEXT UNIQUE,                              -- 'BAG-000123', заполняется после INSERT
    weight_kg   REAL NOT NULL CHECK (weight_kg > 0 AND weight_kg <= 32),
    fee         REAL NOT NULL DEFAULT 0,
    status      TEXT NOT NULL DEFAULT 'ACCEPTED' CHECK (status IN ('ACCEPTED','OFFLOAD')),
    accepted_at TEXT NOT NULL,
    agent_id    INTEGER REFERENCES users(id)
);
