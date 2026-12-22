# Campus Event Registration System (CERS)

Electrical Engineering Group 4 — Shaggar Institute of Technology (SIT)

## Tech Stack
- Java 25 (`maven.compiler.release` = 25)
- JavaFX 25.0.5.1
- MySQL 8.4 + MySQL Connector/J
- Maven 3.10.2 & JUnit 5

## Database Configuration
Set database environment variables before running (local defaults: `localhost:3306/campus_event_registration`):
- `DB_HOST` (default: `localhost`)
- `DB_PORT` (default: `3306`)
- `DB_NAME` (default: `campus_event_registration`)
- `DB_USER` (or `CAMPUS_DB_USER`)
- `DB_PASSWORD` (or `CAMPUS_DB_PASSWORD`)

### Database Migrations
- `database/schema.sql` contains the full schema dump (includes `DROP TABLE IF EXISTS` — **do not run on a populated database**).
- Apply `database/migrations/001_non_destructive_updates.sql` using a privileged MySQL administrator account if `CAMPUS`, `LAB`, or `HALL` location types are needed.

## Build, Test, and Run
```bash
mvn clean compile
mvn test
mvn clean package
mvn clean javafx:run
```

## Windows Application Control Note (JavaFX Native DLLs)
JavaFX extracts native graphics libraries (`prism_d3d.dll`, `prism_sw.dll`, etc.) into `%USERPROFILE%\.openjfx\cache\<version>\amd64\`. On machines where Windows Defender Application Control (WDAC) or Smart App Control blocks DLLs from user-writable directories, ask a Windows administrator to allowlist the JavaFX native cache or configure `-Djavafx.cachedir=<admin-approved-directory>`. Do not disable Windows security or download untrusted DLLs.
