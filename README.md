# Campus Event Registration System (CERS)

**Shaggar Institute of Technology (SIT)**  
**Electrical Engineering – Group 4**

A JavaFX desktop application designed to simplify campus event management and student participation. CERS provides a centralized platform for managing events, registrations, venues, guests, and attendance.

## Project Overview

The Campus Event Registration System aims to reduce manual event registration and scattered event announcements by providing an organized digital solution for campus activities.

The application uses JavaFX for its graphical interface, Java for application logic, and MySQL for data storage.

## Main Features

- **User Authentication:** Login and account management for system users.
- **Event Management:** Create, manage, view, and announce campus events.
- **Student Registration:** Register students for available events.
- **Waiting List:** Manage registrations when event capacity is reached.
- **Venue Management:** Organize campus locations and event venues.
- **Guest Management:** Manage special guests and their event information.
- **Attendance Management:** Record and manage event attendance.
- **Dashboard and Reports:** Present event information and relevant statistics.

*Feature availability may depend on the current application configuration and database setup.*

## Technologies Used

| Technology | Purpose |
|---|---|
| Java 25 | Main programming language |
| JavaFX 25.0.5.1 | Desktop graphical interface |
| MySQL 8.4 | Relational database |
| JDBC | Database connectivity |
| Maven 3.10.2 | Project and dependency management |
| JUnit 5 | Unit testing |
| Git and GitHub | Version control and collaboration |

## System Architecture

The application follows a layered architecture to separate user-interface code, business logic, and database operations.

```text
JavaFX Controllers
        |
        v
Service / Manager Classes
        |
        v
DAO Classes
        |
        v
JDBC
        |
        v
MySQL Database
```

### Main Packages

- `controllers` – Handles user interactions and JavaFX screens.
- `models` – Represents application entities such as users, events, and registrations.
- `services` – Contains business rules and application operations.
- `dao` – Handles database queries and data persistence.
- `utils` – Contains shared utilities, validation, and database-related support.

## Object-Oriented Programming (OOP)

CERS applies the four main OOP concepts:

### 1. Encapsulation
Protects object data by controlling access through class methods.

**Example:** `Registration.java` encapsulates registration information and status.

### 2. Abstraction
Hides complex implementation details and exposes useful operations.

**Examples:** `RegistrationManager.java`, `EventManager.java`, and `LocationManager.java`.

### 3. Inheritance
Allows classes to reuse common properties and methods from parent classes.

**Example:** `Student` and `Organizer` can inherit shared user information from `Person`.

### 4. Polymorphism
Allows different object types to provide their own implementations of shared methods.

**Example:** User subclasses can override inherited methods where different behavior is required.

## Requirements

Before running the project, install:

- JDK 25
- Apache Maven 3.10.2 or compatible version
- MySQL Server 8.4
- Git
- JavaFX-compatible Windows, Linux, or macOS environment

## Installation and Setup

### 1. Clone the Repository

```bash
git clone https://github.com/HalidHussenGit/campus-event-registration-system-EE-G4-.git
```

### 2. Open the Project

Navigate to the project directory:

```bash
cd campus-event-registration-system-EE-G4-
```

Make sure the directory contains `pom.xml`.

### 3. Configure the Database

Create the MySQL database:

```sql
CREATE DATABASE campus_event_registration;
```

Configure the database connection using environment variables:

| Variable | Default |
|---|---|
| `DB_HOST` | `localhost` |
| `DB_PORT` | `3306` |
| `DB_NAME` | `campus_event_registration` |
| `DB_USER` | No default |
| `DB_PASSWORD` | No default |

The application also supports `CAMPUS_DB_USER` and `CAMPUS_DB_PASSWORD` as fallback credentials.

Set up the database using the appropriate SQL schema and migrations.

**Important:** `database/schema.sql` contains `DROP TABLE IF EXISTS` statements. Do not execute it against a database containing important data.

The migration `database/migrations/001_non_destructive_updates.sql` can be applied when the additional campus location types are required.

### 4. Build the Project

```bash
mvn clean compile
```

### 5. Run Tests

```bash
mvn test
```

### 6. Run the Application

```bash
mvn clean javafx:run
```

### 7. Package the Application

```bash
mvn clean package
```

## Project Structure

```text
campus-event-registration-system-EE-G4-/
│
├── database/
│   ├── schema.sql
│   └── migrations/
│
├── src/
│   ├── main/
│   │   ├── java/com/sit/campusevents/
│   │   │   ├── controllers/
│   │   │   ├── dao/
│   │   │   ├── models/
│   │   │   ├── services/
│   │   │   └── utils/
│   │   │
│   │   └── resources/
│   │
│   └── test/
│       └── java/com/sit/campusevents/
│
├── pom.xml
└── README.md
```

## Team Members

**Electrical Engineering – Group 4**

| Member | Main Responsibility |
|---|---|
| Halid Hussen Yebre | Project foundation, database setup, authentication, and JavaFX integration |
| Mekdes Haile | Registration management, waiting-list logic, and database integration |
| Meseret | Event model and database access |
| Hiwot | Dashboard and reporting module |
| Dawit | Campus-location database access |
| Abdulhakim (Abdu) | Campus-location model and user-related module |

## Version Control and Collaboration

The project uses Git and GitHub for collaborative development.

Repository: [Campus Event Registration System – GitHub](https://github.com/HalidHussenGit/campus-event-registration-system-EE-G4-)

Team members contribute through source-code changes, reviews, and commits.

## Future Improvements

- Improve reporting and analytics.
- Expand automated testing.
- Improve application security.
- Add more event-management features.
- Improve user experience and interface consistency.

---

**Developed by Electrical Engineering Group 4**  
**Shaggar Institute of Technology (SIT)**
