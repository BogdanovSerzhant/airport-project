# Project Rules: Airport Automation System (Maven + SQLite)

## Build & Verification (NO TESTS)
- **NO TESTS / NO TDD**: Completely skip the `/tdd` skill. Do NOT write JUnit tests, do NOT create `src/test` files, and do NOT add `junit` dependencies to `pom.xml`.
- **Verification**: Verify every ticket by running `mvn clean compile` (or `mvn test-compile`) in the terminal to ensure zero compilation errors.
- **Dependencies (`pom.xml`)**: Keep external dependencies strictly limited to `com.google.code.gson:gson`, `org.xerial:sqlite-jdbc`, `com.formdev:flatlaf`, `com.formdev:flatlaf-extras`, and `com.miglayout:miglayout-swing` (Java 17+).

## Architecture & Conventions
- **Specification**: Follow `spec-airport-automation.md` and `prd-airport-automation.md` as the single source of truth.
- **Database**: SQLite (`database/airport.db`), initialized from `src/main/resources/database.sql` with `PRAGMA foreign_keys = ON`, `PRAGMA busy_timeout = 5000`, and `PRAGMA journal_mode = WAL`.
- **Two Entry Points**: `airport.server.ServerMain` (port 8080) and `airport.client.ClientMain` (reads `client.properties`).
- **Language**: All UI components, labels, and HTTP `error` messages must be in Russian. Status codes in DB and JSON (`SCHEDULED`, `CONFIRMED`, etc.) must be English uppercase constants.
