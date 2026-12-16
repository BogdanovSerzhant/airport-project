# SDD ledger — plan: docs/superpowers/plans/2026-12-16-airport-v2.md

Spec: tasks/spec-airport-automation.md (v1.1) + tasks/prd-airport-automation.md (v1.1). Project rules: AGENTS.md (NO TESTS).
Branch: main (user consent 2026-12-16). Execution: subagent-driven (user choice). Maven install by brew allowed (user).
Global constraints file for dispatches: .superpowers/sdd/2026-12-16-airport-v2/constraints.md

## Pre-flight scan

| Pair / task | Shared file or interface | Finding |
|---|---|---|
| T2→T4 | model/DAO packages | T2 moves, T4 changes signatures — consistent |
| T3→all | DatabaseConnection.inTransaction/read, Times | produced T3, consumed everywhere — consistent |
| T5→T6 | Request.user() stub → sessions in AuthService | consistent (T5 stub 401, T6 wires) |
| T4→T6 | PassengerDAO.findByPassport | listed in T4 — ok |
| T6→T20 | AuthService.register uses PassengerDAO.update, later PassengerService.update | consistent, T20 swaps |
| T7→T16 | FlightOpsService.create(c, Flight, prices, userId) vs admin POST /api/admin/flights | T16 does not list a Session-level create — ruling R2 |
| T7→T16/T22 | ResourceService (pure fns + assignOnCreate → recheckAfterDelay, assignBelt, occupancy) | additive — ok |
| T7→T17 | FlightEventService.log → track/timeline | additive — ok |
| T8→T9/T18 | BoardRow, BoardLive DTO; BoardTable | consistent |
| T10→T11/T13 | SeatMapService.validateSeat/autoAssign | consistent |
| T11→T13/T20 | BookingService.my (hint), create (anonymized check) | additive — ok |
| T11 | seed bookings via BookingService.create needs Session and ≥1h to departure | plan says future flights + agent Session — ok |
| T13→T15 | CheckInDAO.findByCode/setBoarded | consistent |
| T15→T19 | closeBoarding(flightId, actualDeparture, userId, allowFromScheduled) | differs from spec signature (adds flag) — ruling R3 |
| T16→T19 | arrive(int, LocalDateTime, boolean, Integer) | consistent |
| T9/T12–T22 | MainFrame, Routes.java touched by many tasks | sequential tasks, additive edits — ok |
| T12 | guest "Забронировать" opens LoginFrame as modal dialog (§7.5) but T9 LoginFrame is JFrame | ruling R4 |
| all UI tasks | manual Swing scenarios (S1…) cannot be clicked by a subagent | ruling R5 |
| all | skill template asks for tests/TDD vs AGENTS.md NO TESTS | ruling R1 |
| all | untracked tasks/, docs/, AGENTS.md, *.docx in worktree | ruling R6 |
| each task self-consistency | T1–T23: files created vs later modified checked; T3 ServerMain created then extended T5/T6/T19 ok; T4 deletes FlightDAO.search(String) and no later task uses it ok | no conflicts |

## Rulings
- R1: No tests, no src/test, no JUnit (AGENTS.md overrides skill/spec JUnit mentions). Verification = `mvn -q clean compile` + curl/sqlite3/launch checks in the brief — cost if wrong: none (user rule).
- R2: Admin POST /api/admin/flights (T16) wraps `FlightOpsService.create(c, …, session.userId())` in `inTransaction` after `requireRole("ADMIN")`; time fields normalized via Times.normalize — cost if wrong: small refactor.
- R3: closeBoarding keeps the plan's extra `allowFromScheduled` flag (spec allows autopilot from SCHEDULED/DELAYED; flag makes the agent path stricter). Routes call with false after requireRole — cost: none.
- R4: T12 implements guest login as a JDialog reusing LoginFrame's form panel (extract a `LoginForm` JPanel if needed) — cost if wrong: minor UI rework.
- R5: Subagents verify UI tasks by compile + server-side curl equivalents + client launch smoke test (start ClientMain, wait ~5 s, kill, stderr must have no exception). Full click-through of S1–S21 is listed for the user at the end — cost: UI bugs found later by user.
- R6: Implementers stage only files they changed (`git add <paths>`), never `git add -A`/`.`; never commit tasks/, docs/, AGENTS.md, *.docx — cost if wrong: unwanted files in repo (reversible).

## Progress
Task 1: dispatched (BASE 09c6d8c, implementer haiku, agent a3c8434d030ddcc1f)
- Ruling R7: commit trailer names the model that authored the commit (Haiku/Sonnet per subagent) — matches session attribution rule — cost: none
Task 1: complete (commits 09c6d8c..8a6a67f, review clean; ⚠️ items verified by controller: compile exit 0, db/sql on disk)
Task 2: dispatched (BASE 8a6a67f, implementer haiku, agent ab34a3ee07eb56d87)
Task 2: complete (commits 8a6a67f..e5747ab, review clean; compile verified by controller)
Task 3: dispatched (BASE e5747ab, implementer sonnet, agent a7b72091da74abb64)
- Note for T11/T20: inTransaction wraps checked exceptions (SQLException) in RuntimeException — uniqueness detection must inspect getCause()
Task 3: complete (commits e5747ab..525f158, review clean; minors noted: CRLF->LF in DatabaseConnection, Times.parse accepts trailing chars after minutes; ⚠️ ApiException must extend RuntimeException — carry to T5)
Task 4: dispatched (BASE 525f158, implementer sonnet, agent aa24d55678d9b4f90)
Task 4: complete (commits 525f158..de1923e, review clean; minors: Rows.setDouble unused until later, CRLF->LF rewrites of legacy files — accepted, new code LF)
Task 5: dispatched (BASE de1923e, implementer sonnet, agent ade6d23d3f32093ac)
- Interface facts: Request.pathId(i) is 1-based (Matcher groups); Request.sessionLookup is a public static Function<String,Session> hook (Task 6 assigns); ApiException extends RuntimeException; Router unwraps cause chain
Task 5: complete (commits de1923e..04623c8, review clean; curl 404 verified by controller; minors: sessionLookup non-volatile — set before start(); NumberFormatException leaks raw text as 400 — services must parse numbers with Russian messages)
Task 6: dispatched (BASE 04623c8, implementer sonnet, agent a0f88c7580c1e49d3)
Task 6: complete (commits 04623c8..32ee829, review clean; ⚠️ resolved by controller: anonymized passports are DELETED-<id> so cannot match, Router maps IAE→400 since T5, exit_rows '14,15' per §4.3)
- Carry to T20: move AuthService.isLinkable raw SQL into UserDAO.existsByPassengerId; switch linking update to PassengerService.update; possible 500 on concurrent duplicate username (map UNIQUE violation on users.username to 409 «Логин занят»); misplaced comment above BookingDAO.countByPassenger
Task 7: dispatched (BASE 32ee829, implementer sonnet, agent a78e53b73e69d1aff)
Task 7: complete (commits 32ee829..0ef446a, review clean)
- Carry to T16: replace SeedData's hand-made demo DELAYED/GATE_CHANGED events (B2 765) with FlightOpsService.delay(...) so delay_reason stores the code (WEATHER) and the gate message uses «Смена гейта: X → Y»; null-check aircraft type in ResourceService/admin create (400 not NPE); reject half-specified desk ranges (400); BOARDING_STARTED message must not say «выход null»
- Interface facts T7: demo flights B2 761 (+2h30, desks 5–8), B2 763 (+50m BOARDING), B2 765 (+20h DELAYED); airline 'Belavia'; manual gate outside 1..10 → 400
Task 8: dispatched (BASE 0ef446a, implementer sonnet, agent ad3575211b64f949f)
Task 8: complete (commits 0ef446a..d0a8ce1, review clean; controller verified live ticker = ['B2 763 Тбилиси: началась посадка, выход 2'])
- Carry to T18: arrivals board «Задерживается до» should show effectiveArrival (BoardService.java:268,302)
Task 9: dispatched (BASE d0a8ce1, implementer sonnet, agent a92842e3df4ab7da6)
Task 9: minor (deferred): BoardPanel date change during loading is dropped until next tick
Task 9: minor (deferred): UiAsync onDone not run on InterruptedException
Task 9: minor (deferred): BoardTable.rowsCount unused; dark mode header/viewport not themed (T18)
Task 9: minor (deferred): inline fully-qualified names in BoardPanel/MainFrame/LoginFrame
Task 9: fix round 1/5 (1 addressed, 0 open — BoardPanel timer stop; commits 696caa2..2c9a558)
Task 9: complete (commits d0a8ce1..2c9a558, review clean after 1 fix round)
- Interface facts T9: UiAsync.run has 3/4/5-arg overloads (call, onOk[, onDone[, onError]]); panels with timers start in addNotify/stop in removeNotify; ClientMain.openBoardScreen() is the --board hook (T18); MainFrame.addMenuButton(text, card, JPanel)
Task 10: dispatched (BASE 2c9a558, implementer sonnet, agent af13613ca8424d692)
- Ruling R8: Gson omits null fields (no serializeNulls) — Gson clients read a missing field as null; calendar null when flex=0 — cost if wrong: none for Java client
Task 10: complete (commits 2c9a558..43c0ced, review clean; controller verified S11 nearest 10:30/15:20)
Task 10: minor (deferred): search groups by scheduled date while time filter uses effective time (delay across midnight edge)
Task 10: minor (deferred): (int) r.pathId truncation for huge ids
- Interface facts T10: SeatMapService.validateSeat(c, Flight, seat, cabin), autoAssign(c, Flight, cabin), buildSeats(AircraftType), capacity(type, cabin); BookingDAO.countActiveByClass(c, flightId); DTOs FlightSearchResult, SearchResponse, DayPrice, SeatDto, SeatMapDto, FlightDetails, FareView
Task 11: dispatched (BASE 43c0ced, implementer sonnet, agent a1a2bd1b9f3ba5730)
- Ruling R9 (T11 concern 1): §4.3 '20–40 % мест' means seat-map occupancy — generate 120 test passengers (Тестов1…120) and fill 20–40 % of each future flight's capacity per class (capped by passenger count), ~70 % with seats — cost: slower seed (~5k inserts), acceptable
Task 11: complete (commits 43c0ced..0483549, review clean incl. pre-review fix 0483549 per R9)
Task 11: minor (deferred → carry to T20): Cyrillic case-insensitive search (SQLite LIKE is ASCII-only) in BookingDAO.findView and PassengerDAO.search; passport race → 500; SeedData swallows booking ApiException silently
- Interface facts T11: BookingService.create(Session, CreateBookingRequest) + create(Connection, Session, req); cancel → CancelResult(refund); changeSeat; find(query); my(Session); BookingView(id, pnr, passengerId, passengerName, passport, flightId, flightNumber, from, to, departureTime, arrivalTime, flightStatus, fareCode, fareName, cabinClass, seatNumber, farePrice, seatFee, total, status, refund, onlineCheckInHint, checkInAvailable, checkInNote); PassengerService.search/create/update
Task 12: dispatched (BASE 0483549, implementer sonnet, agent a7be88a85e71e50b0)
- Ruling R10: client never imports airport.server.*; shared constants live in airport.common (Fees.SEAT_FEE) — cost: none
Task 12: minor (deferred): change-seat dialog shows own current seat as occupied; no ECO_LIGHT fee preview on seat change
Task 12: minor (deferred): cancel and seat-change of one card can be in flight together
Task 12: minor (deferred): cancel warning uses extra GET; orElse(false) may mis-warn
Task 12: minor (deferred): parseClock accepts 24:00 in «с» field (server rejects)
Task 12: ⚠️ confirmed as real gap: seat colors on JToggleButton may not paint under macOS Aqua LAF → enters fix loop
- Ruling R11 (user 2026-12-16: «программа в основном под Windows»): primary target OS = Windows. Add Task 12.5 (Windows launch .cmd scripts, .gitattributes, console UTF-8) to plan; all UI must render under Windows system LAF; README (T23) Windows-first — cost: one small extra task
- Ruling R12 (user 2026-12-16: «адаптируй UI под полноэкранный режим — UI должен масштабироваться»): MainFrame opens maximized (min 1024×700); all panels use stretching layouts (no fixed content sizes); startup UiScale factor from screen height (clamp(h/900, 1.0, 2.0), fonts/row heights/sidebar); SeatMapDialog 80% of screen with seat cells resizing; BoardFrame font from screen height. Added Task 12.6 to plan; constraint added for all later UI tasks — cost if interpretation wrong: rework of scale factor only
- User changed project rules mid-run (2026-12-16): AGENTS.md now allows deps gson, sqlite-jdbc, flatlaf 3.8, flatlaf-extras 3.8, miglayout-swing 11.5.2 (pom.xml edited by user, uncommitted); new UI rules in .cursor/rules/swing-ui.mdc (FlatLightLaf.setup() in main, no system/Metal LaF, MigLayout/BorderLayout, arcs 8, rowHeight 32, no vertical grid, placeholders, FlatSVGIcon, colors #F7F8FA/#FFFFFF/#E5E7EB/#2563EB).
- Ruling R13: Task 12.5 switches to FlatLightLaf (supersedes 'system LaF' in its text) and commits the user's pom.xml change; Task 12.6 scales via FlatLaf (System property flatlaf.uiScale set before setup; custom sizes via com.formdev.flatlaf.util.UIScale.scale) and uses MigLayout — cost: none
Task 12: fix round 1/5 (2 addressed, 0 open — new-passenger button, LAF-independent seat paint; commits a30c203..607bbe8)
Task 12: complete (commits 0483549..607bbe8, review clean after pre-review fix + 1 fix round)
Task 12: minor (deferred → carry to T12.6): SeatButton no hover/press feedback; occupied seat letter low contrast
- Ruling R14 (user 2026-12-16 UI style request): wrote design system doc docs/superpowers/specs/2026-12-16-ui-design-system.md; Task 12.6 = design system + sidebar shell + scaling; new Task 12.7 = migrate existing screens; constraint added for all later UI tasks — cost: two extra UI tasks
Task 12.5: minor (deferred): .cmd lacks setlocal; chcp not restored; window closes on error (no pause)
Task 12.5: minor (deferred → T12.6): Table.alternateRowColor needs table styling
- Ruling R15 (user: «добавь современную анимацию, где уместно»): DS §7 Motion — restrained transitions + one signature split-flap board animation; Motion helper on javax.swing.Timer (no new deps), ui.animations flag; wired into T12.6, 12.7, 14, 15, 17, 18 — cost: small
Task 12.5: fix round 1/5 (1 addressed, 0 open — for /f classpath read; commits 58f75db..b43ddb6)
Task 12.5: complete (commits 607bbe8..b43ddb6, review clean after 1 fix round; .cmd unverified on Windows — user to check)
Task 12.6: dispatched (BASE b43ddb6, implementer opus — foundation/design task, agent ab5b88dda2dfdf2ee)
- Ruling R16 (T12.6 concern 1): DS §2 semantics override spec §6.9 status codes — BoardService must emit INFO for BOARDING/«Выдача багажа», DONE for «Регистрация закрыта», and no «·» in labels (use «Регистрация открыта, задержан до HH:mm»). Carried into Task 12.7 as a small server edit — cost: none
- Note T12.6: implementer used a broad 'pkill -f "Render "' during cleanup — future dispatches: kill only PIDs you started
- Interface facts T12.6: addMenuButton removed → MainFrame.addNavItem(group, icon, text, card, panel); FlightStrip(depTime, arrTime, from, to, flightNumber, date, statusLabel, statusCode) with setTrailing; theme package airport.client.ui.theme
- Ruling R17 (T12.6 Important #2, plan-mandated step order): defaultFont must be set BEFORE FlatLightLaf.setup() (unscaled Segoe UI 13; FlatLaf scales) — overrides brief Step 1 order — cost: none
Task 12.6: minor (deferred → carry to T12.7): Sidebar navigates on mouseClicked (drops when pointer moves) → mouseReleased inside bounds; sidebar items not keyboard-focusable; PageFade snapshot when animations off / zero-size view; tab-switch stale comparison spurious highlight; check FlightStrip compact layout (8 cells vs 7 columns)
- Ruling R18 (user 2026-12-16: «добавим современный оранжевый (как у Claude) для контраста, например border у кнопок и полей ввода»): WARM #D97757 / WARM_SOFT #FBEAE4 as second accent for lines/borders only (input hover/focus border+ring, secondary button border, sidebar active bar, FlightStrip route); blue keeps primary fill; carried into Task 12.7 Step 0 — cost: one-line change if user wants always-orange input borders
- Ruling R17 amended: implementer used FlatLaf.setGlobalExtraDefaults(defaultFont '13 "Segoe UI"') before setup — scales correctly; accepted (better than literal ruling)
Task 12.6: fix round 1/5 (2 addressed, 0 open — hidemode 3, defaultFont via setGlobalExtraDefaults; commits 0d982b1..9161357)
Task 12.6: complete (commits b43ddb6..9161357, review clean after 1 fix round; Segoe UI unverified on Windows — user to check)
Task 12.7: dispatched (BASE 9161357, implementer opus, agent abe21757d35c67066)
- Ruling R19 (T12.7 concerns): «Посадка заканчивается» stays WARN (DS §2 wins over R16 wording); inner 1px focus ring accepted; global hover-border listener accepted (FlatLaf 3.8 has no key); horizontal nose-left seat map accepted (fits widescreen) — keyboard seat selection deferred minor
Task 12.7: complete (commits 9161357..afa871e, review clean; ⚠️ verified by controller: cancel warning + LoginForm guest flow present, compile ok)
Task 12.7: minor (deferred): wizard passes its own unbooked seat as currentSeat (shows taken seat selectable; server 409 protects)
Task 12.7: minor (deferred): field hover style may stay after CardLayout switch while hovered
Task 12.7: minor (deferred): raw hex/unscaled 'w 88!' in SearchPanel price strip; no keyboard seat selection; amount formats mixed (%.2f vs integer) → carry: use one money formatter in later tasks
Task 13: dispatched (BASE afa871e, implementer sonnet, agent a355b36c98e546f15)
- User request 2026-12-16: controller wrote README.md (Windows-first run guide) — uncommitted; Task 23 must update it (not overwrite) and commit
- Carry to T14: create shared airport.client.ui.Money.format(double) (integer when whole, else 2 decimals with comma, + ' BYN') and replace local money() helpers in MyTripsPanel/SearchPanel/BookingWizardDialog/BoardingPassDialog
Task 13: complete (commits afa871e..924e1a3, review clean)
Task 13: minor (deferred): CheckInService catches all SQLException as 409 «Место … уже занято» (incl. «Место null»); documentChecked checked before status; «+15 BYN» label shown even when choosing current seat
Task 14: dispatched (BASE 924e1a3, implementer sonnet, agent a195c51fd068f04e2)
Task 14: ⚠️ confirmed real gap by controller (PNG /tmp/r-counter.png): «·» separators in counter passenger card lines — DS §2/§5 forbids «·» → fix loop
Task 14: minor (deferred): «Удалить» re-enabled before reload → 404 on second click; weight field cleared after add; kg rounding display; Money %.2f 132.999; whitespace/FQN nits; remove allows OFFLOAD bags
Task 14: fix round 1/5 (1 addressed, 0 open — «·» separators; commits db631ff..37d6e16)
Task 14: complete (commits 924e1a3..37d6e16, review clean after 1 fix round)
- Interface facts T14: client Money.format(double); BaggageCard + CounterPanel base (client/ui); BaggageService.quote(FareType, int, double) static; BagDAO
Task 15: dispatched (BASE 37d6e16, implementer sonnet, agent a57f4521b27e5bb86)
- Ruling R20 (T15 concern 1): demo BOARDING flight (B2 763) must be seeded with ~60% capacity bookings, most CHECKED_IN with boarding codes, some with ACCEPTED bags, a few already BOARDED; also the +2h30 counter flight keeps normal CONFIRMED bookings (some CHECKED_IN online) — so S4/S6 work right after --reset-demo. Seed may bypass BOOKING_CLOSE for these demo rows by using DAOs inside SeedData's transaction — cost: small
- Ruling R21 (user 2026-12-16: elements cut off, must resize window): added Task 15.5 (LayoutAudit tool outside repo + fit rules + fix all screens) right after Task 15; fit constraint added for all later UI tasks — cost: one task
Task 15: complete (commits 37d6e16..ee4da1a, review clean incl. pre-review seed fix R20; ⚠️ items known from earlier tasks: Motion off-path calls onFrame(1.0), UiAsync overloads, inTransaction rollback, shared BookingService.LOCK)
Task 15: minor (deferred → T15.5 covers FlightStrip chip clipping): GatePanel weight via Money.replace; duplicate reloadFlights; keepId snap-back; unreachable «Бронь отменена» message
Task 15.5: dispatched (BASE ee4da1a, implementer opus, agent a94aab5e4ccd71a84)
- Ruling R22 (user 2026-12-16: date picker + time picker in addition to manual input): custom DateField/TimeField/DateTimeField per new DS §8 (no third-party libs allowed by AGENTS.md); Task 15.6 added after 15.5; later tasks (16, 17, 22) must use them — cost: one task
- Ruling R23 (user 2026-12-16 screenshots: duplicated sidebar footer, cut top text, small wizard; «имена русскими, не ivanov — Иванов»): visual defects sent to running Task 15.5 implementer; added Task 15.7 (users.display_name, LoginResponse.displayName, realistic Russian demo names via RussianNames; logins stay Latin) — cost: one task + --reset-demo
- Ruling R24 (user 2026-12-16): AGENT shown as «Сотрудник аэропорта» (UI + user-facing messages), ADMIN stays «Администратор»; folded into Task 15.7; README updated by controller (uncommitted)
- Ruling R25 (user 2026-12-16 «ускорим и упростим аудит»): LayoutAudit reduced to configs A (1366×768) and D (1024×700) at uiScale 1.0, main pages + 3 big dialogs; no pixel-diff checks — ghost/stale paint fixed in code (opaque painting) and checked by one manual switch sequence. Constraint updated for later UI tasks — cost: less coverage at high scale (FlatLaf scales anyway)
Task 15.5: minor (deferred): Dialogs.fitToScreen re-centres/re-packs a moved dialog after async load; WrapLayout revalidate inside layout; FlightStrip trailing outside MigLayout
Task 15.5: defect #1 (sidebar footer ghost) — fixed defensively (opaque); needs user confirmation on their machine
Task 15.5: fix round 1/5 (2+1 addressed, 0 open — WrapLayout naturalWidth, macOS frame bounds + debounced relayout, no re-centre; commits 9731bb6..86ba81d)
Task 15.5: complete (commits ee4da1a..86ba81d, review clean after 1 fix round; defect #1 ghost + macOS title-bar fix need user confirmation)
- Interface facts T15.5: VerticalScroll.of(page), WrapLayout (naturalWidth), TrailingLayout, Dialogs.fitToScreen(JDialog) + Dialogs.content(...) in client/ui/theme; LayoutAudit tool at .superpowers/sdd/2026-12-16-airport-v2/tools/LayoutAudit.java (configs A, D)
Task 15.6: dispatched (BASE 86ba81d, implementer sonnet, agent ac648fcf28454fc3a)
Task 15.6: complete (commits 86ba81d..4d9e4da, review clean)
Task 15.6: minor (deferred): setDate before minDate nulled on commit; change listener fires on invalid/same-date; Enter in popup ignores typed text, TimePopup empty → 00:00; popup not closing on scroll; mouseReleased without press; focus ring hidden on today; «Сейчас» at 23:56 → 00:00; theme↔ui import cycle (Inputs); minDate captured once
- HANDOFF 2026-12-16: user asked to save progress, commit everything and push; next agent continues from Task 15.7 using docs/PROGRESS.md
- Task 15.7 done: `users.display_name`, `LoginResponse.displayName` (admin «Сергеев Алексей», agent «Козлова Мария», ivanov «Иванов Иван»; пассажир «Иванов Иван Петрович», паспорт MP1234567). `RussianNames.next` + 120 уникальных ФИО, паспорта `MP3100001`…`MP3100120`. Роль AGENT в интерфейсе — «Сотрудник аэропорта», код в БД/JSON остаётся AGENT. `UserService.createStaff` (Task 21) обязан принимать `displayName`. Нужен `--reset-demo`.
- Task 16 done (`70c36f3`): `FlightOpsService.delay/setResources/cancel/arrive/update/delete`. Задержка хранит код причины (`WEATHER` и др.), автосмена гейта пишет «Гейт изменён автоматически: X → Y (конфликт с …)», ручная смена — «Смена гейта: X → Y». `CancelFlightResult` включает рейс, как в ответе спецификации. `arrive(id, time, assignBelt, userId)` без сессии — для автопилота. Пустой тип ВС и полузаданный блок стоек → 400. Демо B2 765 задерживается через `delay` на 2 ч 30 мин. Экран «Рейсы» только у ADMIN. Нужен `--reset-demo`.
