
-- Включение поддержки внешних ключей
PRAGMA foreign_keys = ON;


-- ==========================================
-- 1. ТАБЛИЦА ПОЛЬЗОВАТЕЛЕЙ
-- ==========================================

CREATE TABLE IF NOT EXISTS users (
                                     id INTEGER PRIMARY KEY AUTOINCREMENT,
                                     username TEXT NOT NULL UNIQUE,
                                     password_hash TEXT NOT NULL,
                                     salt TEXT NOT NULL,
                                     role TEXT NOT NULL DEFAULT 'USER'
);


-- ==========================================
-- 2. ТАБЛИЦА АВИАРЕЙСОВ
-- ==========================================

CREATE TABLE IF NOT EXISTS flights (
                                       id INTEGER PRIMARY KEY AUTOINCREMENT,
                                       flight_number TEXT NOT NULL UNIQUE,
                                       airline TEXT NOT NULL,
                                       departure_city TEXT NOT NULL,
                                       arrival_city TEXT NOT NULL,
                                       departure_airport TEXT NOT NULL,
                                       arrival_airport TEXT NOT NULL,
                                       departure_time TEXT NOT NULL,
                                       arrival_time TEXT NOT NULL,
                                       status TEXT NOT NULL DEFAULT 'Запланирован',
                                       gate TEXT,
                                       aircraft TEXT,
                                       total_seats INTEGER NOT NULL CHECK(total_seats > 0)
    );


-- ==========================================
-- 3. ТАБЛИЦА ПАССАЖИРОВ
-- ==========================================

CREATE TABLE IF NOT EXISTS passengers (
                                          id INTEGER PRIMARY KEY AUTOINCREMENT,
                                          first_name TEXT NOT NULL,
                                          last_name TEXT NOT NULL,
                                          passport_number TEXT NOT NULL UNIQUE,
                                          phone TEXT,
                                          email TEXT
);


-- ==========================================
-- 4. ТАБЛИЦА БРОНИРОВАНИЙ
-- ==========================================

CREATE TABLE IF NOT EXISTS bookings (
                                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                                        passenger_id INTEGER NOT NULL,
                                        flight_id INTEGER NOT NULL,
                                        seat_number TEXT NOT NULL,
                                        booking_date TEXT NOT NULL,
                                        status TEXT NOT NULL DEFAULT 'Подтверждено',

                                        FOREIGN KEY(passenger_id)
    REFERENCES passengers(id),

    FOREIGN KEY(flight_id)
    REFERENCES flights(id)
    );


-- ==========================================
-- 5. ИНДЕКС УНИКАЛЬНОСТИ МЕСТ
-- ==========================================

CREATE UNIQUE INDEX IF NOT EXISTS idx_active_booking_seat
    ON bookings(flight_id, seat_number)
    WHERE status != 'Отменено';


-- ==========================================
-- 6. ИНДЕКСЫ ДЛЯ ПОИСКА
-- ==========================================

CREATE INDEX IF NOT EXISTS idx_flight_departure
    ON flights(departure_time);

CREATE INDEX IF NOT EXISTS idx_booking_passenger
    ON bookings(passenger_id);

CREATE INDEX IF NOT EXISTS idx_booking_flight
    ON bookings(flight_id);
