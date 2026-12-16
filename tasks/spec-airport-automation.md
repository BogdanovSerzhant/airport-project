# Техническая спецификация: «Система автоматизации работы аэропорта» v2

Версия 1.1 · 2026-12-16 (v1.1: поиск по времени, отслеживание рейса, полноэкранное табло, гейты/стойки/ленты, автопилот, правила изменения и удаления, вход и учётные записи — разделы 4, 5, 6.3, 6.8, 6.9, 6.11–6.16, 7, 9, 11, 12)
Основание: [prd-airport-automation.md](prd-airport-automation.md). Номера FR-x ссылаются на PRD.

Принцип: **минимум технологий**. Всё, что можно, берём из JDK. Внешних библиотек две: Gson и sqlite-jdbc.

---

## 1. Архитектура

```
┌──────────────────────┐      HTTP + JSON       ┌──────────────────────────────────────┐
│  Клиент (Swing)      │  ───────────────────►  │  Сервер (ServerMain, порт 8080)      │
│  ClientMain          │  GET/POST/PUT/DELETE   │                                      │
│  ui/*Panel           │  Authorization: Bearer │  http/Router → handlers              │
│  api/ApiClient       │  ◄───────────────────  │        ↓                             │
│  (java.net.http)     │      200/4xx + JSON    │  service/* (бизнес-правила)          │
└──────────────────────┘                        │        ↓                             │
        × N клиентов                             │  dao/* (JDBC)  →  SQLite airport.db  │
                                                └──────────────────────────────────────┘
```

- Клиент **не знает** про БД. Он только отправляет HTTP-запросы и рисует ответ.
- Все проверки (окна регистрации, занятость мест, вес багажа, роли) выполняются **на сервере** в слое `service`. Проверки в формах клиента нужны только для удобства.
- Сервер многопоточный: `HttpServer` + пул из 8 потоков. Это и есть «сетевое приложение» для записки.

## 2. Стек

| Что | Чем | Почему |
|-----|-----|--------|
| Язык | Java 17+ | Уже используется; нужны text blocks `"""` (они уже есть в коде) |
| HTTP-сервер | `com.sun.net.httpserver.HttpServer` (модуль `jdk.httpserver`, входит в JDK) | Без фреймворков, всё видно в коде |
| HTTP-клиент | `java.net.http.HttpClient` (входит в JDK 11+) | Без зависимостей |
| JSON | Gson (`com.google.code.gson:gson`) | Одна jar-библиотека, работает с обычными классами с геттерами/сеттерами |
| БД | SQLite + `org.xerial:sqlite-jdbc` | Уже используется |
| UI | Swing | Уже используется |
| Сборка | Maven, как сейчас (`pom.xml`: Java 17, sqlite-jdbc 3.46.1.0, slf4j-nop). Добавляется одна зависимость — `com.google.code.gson:gson` | — |
| Тесты (по желанию) | JUnit 5 | Только для чистых функций из раздела 6 |

**Все времена — минские** (UTC+3), в том числе для рейсов из других часовых поясов (упрощение, PRD раздел 10). Поэтому «в пути» = прилёт − вылет, а сравнение с `now` сервера корректно.

**Даты** передаются и хранятся строкой ISO `yyyy-MM-dd'T'HH:mm` (например `2026-12-16T09:15`). В моделях они уже строки (`String departureTime`), поэтому для Gson адаптеры не нужны. На сервере для расчётов строка разбирается через `LocalDateTime.parse(...)`.
Сейчас `FlightsPanel` сохраняет время так, как его ввели, — с пробелом (`2026-12-05 10:30`), а `booking_date` пишется с `T` и наносекундами. Новое правило: в форме по-прежнему вводится `yyyy-MM-dd HH:mm`, но сервер приводит время к формату с `T` без секунд, и в БД хранится только этот формат.

## 3. Структура проекта

Один проект, два `main`:

```
src/main/java/airport/
├── common/                      ← общие классы клиента и сервера (DTO)
│   ├── model/  Flight, Passenger, Booking, User, AircraftType, FareType, FlightFare,
│   │           CheckIn, Bag
│   └── dto/    FlightSearchResult, SearchResponse, DayPrice, SeatDto, SeatMapDto,
│               BookingView, BoardingPassDto, BaggageQuote, LoadSheet, BoardRow,
│               TodayStats, LoginResponse, ErrorResponse, ...Request
├── server/
│   ├── ServerMain.java          ← запуск: initializeDatabase → SeedData → HttpServer
│   ├── Config.java              ← константы: HOME_CITY, окна регистрации, сборы
│   ├── http/   Router, Json, ApiException, AuthContext
│   ├── handler/ AuthHandler, PublicHandler, BookingHandler, CheckInHandler,
│   │            BaggageHandler, BoardingHandler, AdminHandler, PassengerHandler
│   ├── service/ AuthService(есть), SearchService, SeatMapService, BookingService,
│   │            CheckInService, BaggageService, BoardingService, FlightOpsService,
│   │            BoardService, StatsService, FlightEventService, ResourceService,
│   │            NotificationService, AutopilotService
│   ├── dao/    UserDAO(есть), PassengerDAO(есть), FlightDAO(есть), BookingDAO(есть),
│   │           AircraftTypeDAO, FareDAO, CheckInDAO, BagDAO
│   └── database/ DatabaseConnection(есть), SeedData
└── client/
    ├── ClientMain.java          ← читает client.properties (server.url); без аргументов → LoginFrame,
    │                              с аргументом --board → BoardFrame (полноэкранное табло)
    ├── api/    ApiClient, ApiException, UiAsync
    └── ui/     LoginFrame, MainFrame, BoardPanel, SearchPanel, SeatMapDialog,
                BookingWizardDialog, MyTripsPanel, CheckInCounterPanel, BaggageDropPanel,
                GatePanel, DashboardPanel, FlightsAdminPanel, PassengersPanel,
                BoardingPassDialog, BoardFrame, BoardTable, FlightStatusPanel,
                NotificationsDialog, ResourcesPanel, UsersPanel
src/main/resources/database.sql
client.properties                ← server.url=http://localhost:8080
```

## 4. База данных

### 4.1 Схема (`database.sql`)

> Структура меняется, поэтому старый `database/airport.db` нужно удалить. Демо-данные создаст `SeedData`.

```sql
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
```

В `DatabaseConnection.getConnection()` к существующему `PRAGMA foreign_keys = ON` добавить `PRAGMA busy_timeout = 5000`: при одновременной записи из нескольких потоков SQLite подождёт, а не упадёт с ошибкой. Один раз при инициализации выполнить `PRAGMA journal_mode = WAL`: чтение не блокируется записью.

### 4.2 ER-диаграмма (для записки, рисунок 2.3)

```mermaid
erDiagram
    users }o--o| passengers : "аккаунт пассажира"
    passengers ||--o{ bookings : имеет
    flights ||--o{ bookings : содержит
    aircraft_types ||--o{ flights : "тип ВС"
    flights ||--o{ flight_fares : "цены"
    fare_types ||--o{ flight_fares : ""
    fare_types ||--o{ bookings : "тариф"
    bookings ||--o| check_ins : "регистрация"
    bookings ||--o{ baggage : "багаж"
    flights ||--o{ flight_events : "хронология"
```

### 4.3 Справочные данные (`SeedData`)

| code | name | бизнес | эконом | аварийные ряды | мест | стоек |
|------|------|--------|--------|----------------|------|-------|
| B738 | Boeing 737-800 | 3 ряда `AC-DF` | 26 рядов `ABC-DEF` | 14,15 | 12 + 156 = 168 | 4 |
| E195 | Embraer 195 | 2 ряда `AC-DF` | 24 ряда `AC-DF` | 10 | 8 + 96 = 104 | 2 |

| code | name | класс | багаж | лимит кг | кладь кг | выбор места | возврат |
|------|------|-------|-------|---------|---------|-------------|---------|
| ECO_LIGHT | Эконом Лайт | ECONOMY | 0 | 23 | 10 | 0 | 0 |
| ECO_STANDARD | Эконом Стандарт | ECONOMY | 1 | 23 | 10 | 1 | 1 |
| BUSINESS | Бизнес | BUSINESS | 2 | 32 | 20 | 1 | 1 |

`SeedData.ensureDemoData()` вызывается при каждом старте сервера (PRD FR-13.5, 13.6):
- если в `users` пусто (новая БД) — выполняются **все** пункты ниже, включая п. 3;
- иначе — только п. 2 для дат из `[today, today+6]`, на которые ещё нет рейсов (новые случайные брони только для них); п. 1 и 3 пропускаются;
- `ServerMain --reset-demo` перед `initializeDatabase()` удаляет `database/airport.db`, поэтому выполняется полный вариант.

Пункты:
1. Пользователи: `admin/admin123` (ADMIN), `agent/agent1234` (AGENT), `ivanov/pass1234` (PASSENGER, связан с пассажиром «Иван Иванов»).
2. 6–8 маршрутов из Минска и обратно (Москва, Санкт-Петербург, Стамбул, Тбилиси, Дубай, Калининград…). Рейсы на **сегодня и следующие 6 дней относительно `LocalDate.now()`**, цены 120–900 BYN.
   - **Минск → Москва 4 раза в день: 07:10, 10:30, 15:20, 20:45**, обратно — 4 раза. Это нужно для сценария «завтра в Москву с 09:00 до 13:00» (S11).
   - Рейсы создаются через `FlightOpsService.create`, поэтому гейты, стойки и событие `CREATED` назначаются тем же кодом, что и в работе (6.12). Если на какой-то час ресурсов не хватает, меняется расписание в `SeedData`, а не правило.
   - Для одного демо-рейса создаются события «Задержан» и «Смена гейта», чтобы хронология и бегущая строка не были пустыми.
3. **Специальные рейсы для демонстрации**, тоже относительно `LocalDateTime.now()`:
   - вылет через 2,5 ч — открыта регистрация на стойке;
   - вылет через 50 мин — статус `BOARDING`;
   - вылет через 20 ч — открыта онлайн-регистрация.
4. Случайные брони (20–40 % мест), чтобы схемы салона были частично заняты.

## 5. Константы (`server/Config.java`)

```java
public final class Config {
    public static final String HOME_CITY = "Минск";
    public static final Duration ONLINE_OPEN   = Duration.ofHours(24);
    public static final Duration ONLINE_CLOSE  = Duration.ofHours(1);
    public static final Duration COUNTER_OPEN  = Duration.ofHours(3);
    public static final Duration COUNTER_CLOSE = Duration.ofMinutes(40);
    public static final Duration BOARDING_BEFORE = Duration.ofMinutes(40); // время посадки на талоне
    public static final Duration BOOKING_CLOSE = Duration.ofHours(1);
    public static final double SEAT_FEE = 15;          // выбор места на ECO_LIGHT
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
```

## 6. Бизнес-логика (сервисы)

Методы, помеченные **(чистая функция)**, не обращаются к БД. Их удобно тестировать JUnit и приводить в записке как «ключевой алгоритм».

### 6.1 Время вылета с учётом задержки
```java
static LocalDateTime effectiveDeparture(Flight f) {
    String t = f.getEstimatedDeparture() != null ? f.getEstimatedDeparture() : f.getDepartureTime();
    return LocalDateTime.parse(t);
}
```
Все окна (регистрация, посадка, бронирование, занятость ресурсов) считаются от этого времени (FR-4.11).

Ожидаемое время прилёта сдвигается на ту же задержку:
```java
static LocalDateTime effectiveArrival(Flight f) {
    Duration delay = Duration.between(LocalDateTime.parse(f.getDepartureTime()), effectiveDeparture(f));
    return LocalDateTime.parse(f.getArrivalTime()).plus(delay);
}
```
Для рейсов в Минск диспетчер тоже вводит новое время **вылета** (из города отправления), а прилёт пересчитывается сам.

### 6.2 `SeatMapService` — схема салона (FR-3)

**`buildSeats(AircraftType t)` (чистая функция)** → `List<SeatDto>`:
```java
List<SeatDto> seats = new ArrayList<>();
Set<Integer> exits = parseExitRows(t.getExitRows());            // "14,15" → {14,15}
int totalRows = t.getBusinessRows() + t.getEconomyRows();
for (int row = 1; row <= totalRows; row++) {
    boolean business = row <= t.getBusinessRows();
    String layout = business ? t.getBusinessLayout() : t.getEconomyLayout(); // "ABC-DEF"
    String letters = layout.replace("-", "");                    // "ABCDEF"
    for (int i = 0; i < layout.length(); i++) {
        char c = layout.charAt(i);
        if (c == '-') continue;
        String position;
        if (c == letters.charAt(0) || c == letters.charAt(letters.length() - 1)) position = "WINDOW";
        else if ((i > 0 && layout.charAt(i - 1) == '-')
              || (i < layout.length() - 1 && layout.charAt(i + 1) == '-')) position = "AISLE";
        else position = "MIDDLE";
        seats.add(new SeatDto(row + "" + c, row, String.valueOf(c),
                business ? "BUSINESS" : "ECONOMY", position, exits.contains(row)));
    }
}
```
`SeatDto`: `number, row, letter, cabinClass, position (WINDOW/AISLE/MIDDLE), exitRow, occupied`.

**`getSeatMap(flightId)`**: строит места через `buildSeats`, затем помечает `occupied = true` у номеров из `BookingDAO.getBookedSeats(flightId)` (метод уже есть). Возвращает `SeatMapDto { aircraftName, businessLayout, economyLayout, seats }`. Раскладка нужна клиенту, чтобы нарисовать проход.

**`capacity(type, cabinClass)`** — число мест класса: `rows × letters.length()`. Колонка `total_seats` больше не нужна.

**`validateSeat(flight, seatNumber, cabinClass)`**: место есть в `buildSeats`, его класс совпадает с классом тарифа, оно не занято. Иначе `ApiException(400, "Место 31Z не существует")` или `ApiException(409, "Место 12A уже занято")`.

**`autoAssign(flight, cabinClass)`**: первое свободное место класса по порядку рядов. Свободное место всегда найдётся, потому что броней класса не больше его вместимости (проверка в 6.4).

### 6.3 `SearchService` — поиск (FR-1)

`search(from, to /* null = любой */, date, flexDays /* 0 или 3 */, cabinClass /* null = любой */, timeFrom?, timeTo? /* "HH:mm" */)`:
1. SQL: рейсы `departure_city = ?`, `(? IS NULL OR arrival_city = ?)`, `date(departure_time) BETWEEN date-flex AND date+flex`, `status IN ('SCHEDULED','DELAYED')`.
2. В Java отбросить рейсы, где `effectiveDeparture - now < BOOKING_CLOSE`.
3. Для каждого рейса:
   - `freeEconomy = capacity(ECONOMY) - activeBookings(ECONOMY)`, `freeBusiness` — аналогично. Считаются **все** активные брони класса, в том числе без места (`status <> 'CANCELLED'`, класс берётся из `fare_types.cabin_class` через JOIN);
   - `minPrice` — минимальная цена `flight_fares` по классу.
4. Отбросить рейсы без свободных мест в нужном классе.
5. Ответ `SearchResponse`:
   - `flights` — рейсы на выбранную дату;
   - `calendar` — список `DayPrice{date, minPrice | null}` на 7 дней, если `flexDays = 3`.
6. **Фильтр по времени (FR-1.9, 1.10)** применяется после шага 4 и только к рейсам выбранной даты (календарь считается без фильтра):
   - сравнивается время **ожидаемого** вылета (`effectiveDeparture`): пассажиру важно, когда рейс реально улетит;
   - условие `timeFrom <= время < timeTo`. Для «Вечера» `timeTo = "24:00"` трактуется как конец дня. Если `timeFrom >= timeTo` → 400 «Время "с" должно быть раньше "до"»;
   - если после фильтра список пуст, а без фильтра нет, в ответ добавляются `nearestBefore` (последний рейс до `timeFrom`) и `nearestAfter` (первый после `timeTo`). Любое из них может быть `null`.

Пример запроса: `GET /api/flights/search?from=Минск&date=2026-12-16&flex=3&class=BUSINESS` (параметр `to` не передан — значит, «любой город»).
Пример с временем: `GET /api/flights/search?from=Минск&to=Москва&date=2026-12-17&timeFrom=09:00&timeTo=13:00`.

### 6.4 `BookingService` (FR-4.1–4.6)

`create(user, CreateBookingRequest{flightId, fareCode, seatNumber?, passengerId?})`:
1. Пассажир: `passengerId` берётся из `user.passengerId` (чужой передать нельзя). Агент: `passengerId` обязателен.
2. Рейс существует, статус `SCHEDULED`/`DELAYED`, до вылета ≥ 1 ч. Тариф есть в `flight_fares` рейса.
3. Свободные места класса > 0 (как в 6.3).
4. Если `seatNumber` указан: `validateSeat`. `seatFee = fare.freeSeatChoice ? 0 : SEAT_FEE`.
5. `pnr = generatePnr()`: 6 символов из `ABCDEFGHJKLMNPQRSTUVWXYZ23456789` через `SecureRandom`. При совпадении сгенерировать заново.
6. INSERT. Если SQLite вернул ошибку уникальности (`ux_booking_seat` / `ux_booking_passenger`) → `409 "Место уже занято"` / `409 "У пассажира уже есть бронь на этот рейс"`.

**Защита от гонки (FR-3.6, сценарий S7).** Шаги 3–6 выполняются внутри `synchronized (BookingService.LOCK)` и в одной транзакции (`connection.setAutoCommit(false)` … `commit()`). Сервер — один процесс, поэтому общего Java-замка достаточно. Уникальный индекс — вторая линия защиты. В записке это хороший пункт про конкурентный доступ в сетевом приложении.

`cancel(user, bookingId)`: только своя бронь (пассажир) или любая (агент/админ). Статус должен быть `CONFIRMED`. Новый статус `CANCELLED`, `bookings.refund` сохраняется. В ответе `refund = fare.refundable ? farePrice + seatFee : 0`.

`changeSeat(user, bookingId, seat)` [S]: только `CONFIRMED`, `validateSeat`, пересчёт `seatFee`.

`find(query)` (агент): поиск по `pnr = ?` OR `last_name LIKE ?` OR `passport_number = ?`. Возвращает `BookingView` (бронь + ФИО + рейс + маршрут + время + место + статус) — в таблицах больше нет «голых» ID.

### 6.5 `CheckInService` — регистрация (FR-4.7–4.12)

**`checkWindow(channel, effDep, now)` (чистая функция)** → `null`, если можно, иначе текст причины:
```java
Duration open  = channel == ONLINE ? ONLINE_OPEN  : COUNTER_OPEN;
Duration close = channel == ONLINE ? ONLINE_CLOSE : COUNTER_CLOSE;
LocalDateTime from = effDep.minus(open), to = effDep.minus(close);
if (now.isBefore(from)) return "Регистрация откроется " + fmt(from);
if (!now.isBefore(to))  return "Регистрация закрыта в " + fmt(to);
return null;
```

`checkIn(user, bookingId, CheckInRequest{channel, seatNumber?, documentChecked})`:
1. Бронь существует, статус `CONFIRMED`. Если `CHECKED_IN` → 409 «Уже зарегистрирован», если `CANCELLED` → 409.
2. Права:
   - `PASSENGER` → только своя бронь, только `ONLINE`;
   - `AGENT/ADMIN` → только `COUNTER`, требуется `documentChecked == true` (иначе 400 «Проверьте документ»).
   - Для обоих каналов рейс должен вылетать из `HOME_CITY`, иначе 409 «Регистрация — в аэропорту вылета» (PRD FR-4.7).
3. Рейс в статусе `SCHEDULED`/`DELAYED`. `checkWindow(...) == null`, иначе 409 с текстом причины.
4. Место:
   - передано новое место → `validateSeat`; на `ECO_LIGHT` при `ONLINE` + `SEAT_FEE`;
   - места нет и новое не передано → `autoAssign` (бесплатно).
5. Транзакция: UPDATE `bookings` (seat, seat_fee, status=`CHECKED_IN`) + INSERT `check_ins` (`boarding_pass_code` — 8 случайных символов, как PNR).
6. Ответ — `BoardingPassDto`.

`BoardingPassDto`: `passengerName, flightNumber, from, to, date, boardingTime (effDep − 40 мин), gate, seat, cabinClass, boardingPassCode, pnr, carryOnKg, needBagDrop` (`true`, если `channel = ONLINE` и `fare.checkedBags > 0`).

Метод `getBoardingPass(user, bookingId)` возвращает тот же DTO для статуса `CHECKED_IN`/`BOARDED`.

Ответ `GET /api/bookings/my` содержит у каждой брони поле `onlineCheckInHint` (результат `checkWindow`). Клиент по нему включает или выключает кнопку и показывает подсказку (FR-4.10).

### 6.6 `BaggageService` — багаж (FR-5)

**`quote(FareType fare, int alreadyAccepted, double weightKg)` (чистая функция)** → `BaggageQuote{allowed, reason, inAllowance, overweight, fee}`:
```java
if (weightKg <= 0)         return reject("Введите вес");
if (weightKg > MAX_BAG_KG) return reject("Место тяжелее 32 кг — оформите как груз");
int index = alreadyAccepted + 1;                       // какое по счёту место
boolean inAllowance = index <= fare.getCheckedBags();
double limit = inAllowance ? fare.getBagMaxKg() : DEFAULT_BAG_LIMIT_KG;
boolean overweight = weightKg > limit;
double fee = (inAllowance ? 0 : EXTRA_BAG_FEE) + (overweight ? OVERWEIGHT_FEE : 0);
return ok(inAllowance, overweight, fee);
```
Примеры для записки:

| Тариф | Место | Вес | Результат |
|-------|-------|-----|-----------|
| Стандарт | 1-е | 21 кг | в норме, 0 BYN |
| Стандарт | 1-е | 27 кг | перевес, 50 BYN |
| Стандарт | 2-е | 18 кг | сверх нормы, 60 BYN |
| Стандарт | 2-е | 27 кг | сверх нормы + перевес, 110 BYN |
| Лайт | 1-е | 15 кг | сверх нормы, 60 BYN |
| Бизнес | 2-е | 30 кг | в норме, 0 BYN |
| любой | — | 33 кг | не принимается |

`add(agent, bookingId, AddBagRequest{weightKg, feePaid})`:
1. Только `AGENT/ADMIN`. Бронь в статусе `CHECKED_IN`. Рейс из `HOME_CITY`, регистрация на стойке ещё не закрыта (`now < effDep − COUNTER_CLOSE`).
2. `quote(...)`: если `!allowed` → 400 с причиной; если `fee > 0 && !feePaid` → 409 «Требуется доплата N BYN».
3. INSERT `baggage`, затем `UPDATE baggage SET tag_number = printf('BAG-%06d', id)`. Вернуть `Bag` с биркой.

`remove(agent, bagId)` [FR-5.5]: только до закрытия стойки.
`list(bookingId)`: места багажа брони. Сумма веса и доплат показывается в карточке.

### 6.7 `BoardingService` — посадка (FR-6)

- `startBoarding(flightId)`: рейс из `HOME_CITY`, статус `SCHEDULED`/`DELAYED` → `BOARDING`.
- `scan(flightId, code)` → `ScanResult{ok, message, passengerName, seat}`:
  1. `check_ins` по `boarding_pass_code`. Нет → «Код не найден».
  2. `booking.flightId != flightId` → «Талон с другого рейса: B2 865».
  3. Рейс не в `BOARDING` → «Посадка не начата».
  4. `booking.status == BOARDED` → «Уже на борту».
  5. Иначе в транзакции: `check_ins.boarded_at = now`, `bookings.status = BOARDED` → «Можно на борт».

  Ошибки сканирования — это нормальный ответ `200` с `ok=false`, а не HTTP-ошибка: так проще отрисовать красную плашку.
- `closeBoarding(flightId, actualDeparture = now, userId)` в транзакции (агент вызывает из статуса `BOARDING`, автопилот 6.14 — также из `SCHEDULED`/`DELAYED`):
  1. Брони рейса со статусом `CHECKED_IN` → `NO_SHOW`.
  2. Их багаж → `OFFLOAD`.
  3. Рейс → `DEPARTED`.
  4. Вернуть `CloseBoardingResult{noShow: [ФИО, место], offload: [бирка, вес]}`.
- `loadSheet(flightId)` → `LoadSheet{booked, checkedIn, boarded, noShow, bagsCount, bagsKg, capacityEconomy, capacityBusiness}`.

### 6.8 `FlightOpsService` — диспетчер (FR-8.2) и машина состояний рейса

```
SCHEDULED ──delay──► DELAYED ──delay──► DELAYED
    │                   │
    ├──startBoarding────┴──► BOARDING ──closeBoarding──► DEPARTED ──► ARRIVED
    │                   │
    └──cancel───────────┴──► CANCELLED   (cancel возможен и из BOARDING)
SCHEDULED/DELAYED ──arrive──► ARRIVED     (для прилетающих в Минск рейсов)
```
- `create(flight)` (админ, `SeedData`): сохранить рейс → `ResourceService.assignOnCreate` (6.12) → событие `CREATED`.
- `delay(flightId, newTime, reason)`: `newTime` позже расписания → `estimated_departure = newTime`, `delay_reason = reason`, статус `DELAYED` → событие `DELAYED` «Задержан до 10:30 (метеоусловия)» → `ResourceService.recheckAfterDelay` (6.12).
  Причины (`reason`): `LATE_AIRCRAFT` «позднее прибытие ВС», `WEATHER` «метеоусловия», `TECHNICAL` «техническая причина», `AIRLINE` «решение авиакомпании», `OTHER` «иное».
- `setResources(flightId, gate?, deskFrom?, deskTo?)` — единственный путь ручной смены гейта и стоек (`PUT /api/admin/flights/{id}/resources`). Пустое поле означает автоподбор (6.12). Проверки: конфликт → 409; размер блока стоек должен совпадать с `aircraft.checkinDesks`, номера должны быть в `1..DESKS`. События: `GATE_CHANGED` «Смена гейта: 5 → 7» и/или `DESKS_CHANGED` «Стойки: 11–14 → 15–18». Статус не меняется.
- `cancel(flightId, userId)`: из `SCHEDULED`/`DELAYED`/`BOARDING`, в одной транзакции:
  1. `UPDATE flights SET status = 'CANCELLED', gate = NULL, desk_from = NULL, desk_to = NULL, baggage_belt = NULL WHERE id = ? AND status IN (…)` (0 строк → 409);
  2. `UPDATE bookings SET status = 'CANCELLED', refund = fare_price + seat_fee, cancelled_by_flight = 1 WHERE flight_id = ? AND status IN ('CONFIRMED','CHECKED_IN','BOARDED')` — полный возврат при любом тарифе (PRD FR-8.3);
  3. `UPDATE baggage SET status = 'OFFLOAD' WHERE booking_id IN (брони рейса)`;
  4. событие `CANCELLED` «Рейс отменён (затронуто N броней)». Пассажиры получат уведомление (6.13).
  Ответ: `{flight, affectedBookings: N, refundTotal}`. Клиент перед вызовом спрашивает подтверждение: «Отменить рейс B2 701? Будет отменено N броней с полным возвратом».
- `startBoarding` → событие `BOARDING_STARTED`. `closeBoarding` → `actual_departure = now` и событие `DEPARTED` «Вылетел в 10:41».
- `arrive(flightId, actualArrival = now, assignBelt = true, userId)`: `actual_arrival = actualArrival` → событие `ARRIVED`. Для прилёта в Минск дополнительно `ResourceService.assignBelt` → событие `BELT_ASSIGNED` «Выдача багажа: лента 3».
- Все изменения рейса и запись события выполняются **в одной транзакции** (`FlightEventService.log(conn, ...)` получает то же соединение).
- Недопустимый переход → 409 «Нельзя перевести рейс из «Вылетел» в «Посадка»».
- `delete(flightId)`: только если броней нет, иначе 409 «На рейс есть N броней — используйте «Отменить рейс»».

### 6.9 `BoardService` — табло (FR-7.1, 7.2)

`board(type /* DEPARTURES | ARRIVALS */, date)` — для вкладки «Табло» внутри программы:
- вылеты — `departure_city = HOME_CITY`, прилёты — `arrival_city = HOME_CITY`, `date(departure_time) = date` (для прилётов `date(arrival_time)`), сортировка по времени.

`live(now)` — для полноэкранного табло (FR-11), один запрос на всё:
- вылеты, где `effectiveDeparture` в `[now − BOARD_PAST, now + BOARD_AHEAD]`; прилёты, где `effectiveArrival` в том же интервале. Сортировка по ожидаемому времени;
- `ticker` — тексты событий типов `DELAYED`, `GATE_CHANGED`, `GATE_AUTO_CHANGED`, `CANCELLED`, `BOARDING_STARTED` за последние `TICKER_PERIOD` по рейсам из этих списков, в формате «B2 701 Стамбул: задержан до 10:30 (метеоусловия)», новые первыми, не больше 10;
- `serverTime` — текущее время сервера (по нему табло рисует часы).

**`statusLabel(flight, type, now)` (чистая функция):**

| Условие | Надпись |
|---------|---------|
| `CANCELLED` | Отменён |
| `ARRIVED`, прошло < `LANDED_LABEL` | Совершил посадку |
| `ARRIVED`, прошло < `BELT_DURATION`, лента назначена | Выдача багажа: лента {belt} |
| `ARRIVED` | Прибыл |
| `DEPARTED` | Вылетел |
| `BOARDING`, до вылета ≤ `BOARDING_ENDING` | Посадка заканчивается, выход {gate} |
| `BOARDING` | Посадка, выход {gate} |
| вылет, сейчас в окне стойки | Регистрация открыта (+ «· задержан до HH:mm», если `DELAYED`) |
| вылет, после закрытия стойки | Регистрация закрыта |
| `DELAYED` | Задерживается до HH:mm |
| прилёт, до прилёта ≤ 1 ч | Ожидается |
| иначе | По расписанию |

`BoardRow`: `flightId, scheduledTime, estimatedTime, actualTime, flightNumber, airline, city, gate, desks ("11–14"), belt, delayReason, statusCode, statusLabel`. `statusCode` нужен клиенту для цвета: `OK` / `WARN` (задержка, «Посадка заканчивается») / `BAD` (отмена) / `DONE` (вылетел, прибыл).

### 6.10 `StatsService` — дашборд (FR-7.5)
Один метод `today()` с несколькими `COUNT`/`SUM` за `date('now','localtime')`: рейсов (вылет/прилёт), броней, зарегистрировано, на борту, багаж мест/кг, задержано, отменено.

### 6.11 `FlightEventService` — хронология и отслеживание (FR-10)
- `log(conn, flightId, type, message, userId)` — INSERT в `flight_events`. Вызывается только из сервисов 6.7, 6.8, 6.12, внутри их транзакций.
- `track(number, date)` → `List<FlightStatusDto>`: рейсы с `flight_number = ?` и `date(departure_time) = ?` (пробелы в номере игнорируются: `B2951` = `B2 951`). Обычно один рейс, иногда два. Нет ни одного → 404 «Рейс не найден».
- `FlightStatusDto`: `flightId, flightNumber, airline, aircraftName, from, to, scheduledDeparture, estimatedDeparture, actualDeparture, scheduledArrival, estimatedArrival, actualArrival, gate, desks, belt, statusLabel, statusCode, timeline`.
- **`timeline(flight, events, now)` (чистая функция)** → `List<TimelineItem{time, text, planned}>`:
  1. Все события рейса → `planned = false`.
  2. Для вылетов из Минска, не отменённых и не вылетевших, — расчётные этапы от `effectiveDeparture`: «Онлайн-регистрация» (−24 ч), «Регистрация на стойках {desks}» (−3 ч), «Регистрация на стойках закрывается» (−40 мин), «Начало посадки, выход {gate}» (−40 мин), «Вылет» (0). `planned = time > now`. Этап «Начало посадки» не показывается, если уже есть событие `BOARDING_STARTED`, а «Вылет» — если есть `DEPARTED`.
  3. Сортировка по времени.

### 6.12 `ResourceService` — гейты, стойки, ленты (FR-12)
Интервалы занятости (от ожидаемого времени, 6.1):

| Ресурс | Кому | Интервал |
|--------|------|----------|
| гейт | вылет из Минска | `[effDep − GATE_BEFORE, effDep + GATE_AFTER)` |
| блок стоек `desk_from..desk_to` | вылет из Минска | `[effDep − COUNTER_OPEN, effDep − COUNTER_CLOSE)` |
| лента | прилёт в Минск | `[actual_arrival, actual_arrival + BELT_DURATION)` — лента назначается только при «Прибыл» |

**Чистые функции** (хороший пример алгоритма для записки — та же идея, что проверка пересечения записей у коллеги):
```java
static boolean overlaps(LocalDateTime aStart, LocalDateTime aEnd, LocalDateTime bStart, LocalDateTime bEnd) {
    return aStart.isBefore(bEnd) && bStart.isBefore(aEnd);
}
static boolean desksOverlap(int aFrom, int aTo, int bFrom, int bTo) {
    return aFrom <= bTo && bFrom <= aTo;
}
```
- `findGateConflict(gate, interval, excludeFlightId)` → рейс-конфликт или `null`. Перебираются не отменённые вылеты из Минска с тем же `gate` за день вылета ± 1 день (интервалы короткие, этого достаточно).
- `findDeskConflict(from, to, interval, excludeFlightId)` — то же для стоек, конфликт = `desksOverlap && overlaps`.
- `freeGate(interval, excludeFlightId)` → первый номер `1..GATES` без конфликта или `null`.
- `freeDesks(count, interval, excludeFlightId)` → первый блок `[d, d+count−1]`, `d = 1..DESKS−count+1`, без конфликта или `null`.
- `assignOnCreate(conn, flight)`: вылет из Минска — если гейт/стойки не указаны, `freeGate`/`freeDesks(aircraft.checkinDesks)`; если указаны — проверка, при конфликте 409 «Гейт 5 занят рейсом B2 953 (09:10–10:10)». Если свободного нет — ресурс остаётся пустым + событие `RESOURCE_MISSING`. Прилёт — ресурсы не назначаются (лента при «Прибыл»).
- `recheckAfterDelay(conn, flight, userId)` → `List<String> warnings`:
  - текущий гейт конфликтует → `freeGate` → обновить, событие `GATE_AUTO_CHANGED` «Гейт изменён автоматически: 5 → 7 (конфликт с B2 953)»; свободного нет → `gate = NULL`, событие `RESOURCE_MISSING` «Нет свободного гейта — назначьте вручную»;
  - то же для стоек (`DESKS_CHANGED`);
  - тексты возвращаются диспетчеру в ответе `POST /delay` и показываются в `JOptionPane`.
  - Задержка одного рейса не сдвигает другие рейсы: переназначается только задержанный.
- `assignBelt(conn, flight)`: `freeBelt` для интервала от `actual_arrival`; если все заняты — лента с самым ранним окончанием занятости (лента не может «закончиться», в отличие от гейта).
- `occupancy(date, type)` [S] → для экрана «Ресурсы»: `List<{resource, flightNumber, from, to}>`.

### 6.13 `NotificationService` — уведомления пассажиру (FR-10.5)
`poll(user, afterId)` → `NotificationsResponse{lastId, items: [{eventId, flightNumber, time, message}]}`:
- только для роли `PASSENGER`; события по рейсам, где у пассажира бронь в статусе `CONFIRMED`, `CHECKED_IN` или `BOARDED`, **или** бронь с `cancelled_by_flight = 1` (иначе об отмене рейса никто бы не узнал: брони к этому моменту уже отменены);
- только типы `DELAYED`, `GATE_CHANGED`, `GATE_AUTO_CHANGED`, `CANCELLED`, `BOARDING_STARTED`, `BELT_ASSIGNED` (PRD FR-10.5). `items[].message` = `flightNumber + ": " + flight_events.message`;
- `lastId` всегда считается по всем событиям, а не только по отфильтрованным, чтобы курсор не стоял на месте;
- `afterId = 0` (первый запрос после входа) → вернуть только `lastId = MAX(flight_events.id)` и пустой `items`. Поэтому старые события не всплывают как уведомления (FR-10.5);
- иначе — события с `id > afterId`, `lastId` = максимальный `id` из них (или прежний).

### 6.14 `AutopilotService` — автопилот статусов (PRD FR-13)
Запуск: `Executors.newSingleThreadScheduledExecutor().scheduleAtFixedRate(this::tick, 10, AUTOPILOT_PERIOD_SEC, SECONDS)`. Внутри `tick` любое исключение ловится и пишется в лог, иначе планировщик молча остановится.

**`decide(flight, now)` (чистая функция)** → `NONE | DEPART | ARRIVE | ARRIVE_WITH_BELT`:
```java
boolean fromHome = HOME_CITY.equals(f.getDepartureCity());
boolean toHome   = HOME_CITY.equals(f.getArrivalCity());
String st = f.getStatus();
if (fromHome && Set.of("SCHEDULED","DELAYED","BOARDING").contains(st)
        && !now.isBefore(effectiveDeparture(f).plus(AUTO_DEPART_AFTER))) return DEPART;
if (toHome && Set.of("SCHEDULED","DELAYED").contains(st)
        && !now.isBefore(effectiveArrival(f)))
    return now.isBefore(effectiveArrival(f).plus(BELT_DURATION)) ? ARRIVE_WITH_BELT : ARRIVE;
return NONE;
```
`tick()`:
1. Выбрать кандидатов SQL-запросом: не отменённые рейсы со статусом из списков выше и временем вылета или прилёта ≤ now (с запасом ±1 день на задержку), затем `decide` для каждого.
2. `DEPART` → `BoardingService.closeBoarding(flightId, actualDeparture = effectiveDeparture, userId = null)`. Это тот же метод, что вызывает агент: NO_SHOW, OFFLOAD, `DEPARTED`, событие `DEPARTED`. Для этого `closeBoarding` получает параметры «фактическое время» и «кто», и из статусов `SCHEDULED`/`DELAYED` тоже допускается (только для автопилота).
3. `ARRIVE` / `ARRIVE_WITH_BELT` → `FlightOpsService.arrive(flightId, actualArrival = effectiveArrival, assignBelt = (… == ARRIVE_WITH_BELT), userId = null)`.
4. Гонка с диспетчером: в каждом методе первая команда транзакции — `UPDATE flights SET status = ? WHERE id = ? AND status IN (…)`. Если обновлено 0 строк (диспетчер успел раньше), транзакция откатывается и рейс пропускается (PRD FR-13.4).
5. Начало посадки автопилот не выполняет (FR-13.2).

После `--reset-demo` или долгого простоя первый `tick` разом доводит прошлые рейсы. Их события `DEPARTED`/`ARRIVED` в бегущую строку не попадают (её типы — в 6.9), а `BELT_ASSIGNED` для давно прилетевших не создаётся (`ARRIVE` без ленты), поэтому лавины уведомлений не будет.


### 6.15 Правила изменения и удаления (PRD FR-14)
Вспомогательный SQL (используется ниже):
```sql
-- активные брони пассажира
SELECT b.pnr, f.flight_number, f.departure_time FROM bookings b JOIN flights f ON f.id = b.flight_id
WHERE b.passenger_id = ? AND b.status IN ('CONFIRMED','CHECKED_IN','BOARDED')
  AND f.status NOT IN ('DEPARTED','ARRIVED','CANCELLED');
```
**`PassengerService.delete(admin, id)`** → `DeleteResult{action: DELETED | ANONYMIZED, message}`, в одной транзакции:
1. Пассажир не найден → 404; уже `anonymized` → 409 «Данные пассажира уже удалены».
2. Есть активные брони → 409 «У пассажира есть активные брони: K7QF3M (B2 701, 17.12), …. Сначала отмените их».
3. `COUNT(*) FROM bookings WHERE passenger_id = ?` = 0 → `DELETE FROM users WHERE passenger_id = ?` (аккаунт без истории удаляется вместе с ним), затем `DELETE FROM passengers` → `DELETED`.
4. Иначе → `UPDATE passengers SET first_name = 'Пассажир', last_name = 'удалён', passport_number = 'DELETED-' || id, phone = NULL, email = NULL, anonymized = 1`; `UPDATE users SET blocked = 1 WHERE passenger_id = ?`; удалить его токены из памяти → `ANONYMIZED`, «Персональные данные удалены, история поездок сохранена (N броней)».

**`PassengerService.update(user, id, data)`**:
- `anonymized = 1` → 409;
- меняются `first_name`/`last_name`/`passport_number` и есть бронь `CHECKED_IN`/`BOARDED` на рейс не в `DEPARTED`/`ARRIVED`/`CANCELLED` → 409 «Пассажир зарегистрирован на B2 701 — данные документа менять нельзя»;
- дубликат паспорта (ошибка уникальности) → 409 «Пассажир с таким паспортом уже есть».
- `PassengerDAO.search` и `BookingService.create` пропускают `anonymized = 1` (на такого пассажира бронь → 409).

**`FlightOpsService.update(admin, id, newFlight)`** — сравнивает новые значения со старыми:
- статус `DEPARTED`/`ARRIVED`/`CANCELLED` → 409 «Рейс завершён или отменён — редактирование недоступно»;
- `n = COUNT(*) FROM bookings WHERE flight_id = ? AND status <> 'CANCELLED'`; если `n = 0`, разрешено всё (кроме `status`, он меняется только действиями 6.8). Если время изменилось, после сохранения вызывается `ResourceService.recheckAfterDelay`;
- если `n > 0`:
  - изменились `flight_number`, `departure_city`, `arrival_city`, `departure_airport`, `arrival_airport` → 409 «На рейс есть n броней — маршрут менять нельзя, отмените рейс»;
  - изменились `departure_time`/`arrival_time` → 409 «На рейс есть n броней — время меняется через «Задержать»»;
  - изменился `aircraft_type_id` → `SeatMapService.buildSeats(newType)`. Каждый занятый `seat_number` должен существовать там с тем же `cabinClass`, и для каждого класса `activeBookings ≤ capacity(newType, class)`. Иначе 409 «Места 27A, 28C отсутствуют в Embraer 195» / «В Embraer 195 только 8 мест бизнес-класса, продано 10»;
  - `airline` и цены — без ограничений. Удаление тарифа из `flight_fares`, по которому есть брони (любые, кроме отменённых) → 409.
- Правки через форму событий в хронологии не создают: это не операционные события для табло. Если сменился тип ВС, блок стоек пересчитывается через `ResourceService`, потому что у нового типа может быть другое `checkinDesks`.

**`FlightOpsService.delete(admin, id)`**: `COUNT(*) FROM bookings WHERE flight_id = ?` (включая отменённые) > 0 → 409 «На рейс есть N броней — используйте «Отменить рейс»». Иначе `DELETE` (события и цены удаляются каскадом).

**`UserService.setBlocked(admin, userId, blocked)`** (6.16): себя → 409; `blocked = 1` → удалить все токены этого пользователя из `ConcurrentHashMap`. `AuthService.login` для `blocked = 1` → 403 «Учётная запись заблокирована».

**`StatsService`**: пассажиры считаются с `anonymized = 0`, брони — с `status <> 'CANCELLED'`.

### 6.16 `AuthService` и `UserService` — вход и учётные записи (PRD FR-8.5–8.8)
Хеширование не меняется: PBKDF2WithHmacSHA256, 120 000 итераций, соль 16 байт — текущий код `AuthService`.

**Сеансы.** `Map<String, Session> sessions = new ConcurrentHashMap<>()`, где `Session{userId, role}`. Токен — `UUID.randomUUID().toString()`. При каждом запросе `Request.user()` берёт `Session` по токену, иначе 401. Вспомогательный метод `dropSessions(userId)` удаляет все токены пользователя (`sessions.values().removeIf(...)`). На 401 клиент закрывает `MainFrame` и открывает `LoginFrame` с сообщением «Сеанс завершён, войдите снова».

**`login(username, password)`**: пользователь не найден или хеш не совпал → 401 «Неверный логин или пароль» (одинаково в обоих случаях); `blocked = 1` → 403 «Учётная запись заблокирована» (только после верного пароля). Ответ `LoginResponse{token, userId, username, role, passengerId}`.

**`register(RegisterRequest{username, password, firstName, lastName, passport, phone, email})`**, в одной транзакции:
1. Проверки: логин непустой и свободен (иначе 409 «Логин занят»), пароль ≥ 8, имя, фамилия и паспорт непустые.
2. `PassengerDAO.findByPassport(passport)`:
   - не найден → INSERT `passengers` + INSERT `users(role = 'PASSENGER', passenger_id)` → «Регистрация завершена»;
   - найден, `NOT EXISTS (SELECT 1 FROM users WHERE passenger_id = p.id)` и `lastName.equalsIgnoreCase(p.lastName.trim())` → INSERT `users` с этим `passenger_id`; если имя, телефон или email в форме другие — `PassengerService.update` по правилам 6.15 (при отказе 409 запись не меняется, аккаунт всё равно создаётся) → «Мы нашли ваши поездки (N броней)»;
   - иначе → 409 «Пассажир с таким паспортом уже зарегистрирован. Обратитесь к сотруднику аэропорта».
3. После регистрации клиент сразу выполняет `login`.

**`UserService`** (только `ADMIN`):
- `list(query)` → `UserView{id, username, role, passengerName, blocked}`;
- `createStaff(username, tempPassword, role ∈ {AGENT, ADMIN})` → 409 при занятом логине, 400 при пароле < 8 или другой роли;
- `setRole(id, role ∈ {AGENT, ADMIN})`: пользователь-`PASSENGER` → 409 «Аккаунт пассажира нельзя сделать сотрудником — создайте отдельный»; `id == admin.id` и понижение → 409; затем `dropSessions(id)`;
- `setBlocked(id, blocked)`: `id == admin.id` → 409; `dropSessions(id)` при блокировке;
- `resetPassword(id, newPassword)`: новая соль и хеш, `dropSessions(id)`;
- `changeOwnPassword(user, oldPassword, newPassword)` [S]: проверка старого → 403 «Неверный пароль».
- **Последний администратор.** Перед понижением или блокировкой: `SELECT COUNT(*) FROM users WHERE role = 'ADMIN' AND blocked = 0 AND id <> ?` = 0 → 409 «В системе должен остаться хотя бы один администратор». Себя понизить или заблокировать нельзя и так, но проверка нужна и для блокировки другого администратора.
## 7. HTTP API

### 7.1 Общие правила
- Базовый адрес `http://<host>:8080/api`. Тело запроса и ответа — JSON, `Content-Type: application/json; charset=utf-8`.
- Авторизация: `POST /api/auth/login` возвращает `token`. Дальше заголовок `Authorization: Bearer <token>`.
- Токены хранятся на сервере в `ConcurrentHashMap<String, User>` (токен — `UUID.randomUUID()`). После перезапуска сервера нужно войти заново — для учебного проекта это нормально.
- Ошибка — всегда JSON `{"error": "Текст для пользователя"}`:

| Код | Когда |
|-----|-------|
| 200 | Успех (для простоты один код и для чтения, и для создания) |
| 400 | Неверные данные (нет поля, место 99Z, вес > 32) |
| 401 | Нет токена или токен неверный |
| 403 | Не та роль или чужая бронь |
| 404 | Объект не найден |
| 409 | Конфликт правил: место занято, вне окна регистрации, нужна доплата, недопустимый статус |
| 500 | Непредвиденная ошибка (пишется в лог сервера) |

### 7.2 Маршруты (таблица 2.1 для записки)

| Метод и путь | Назначение | Доступ |
|--------------|-----------|--------|
| `POST /api/auth/register` | Регистрация пассажира или привязка к существующему по паспорту + фамилии (6.16) | Гость |
| `POST /api/auth/change-password` | Сменить свой пароль [S] | Все, кроме гостя |
| `POST /api/auth/login` · `POST /api/auth/logout` | Вход / выход | Гость / все |
| `GET /api/board?type=DEPARTURES&date=` | Табло | Все |
| `GET /api/cities` | Список городов для поиска | Все |
| `GET /api/flights/search?from=&to=&date=&flex=&class=&timeFrom=&timeTo=` | Поиск рейсов + календарь цен + ближайшие вне интервала | Все |
| `GET /api/flights/{id}` | Рейс + тарифы с правилами | Все |
| `GET /api/flights/{id}/seats` | Схема салона | Все |
| `POST /api/bookings` | Создать бронь | Пассажир, агент |
| `GET /api/bookings/my` | Мои поездки | Пассажир |
| `GET /api/bookings?query=` | Поиск брони (PNR / фамилия / паспорт) | Агент, админ |
| `POST /api/bookings/{id}/cancel` | Отмена | Владелец, агент |
| `PUT /api/bookings/{id}/seat` | Сменить место [S] | Владелец, агент |
| `POST /api/bookings/{id}/check-in` | Регистрация (ONLINE / COUNTER) | Пассажир / агент |
| `GET /api/bookings/{id}/boarding-pass` | Посадочный талон | Владелец, агент |
| `GET /api/bookings/{id}/baggage` | Багаж брони | Владелец, агент |
| `GET /api/bookings/{id}/baggage/quote?weight=` | Расчёт доплаты до приёма | Агент |
| `POST /api/bookings/{id}/baggage` | Принять место багажа | Агент |
| `DELETE /api/baggage/{id}` | Удалить ошибочное место | Агент |
| `POST /api/flights/{id}/boarding/start` | Начать посадку | Агент, админ |
| `POST /api/flights/{id}/boarding/scan` | Проверить талон на гейте | Агент |
| `POST /api/flights/{id}/boarding/close` | Завершить посадку | Агент, админ |
| `GET /api/flights/{id}/load-sheet` | Ведомость загрузки | Агент, админ |
| `GET /api/passengers?query=` · `POST` · `PUT /{id}` | Пассажиры (правила редактирования — 6.15) | Агент, админ |
| `DELETE /api/passengers/{id}` | Удаление или обезличивание → `{action, message}` | Админ |
| `PUT /api/admin/users/{id}/blocked` | Заблокировать / разблокировать `{blocked}` | Админ |
| `POST /api/admin/users` | Создать сотрудника `{username, password, role}` | Админ |
| `POST /api/admin/users/{id}/reset-password` | Сбросить пароль `{newPassword}` | Админ |
| `GET /api/stats/today` | Дашборд | Агент, админ |
| `GET/POST /api/admin/flights` · `PUT/DELETE /api/admin/flights/{id}` | CRUD рейсов (с ценами тарифов) | Админ |
| `POST /api/admin/flights/{id}/delay` · `/cancel` · `/arrive` | Диспетчерские действия. `delay`: `{newTime, reason}` → `{flight, warnings[]}`. Гейт и стойки меняются через `PUT …/resources` | Админ |
| `GET /api/admin/aircraft-types` | Типы ВС для формы рейса | Админ |
| `GET /api/admin/users?query=` · `PUT /api/admin/users/{id}/role` | Список пользователей, смена роли AGENT ↔ ADMIN | Админ |
| `GET /api/board/live` | Полноэкранное табло: вылеты, прилёты, бегущая строка, время сервера | Все |
| `GET /api/flights/track?number=&date=` | Отслеживание рейса (карточка + хронология) | Все |
| `GET /api/notifications?afterId=` | Новые события по моим рейсам | Пассажир |
| `PUT /api/admin/flights/{id}/resources` | Назначить гейт / стойки вручную (`{gate, deskFrom, deskTo}`, пустое = автоподбор) | Админ |
| `GET /api/admin/resources?date=&type=GATE\|DESK\|BELT` | Занятость ресурсов [S] | Админ |

### 7.3 Примеры

**Поиск**
```
GET /api/flights/search?from=Минск&date=2026-12-16&flex=3&class=BUSINESS
200
{
  "flights": [
    { "flightId": 42, "flightNumber": "B2 701", "airline": "Belavia",
      "from": "Минск", "to": "Стамбул",
      "departureTime": "2026-12-16T09:15", "arrivalTime": "2026-12-16T12:10",
      "durationMinutes": 175, "status": "SCHEDULED",
      "freeEconomy": 104, "freeBusiness": 7,
      "minPriceEconomy": 310.0, "minPriceBusiness": 890.0 }
  ],
  "calendar": [
    { "date": "2026-12-13", "minPrice": null },
    { "date": "2026-12-16", "minPrice": 890.0 }
  ]
}
```

**Бронь**
```
POST /api/bookings
{ "flightId": 42, "fareCode": "BUSINESS", "seatNumber": "2A" }
200
{ "id": 315, "pnr": "K7QF3M", "seatNumber": "2A", "farePrice": 890.0, "seatFee": 0.0,
  "total": 890.0, "status": "CONFIRMED" }

409 { "error": "Место 2A уже занято" }
```

**Расчёт багажа**
```
GET /api/bookings/315/baggage/quote?weight=27.5
200 { "allowed": true, "inAllowance": true, "overweight": false, "fee": 0.0,
      "allowanceText": "2 места до 32 кг" }
```

### 7.4 Устройство сервера

**`Router`** — обработчик для `HttpServer`, регистрируется один раз: `server.createContext("/api", router)`.
```java
public class Router implements HttpHandler {
    interface Action { Object handle(Request req) throws Exception; }
    private record Route(String method, Pattern pattern, Action action) {}
    private final List<Route> routes = new ArrayList<>();

    public void add(String method, String path, Action action) {
        // "/api/bookings/{id}/check-in" → "^/api/bookings/(\d+)/check-in$"
        String regex = "^" + path.replaceAll("\\{\\w+}", "(\\\\d+)") + "$";
        routes.add(new Route(method, Pattern.compile(regex), action));
    }

    @Override public void handle(HttpExchange ex) throws IOException {
        try {
            for (Route r : routes) {
                Matcher m = r.pattern.matcher(ex.getRequestURI().getPath());
                if (r.method.equals(ex.getRequestMethod()) && m.matches()) {
                    Object result = r.action.handle(new Request(ex, m));
                    Json.send(ex, 200, result);
                    return;
                }
            }
            Json.send(ex, 404, new ErrorResponse("Маршрут не найден"));
        } catch (ApiException e) {
            Json.send(ex, e.status, new ErrorResponse(e.getMessage()));
        } catch (Exception e) {
            e.printStackTrace();
            Json.send(ex, 500, new ErrorResponse("Внутренняя ошибка сервера"));
        }
    }
}
```
- `Request`: `pathId(i)`, `query("date")` (с `URLDecoder.decode(..., UTF_8)` — города кириллицей), `body(Class<T>)` через Gson, `user()` — достаёт пользователя по токену или бросает 401, `requireRole("AGENT","ADMIN")` — бросает 403.
- `Json.send`: `gson.toJson(obj)` → байты UTF-8 → `sendResponseHeaders(code, bytes.length)` → записать → закрыть.
- `ServerMain`:
  ```java
  DatabaseConnection.initializeDatabase();
  SeedData.ensureDemoData();   // перед этим: if (--reset-demo) Files.deleteIfExists(dbPath)
  HttpServer server = HttpServer.create(new InetSocketAddress(8080), 0);
  server.createContext("/api", Routes.build());   // все router.add(...) в одном месте
  server.setExecutor(Executors.newFixedThreadPool(8));
  server.start();
  AutopilotService.start();     // 6.14, отдельный поток раз в 60 с
  ```
- Ответ сканирования на гейте (`ok=false`) — это `200`. Бизнес-ошибки бросаются через `throw new ApiException(409, "...")`.

### 7.5 Устройство клиента

- **`ApiClient`** (один экземпляр на приложение): `HttpClient`, `baseUrl` из `client.properties`, `token`.
  - `get(path, Class<T>)`, `post(path, body, Class<T>)`, `put`, `delete`. Для списков — вариант с `TypeToken`.
  - Код ≥ 400 → прочитать `{"error"}` → `throw new ApiException(code, error)`.
  - `ConnectException` → `ApiException(0, "Нет связи с сервером")`.
  - Кириллица в параметрах кодируется через `URLEncoder.encode(value, UTF_8)`.
- **`UiAsync.run(Callable<T> call, Consumer<T> onOk)`** — обёртка над `SwingWorker`: запрос идёт в фоне, результат или `JOptionPane` с текстом ошибки показывается в потоке EDT. Все сетевые вызовы из панелей идут через неё, поэтому окно не «замерзает».
- **Автообновление** (FR-7.3): `javax.swing.Timer` — 15 с в `BoardPanel`, `FlightStatusPanel` и `BoardFrame`, 30 с в `DashboardPanel`. Таймер запускается, когда панель показана, и останавливается при выходе из системы. Пока предыдущий запрос не вернулся, новый не отправляется (флаг `loading`).
- **Уведомления** (FR-10.5): для роли `PASSENGER` в `MainFrame` работает таймер 15 с → `GET /api/notifications?afterId=lastId`. Новые элементы добавляются в список, счётчик на кнопке «Уведомления (N)» растёт, последнее сообщение показывается на 5 секунд всплывающей подсказкой у кнопки (`JWindow` без фокуса — не блокирует работу, в отличие от `JOptionPane`). Если открыт `MyTripsPanel`, он перезагружается.
- **`BoardFrame`** (FR-11):
  - `setUndecorated(true)`, `setExtendedState(MAXIMIZED_BOTH)`, тёмный фон, крупный шрифт; `Esc` закрывает;
  - таймер данных 15 с → `GET /api/board/live`; таймер страниц 15 с → следующая страница (12 строк) по кругу «вылеты стр. 1..N → прилёты стр. 1..M»;
  - часы: таймер 1 с, время = `serverTime` из последнего ответа + сколько прошло на клиенте с момента ответа;
  - бегущая строка: `JLabel`, который таймер (40 мс) сдвигает влево на 2 px, в конце строки — сначала;
  - нет связи → оставить последние данные и показать красную плашку «Нет связи с сервером, данные на ЧЧ:ММ»;
  - `BoardTable` (общая с `BoardPanel`) — `JTable` + рендерер, красящий строку по `statusCode`.
- `MainFrame(user)` строит боковое меню по `user.getRole()` (PRD, раздел 9). `user == null` — гость: `ApiClient` шлёт запросы без заголовка `Authorization`. Нажатие «Забронировать» у гостя открывает `LoginFrame` как модальный диалог; после входа `MainFrame` пересоздаётся с пользователем и возвращается в поиск.

## 8. Изменения в существующих классах

| Было | Станет |
|------|--------|
| `database.sql`: `flights.flight_number UNIQUE` | `UNIQUE (flight_number, departure_time)` — сейчас рейс с одним номером нельзя завести на разные дни, а табло и поиск «завтра/послезавтра» требуют ежедневных рейсов. Русские статусы в `DEFAULT` и в индексе `WHERE status != 'Отменено'` заменяются на коды (раздел 4.1) |
| В git лежат `target/` и `database/airport.db` | Убрать из репозитория (`git rm -r --cached target database/airport.db`) и добавить в `.gitignore`. БД создаётся при первом запуске сервера (и заново при `--reset-demo`), демо-рейсы досоздаются при каждом запуске (4.3) |
| `src/main/resources/archetype-resources/`, `META-INF/maven/archetype.xml` | Удалить: это остатки шаблона Maven |
| `src/main/java/airport/TEST DATA 1..3` | Заменяются на `SeedData` (раздел 4.3). Если файлы с тестовыми данными нужны, перенести их в `docs/` — в пакете исходников им не место |
| `Main` | Разделяется на `server/ServerMain` и `client/ClientMain` |
| `DatabaseConnection` | Переезжает в `server/database`, добавляются `busy_timeout` и WAL |
| `model/*` | Переезжают в `common/model`. `Flight`: −`totalSeats`, +`estimatedDeparture`, +`aircraftTypeId`. `Booking`: +`pnr`, +`fareCode`, +`farePrice`, +`seatFee`, +`createdAt`. `User`: +`passengerId`. Статусы — коды (`SCHEDULED`, `CONFIRMED`…), перевод на русский в `ui/Labels.java` |
| `dao/*` | Переезжают в `server/dao`. `PassengerDAO`: +`findById`, +`search(query)`. `FlightDAO.search(String)` заменяется на `SearchService`. `BookingDAO`: +`findById`, +`findByPnr`, +`findView(query)`, +`countActiveByClass(flightId)`, +`updateStatus` |
| `AuthService` | Переезжает на сервер. `register` получает данные пассажира и создаёт `passengers` + `users(role=PASSENGER)` или привязывает аккаунт к существующему пассажиру (6.16). + сеансы и токены, проверка `blocked`. Новый `UserService` для раздела «Пользователи». `PassengerDAO` + `findByPassport` |
| `LoginFrame` | Вызывает `ApiClient.login`. Форма регистрации с ФИО и паспортом. Кнопки «Продолжить без входа» (открывает `MainFrame(null)` — гостевое меню) и «Табло на весь экран» (`BoardFrame`) |
| `DashboardPanel` | Данные из `/api/stats/today`, автообновление |
| `FlightsPanel` | → `FlightsAdminPanel`: выбор типа ВС из списка, цены тарифов, кнопки «Задержать / Гейт / Отменить / Прибыл», «Ведомость загрузки» |
| `SchedulePanel` | → `BoardPanel` (табло по дням с реальным фильтром и автообновлением) + новый `BoardFrame` (полноэкранное табло) |
| `PassengersPanel` | + поле поиска. Работает через API. «Удалить» показывает ответ сервера (удалён / обезличен / отказ со списком PNR). В диалоге редактирования поля документа заблокированы, если сервер вернул 409 |
| `BookingsPanel` | Удаляется. Вместо неё `SearchPanel` + `BookingWizardDialog` + `MyTripsPanel` (пассажир) и поиск брони в `CheckInCounterPanel` (агент) |

## 9. Экраны (для раздела «Макет»)

**Поиск рейсов (`SearchPanel`)**
```
┌ Поиск рейсов ────────────────────────────────────────────────────────────┐
│ Откуда [Минск ▼]  Куда [Любой город ▼]  Класс [Любой ▼]                  │
│ Дата [16.12.2026] (Сегодня)(Завтра)(Послезавтра)  [x] ±3 дня  [Найти]   │
│ ┌ 13.12 ┬ 14.12 ┬ 15.12 ┬[16.12]┬ 17.12 ┬ 18.12 ┬ 19.12 ┐               │
│ │  —    │ 290   │ 310   │ 310   │ 450   │ 280   │ 300   │ BYN от         │
│ └───────┴───────┴───────┴───────┴───────┴───────┴───────┘               │
│ Рейс    Куда       Вылет  Прилёт  В пути  Эконом       Бизнес            │
│ B2 701  Стамбул    09:15  12:10   2ч55м   104 / 310    7 / 890           │
│ B2 953  С.-Петерб. 11:40  13:05   1ч25м   58 / 180     0 / —             │
│                                                     [Выбрать тариф ►]    │
└──────────────────────────────────────────────────────────────────────────┘
```

**Выбор места (`SeatMapDialog`)**
```
┌ B2 701 · Boeing 737-800 ───────────── [x] Только у окна  [ ] У прохода ┐
│          A  C     D  F                    ■ занято  □ свободно  ▣ выбрано │
│ Бизнес 1 □  ■     □  □                                                     │
│        2 ▣  □     ■  □                                                     │
│        3 □  □     □  ■                                                     │
│          A  B  C     D  E  F                                               │
│ Эконом 4 □  □  ■     □  □  □                                               │
│  ...  14 □  □  □  ⚠  □  □  □   ⚠ аварийный ряд                             │
│ Место 2A · Бизнес · у окна · 0 BYN                  [Отмена] [Выбрать]     │
└─────────────────────────────────────────────────────────────────────────────┘
```
Реализация: `JPanel` с `GridBagLayout`, одна `JToggleButton` на место, пустая колонка на месте `-` в раскладке. Цвет фона задаётся по `cabinClass`/`occupied`, подсказка (`setToolTipText`) — «12A · Эконом · у окна».

**Стойка регистрации (`CheckInCounterPanel`)**
```
┌ Стойка регистрации ───────────────── Найти: [K7QF3M        ] [Найти] ┐
│ Иванов Иван · паспорт MP1234567 · B2 701 Минск→Стамбул 09:15         │
│ Тариф: Эконом Стандарт · норма: 1 место до 23 кг · место: 14C [Сменить]│
│ [x] Документ проверен                             [Зарегистрировать] │
│ ─ Багаж ───────────────────────────────────────────────────────────  │
│ Вес, кг [27.5]  → перевес, доплата 50 BYN  [x] Доплата получена [Принять]│
│ BAG-000123  21.0 кг  0 BYN     [Удалить]                              │
│ Итого: 1 место, 21.0 кг                       [Посадочный талон]      │
└──────────────────────────────────────────────────────────────────────┘
```
Расчёт доплаты обновляется при вводе веса — запрос к `/baggage/quote`.

**Полноэкранное табло (`BoardFrame`)**
```
███ НАЦИОНАЛЬНЫЙ АЭРОПОРТ МИНСК ███  ВЫЛЕТЫ / DEPARTURES  стр. 1/2      17.12.2026  09:41:27
 ВРЕМЯ  ОЖИД.   РЕЙС    АВИАКОМПАНИЯ  НАПРАВЛЕНИЕ  СТОЙКИ  ВЫХОД  СТАТУС
 09:15  10:30   B2 701  Belavia       Стамбул      11–14   7      Задерживается до 10:30   (жёлтый)
 09:55          B2 953  Belavia       С.-Петербург 15–16   3      Посадка заканчивается    (жёлтый)
 10:30          B2 951  Belavia       Москва       1–2     4      Регистрация открыта
 11:40          B2 735  Belavia       Тбилиси      5–8     —      По расписанию
 ◄ B2 701 Стамбул: задержан до 10:30 (метеоусловия) · B2 701: гейт изменён автоматически 5 → 7 ◄
```

**Статус рейса (`FlightStatusPanel`)**
```
┌ Статус рейса ─────────────── Рейс [B2 701] Дата [16.12.2026] [Найти] ┐
│ B2 701 · Belavia · Boeing 737-800      Минск → Стамбул                │
│ Вылет:  по расписанию 09:15 · ожидается 10:30 · факт —                │
│ Прилёт: по расписанию 12:10 · ожидается 13:25                         │
│ Стойки 11–14 · Выход 7                 ЗАДЕРЖИВАЕТСЯ ДО 10:30         │
│ ─ Хронология ───────────────────────────────────────────────────────  │
│ 15.12 10:30  Онлайн-регистрация открыта                               │
│ 16.12 07:30  Регистрация на стойках 11–14                             │
│ 16.12 08:02  Задержан до 10:30 (метеоусловия) — admin                 │
│ 16.12 08:02  Гейт изменён автоматически: 5 → 7 (конфликт с B2 953)    │
│ 16.12 09:50  Начало посадки, выход 7                          (план)  │
│ 16.12 10:30  Вылет                                            (план)  │
└───────────────────────────────────────────────────────────────────────┘
```

**Остальные экраны** (описать в записке кратко):
- `BaggageDropPanel` — то же, но без блока регистрации;
- `GatePanel` — выбор рейса, поле кода талона, большая зелёная или красная плашка, счётчик «На борту X из Y», кнопки «Начать посадку» и «Завершить посадку», окно со списком «Не явились / снять багаж»;
- `BoardPanel` — вкладки «Вылеты/Прилёты», цветные статусы;
- `MyTripsPanel` — карточки броней с кнопками;
- `BoardingPassDialog` — талон и «Сохранить PNG» (`BufferedImage` + `panel.paint(g)` + `ImageIO.write`);
- `SearchPanel` — дополнительно поля «Время вылета с/до» и кнопки «Утро/День/Вечер/Ночь»; при пустом результате — строка «В выбранное время рейсов нет. Ближайшие: [07:10] [15:20]» с кликабельными рейсами;
- `FlightsAdminPanel` — в диалоге задержки выбор причины; после задержки — окно с `warnings`; поля «Гейт» и «Стойки» с кнопкой «Подобрать автоматически»;
- `NotificationsDialog` — список уведомлений с временем;
- `ResourcesPanel` [S] — дата + тип ресурса → таблица «ресурс / рейс / с / до».

## 10. Диаграммы для записки

1. **Use-case** (рисунок 2.1): акторы Гость, Пассажир, Агент, Администратор; варианты использования — из PRD, раздел 4. Нарисовать в draw.io.
2. **Структурная схема** (рисунок 2.2): схема из раздела 1 этой спецификации.
3. **ER-диаграмма** (рисунок 2.3): раздел 4.2.
4. **Последовательность онлайн-регистрации** (рисунок 2.4):
```mermaid
sequenceDiagram
    participant P as Пассажир (Swing)
    participant S as Сервер
    participant DB as SQLite
    P->>S: GET /api/bookings/my
    S->>DB: SELECT bookings JOIN flights
    S-->>P: 200 [бронь, onlineCheckInHint = null]
    P->>S: GET /api/flights/42/seats
    S-->>P: 200 схема салона
    P->>S: POST /api/bookings/315/check-in {ONLINE, seat 14C}
    S->>S: checkWindow, validateSeat
    S->>DB: UPDATE bookings; INSERT check_ins (транзакция)
    S-->>P: 200 посадочный талон
```
5. **Состояния рейса** (рисунок 2.5): раздел 6.8.
6. **Последовательность «задержка → автопереназначение гейта → табло»** (рисунок 2.6):
```mermaid
sequenceDiagram
    participant A as Диспетчер (Swing)
    participant S as Сервер
    participant DB as SQLite
    participant B as Табло (другой ПК)
    A->>S: POST /api/admin/flights/42/delay {10:30, WEATHER}
    S->>DB: UPDATE flights; INSERT flight_events DELAYED
    S->>S: recheckAfterDelay: гейт 5 занят B2 953 → freeGate = 7
    S->>DB: UPDATE flights.gate; INSERT flight_events GATE_AUTO_CHANGED
    S-->>A: 200 {flight, warnings: ["Гейт изменён автоматически: 5 → 7"]}
    loop каждые 15 с
        B->>S: GET /api/board/live
        S-->>B: 200 вылеты, прилёты, бегущая строка
    end
```

## 11. Сценарии проверки (глава 3, скриншоты)

| # | Сценарий | Ожидаемый результат |
|---|----------|---------------------|
| S1 | Гость: Минск → Любой город, «Завтра», ±3 дня | Список направлений на завтра со свободными местами и ценами; полоса цен на 7 дней; клик по дню меняет список |
| S2 | Регистрация нового пассажира → поиск → тариф «Бизнес» → схема, фильтр «у окна» → место 2A → бронь → «Мои поездки» → онлайн-регистрация (рейс через 20 ч) → талон → PNG | PNR выдан, место 2A занято на схеме, талон с гейтом и временем посадки |
| S3 | Тариф «Лайт» с выбором места; отмена брони | Расшифровка: тариф + 15 BYN; при отмене предупреждение «невозвратный» |
| S4 | Агент: найти бронь по фамилии (Стандарт, рейс через 2,5 ч) → без «Документ проверен» → ошибка → с отметкой → регистрация → багаж 21 кг → второе место 27 кг | Ошибка «Проверьте документ»; 1-е место 0 BYN; 2-е — 110 BYN, без «Доплата получена» не принимается; бирки BAG-…; итог по весу |
| S5 | Baggage Drop после онлайн-регистрации; попытка 33 кг | 33 кг → «оформите как груз»; повторной регистрации нет |
| S6 | Гейт: рейс в статусе «Посадка» → верный код → тот же код повторно → код с другого рейса → «Завершить посадку» | Зелёная плашка; «Уже на борту»; «Талон с другого рейса»; список не явившихся и багажа к снятию; рейс «Вылетел» |
| S7 | Два клиента открыли схему одного рейса и одновременно бронируют 12A | Первый — успех; второй — «Место 12A уже занято»; на схеме второго клиента после обновления место занято |
| S8 | Админ задерживает рейс на 2 ч и меняет гейт | На табло другого клиента в течение 15 с: «Задерживается до …», новый гейт; окна регистрации сдвинулись |
| S9 | Запрос пассажира к `/api/admin/flights` (через `curl` с токеном пассажира) | `403 {"error":"Недостаточно прав"}` — роли проверяет сервер |
| S10 | Остановить сервер при открытом клиенте, нажать «Обновить» | «Нет связи с сервером», клиент не падает |
| S11 | Гость: Минск → Москва, «Завтра», с 09:00 до 13:00; затем с 11:00 до 14:00 | Первый поиск — рейс 10:30; второй — «В выбранное время рейсов нет», ближайшие 10:30 и 15:20, клик открывает рейс |
| S12 | «Статус рейса»: B2 701 на сегодня (демо-рейс с задержкой) | Расписание / ожидаемое время, хронология: события с автором + серые «план»-этапы |
| S13 | Два клиента: один в режиме `--board`, на втором админ задерживает рейс, гейт которого после задержки пересекается с другим рейсом | Админу сообщение «Гейт изменён автоматически: 5 → 7»; на табло в течение 15 с: «Задерживается до …», выход 7, текст в бегущей строке; страницы листаются, часы идут |
| S14 | Админ вручную ставит рейсу гейт, занятый другим рейсом в это время | 409 «Гейт 5 занят рейсом B2 953 (09:10–10:10)» |
| S15 | Пассажир с бронью на рейс вошёл в программу; админ на другом клиенте меняет гейт этого рейса; затем «Прибыл» для рейса в Минск | У пассажира в течение 15 с «Уведомления (1)» и подсказка о смене гейта; на табло прилёт: «Совершил посадку» → «Выдача багажа: лента N» |
| S16 | Админ создаёт рейс Москва → Минск с прилётом через 2 минуты; на втором клиенте открыто табло | Примерно через 1–3 мин после времени прилёта на табло без действий человека «Совершил посадку», затем «Выдача багажа: лента N»; в хронологии «Прибыл — система». (Правило для вылетов проверяется тестом `AutopilotService.decide`.) |
| S17 | Удаление пассажиров: (а) новый без броней; (б) с активной бронью; (в) только с прошлой (вылетевшей) бронью | (а) «Пассажир удалён»; (б) отказ со списком PNR; (в) «Персональные данные удалены, история сохранена», в ведомости прошлого рейса — «Пассажир удалён», войти под его логином нельзя |
| S18 | Редактирование рейса с бронями: сменить время → сменить город → сменить B738 на E195 при проданном месте 27A → сменить цену | Отказ «через «Задержать»»; отказ «маршрут менять нельзя»; отказ «Места 27A … отсутствуют»; цена изменилась, у существующих броней сумма прежняя |
| S19 | Пассажир на «Лайте» (бронь, зарегистрирован, 1 место багажа) вошёл в программу; админ отменяет его рейс; затем пытается удалить этот рейс | Подтверждение «Будет отменено N броней с полным возвратом»; у пассажира в течение 15 с «B2 701: Рейс отменён…», в «Моих поездках» бронь «Отменено», возврат = тариф + место (несмотря на «Лайт»); багаж — «Снять с борта»; гейт освобождён; удаление рейса → «На рейс есть N броней — используйте «Отменить рейс»» |
| S20 | Админ создаёт агента `agent2` с временным паролем → вход под `agent2` (меню агента) → админ меняет роль на «Администратор», затем блокирует; попытка заблокировать себя | После смены роли открытый клиент `agent2` возвращается на экран входа, после повторного входа — меню администратора; после блокировки — «Учётная запись заблокирована»; блокировка себя — отказ |
| S21 | Агент оформляет на стойке нового пассажира «Петров, MP7654321» и бронь; затем на экране входа регистрируется «Петров» с этим паспортом; затем ещё раз «Сидоров» с этим же паспортом | «Мы нашли ваши поездки (1 бронь)», бронь видна в «Моих поездках»; вторая попытка — «Пассажир с таким паспортом уже зарегистрирован…» |

Модульные тесты (по желанию, JUnit 5): `SeatMapService.buildSeats` (168 мест у B738, `1A` — WINDOW, `4C` — AISLE, `4B` — MIDDLE), `BaggageService.quote` (вся таблица из 6.6), `CheckInService.checkWindow` (до/внутри/после окна, с задержкой), `ResourceService.overlaps`/`desksOverlap` (касание границ — не конфликт), `BoardService.statusLabel` (все строки таблицы 6.9), `FlightEventService.timeline` (план/факт, скрытие этапов), `AutopilotService.decide` (вылет за 29 и 30 минут, задержанный, отменённый, прилёт внутри и вне окна ленты).

## 12. Рекомендуемый порядок работ

1. Схема БД + `SeedData` + перенос DAO/моделей → проверка: сервер стартует, в БД есть рейсы на сегодня и следующие 6 дней.
2. `Router`, `Json`, вход по токену, `GET /api/board` → проверка: `curl http://localhost:8080/api/board?type=DEPARTURES` возвращает JSON.
3. `ApiClient`, `LoginFrame` (вход, регистрация с привязкой по паспорту), `MainFrame` по ролям, `BoardPanel` с автообновлением → проверка: S8 (без задержки), S10, S21 (после шага 5).
4. Поиск + схема салона + бронь → S1, S2 (без регистрации), S3, S7.
5. Регистрация + талон + багаж → S2, S4, S5.
6. Гейт, ведомость, диспетчерские действия, дашборд, правила изменения и удаления (6.15), отмена рейса с возвратами, раздел «Пользователи» (6.16) → S6, S8, S9, S17–S20.
7. `flight_events` + `ResourceService` (в `FlightOpsService.create/delay/setResources/cancel/arrive`) → S14, затем S13 без табло.
8. Фильтр по времени в поиске → S11.
9. `FlightStatusPanel` + уведомления → S12, S15.
10. `BoardFrame` (`--board`) → S13 полностью.
11. `AutopilotService` + `ensureDemoData` + `--reset-demo` → S16, тест `decide`.
12. Скриншоты сценариев → обновление пояснительной записки по [analysis-kursach.md](analysis-kursach.md), раздел 3.
