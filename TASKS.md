# CERS Project Tracker (`TASKS.md`)

---

## A. Development Task Tracker (64 Implemented & Tested Contributions)

| ID | Member | Task | Files | Implementation | Testing | Review | Commit | Push |
|---|---|---|---|---|---|---|---|---|
| H-01 | Halid (`HalidHussenGit`) | Add JUnit 5 dependency, Surefire plugin, and `--enable-native-access=javafx.graphics` option in `pom.xml` | `pom.xml` | Implemented | Tested | Ready for Review | Planned | Planned |
| H-02 | Halid (`HalidHussenGit`) | Guard `PasswordUtil.verifyPassword` and `hashPassword` against null inputs and add JUnit 5 tests | `src/main/java/com/sit/campusevents/utils/PasswordUtil.java`, `src/test/java/com/sit/campusevents/PasswordUtilTest.java` | Implemented | Tested | Ready for Review | Planned | Planned |
| H-03 | Halid (`HalidHussenGit`) | Add `isOrganizerRole()`, `isStudentRole()`, and `fromDbRole()` helpers to `UserRole` | `src/main/java/com/sit/campusevents/models/UserRole.java` | Implemented | Tested | Ready for Review | Planned | Planned |
| H-04 | Halid (`HalidHussenGit`) | Initialize default role and `ACTIVE` status in `Student` and `Organizer` constructors | `src/main/java/com/sit/campusevents/models/Student.java`, `src/main/java/com/sit/campusevents/models/Organizer.java` | Implemented | Tested | Ready for Review | Planned | Planned |
| H-05 | Halid (`HalidHussenGit`) | Add `isActive()` helper and safe `toString()` to `Person` | `src/main/java/com/sit/campusevents/models/Person.java` | Implemented | Tested | Ready for Review | Planned | Planned |
| H-06 | Halid (`HalidHussenGit`) | Make `SessionManager.currentUser` volatile, delegate role checks to `UserRole`, add `requireActiveStudent()` | `src/main/java/com/sit/campusevents/services/SessionManager.java` | Implemented | Tested | Ready for Review | Planned | Planned |
| H-07 | Halid (`HalidHussenGit`) | Add email regex check in `AuthService.createAdmin` and enforce `fullName`/`email`/`password` max length bounds | `src/main/java/com/sit/campusevents/services/AuthService.java` | Implemented | Tested | Ready for Review | Planned | Planned |
| H-08 | Halid (`HalidHussenGit`) | Map SQL `23000` duplicate `email`/`institutional_id` in `UserDAO.saveUser` and add `updateProfile`/`updateAccountStatus`/`listAllUsers` | `src/main/java/com/sit/campusevents/dao/UserDAO.java` | Implemented | Tested | Ready for Review | Planned | Planned |
| H-09 | Halid (`HalidHussenGit`) | Implement `UserManager.updateProfile`, `listAllUsers`, and `setAccountStatus` (blocking self-deactivation) | `src/main/java/com/sit/campusevents/services/UserManager.java` | Implemented | Tested | Ready for Review | Planned | Planned |
| H-10 | Halid (`HalidHussenGit`) | Add Enter-key submission, max-length UI checks, and password clear on login submit in `LoginController` | `src/main/java/com/sit/campusevents/controllers/LoginController.java` | Implemented | Tested | Ready for Review | Planned | Planned |
| H-11 | Halid (`HalidHussenGit`) | Clear `SessionManager` on primary stage close in `MainApp` and add `hasPrimaryStage()` in `AppNavigator` | `src/main/java/com/sit/campusevents/MainApp.java`, `src/main/java/com/sit/campusevents/utils/AppNavigator.java` | Implemented | Tested | Ready for Review | Planned | Planned |
| H-12 | Halid (`HalidHussenGit`) | Add `SessionManagerTest` and `AuthServiceTest` JUnit 5 suites for auth, role checks, inactive rejection, and profile updates | `src/test/java/com/sit/campusevents/SessionManagerTest.java`, `src/test/java/com/sit/campusevents/AuthServiceTest.java` | Implemented | Tested | Ready for Review | Planned | Planned |
| MS-01 | Meseret (`meserettt`) | Enforce valid `EventStatus` lifecycle transitions in `EventManager` | `src/main/java/com/sit/campusevents/services/EventManager.java` | Implemented | Tested | Ready for Review | Planned | Planned |
| MS-02 | Meseret (`meserettt`) | Guard `Event.setLocationIds(null)` against NPE and add `TicketType.hasAvailableSeats()` | `src/main/java/com/sit/campusevents/models/Event.java`, `src/main/java/com/sit/campusevents/models/TicketType.java` | Implemented | Tested | Ready for Review | Planned | Planned |
| MS-03 | Meseret (`meserettt`) | Add `isPubliclyVisible()` and `canTransitionTo()` lifecycle rules to `EventStatus` | `src/main/java/com/sit/campusevents/models/EventStatus.java` | Implemented | Tested | Ready for Review | Planned | Planned |
| MS-04 | Meseret (`meserettt`) | Detect ancestor/descendant venue conflicts in `EventDAO.findOverlappingEventMessage` and add `deleteDraftEvent` | `src/main/java/com/sit/campusevents/dao/EventDAO.java` | Implemented | Tested | Ready for Review | Planned | Planned |
| MS-05 | Meseret (`meserettt`) | Add `deleteTicketType` (guarded against existing registrations) and `getTotalTicketCapacityForEvent` in `TicketTypeDAO` | `src/main/java/com/sit/campusevents/dao/TicketTypeDAO.java` | Implemented | Tested | Ready for Review | Planned | Planned |
| MS-06 | Meseret (`meserettt`) | Guard `TicketTypeManager` capacity updates against confirmed counts / event capacity and expose `deleteTicketType` | `src/main/java/com/sit/campusevents/services/TicketTypeManager.java` | Implemented | Tested | Ready for Review | Planned | Planned |
| MS-07 | Meseret (`meserettt`) | Fix `EventController` unchecked `addAll` warnings, show deadline column, add Delete Ticket and cancel confirmation | `src/main/java/com/sit/campusevents/controllers/EventController.java` | Implemented | Tested | Ready for Review | Planned | Planned |
| MS-08 | Meseret (`meserettt`) | Add `EventModelTest` JUnit 5 suite for null location safety and `EventStatus` transitions | `src/test/java/com/sit/campusevents/EventModelTest.java` | Implemented | Tested | Ready for Review | Planned | Planned |
| MS-09 | Meseret (`meserettt`) | Add `TicketTypeModelTest` JUnit 5 suite for `BigDecimal` defaults and availability checks | `src/test/java/com/sit/campusevents/TicketTypeModelTest.java` | Implemented | Tested | Ready for Review | Planned | Planned |
| MS-10 | Meseret (`meserettt`) | Add `EventManagerTest` JUnit 5 suite for date rules, lifecycle, hierarchical venue overlap, and draft deletion | `src/test/java/com/sit/campusevents/EventManagerTest.java` | Implemented | Tested | Ready for Review | Planned | Planned |
| MS-11 | Meseret (`meserettt`) | Add `TicketTypeManagerTest` JUnit 5 suite for pricing, capacity bounds, and delete guard | `src/test/java/com/sit/campusevents/TicketTypeManagerTest.java` | Implemented | Tested | Ready for Review | Planned | Planned |
| HW-01 | Hiwot (`hiwotaworku`) | Fix `AttendanceController` unchecked `addAll` warning (`List.of(...)`) and add Refresh button | `src/main/java/com/sit/campusevents/controllers/AttendanceController.java` | Implemented | Tested | Ready for Review | Planned | Planned |
| HW-02 | Hiwot (`hiwotaworku`) | Add `isPresent()` and safe `fromString()` parser to `AttendanceStatus` | `src/main/java/com/sit/campusevents/models/AttendanceStatus.java` | Implemented | Tested | Ready for Review | Planned | Planned |
| HW-03 | Hiwot (`hiwotaworku`) | Validate positive `registrationId`/`recordedBy` and non-null `AttendanceStatus` in `Attendance` model | `src/main/java/com/sit/campusevents/models/Attendance.java` | Implemented | Tested | Ready for Review | Planned | Planned |
| HW-04 | Hiwot (`hiwotaworku`) | Reject attendance marking on `DRAFT` or `CANCELLED` events in `AttendanceDAO.upsertAttendance` | `src/main/java/com/sit/campusevents/dao/AttendanceDAO.java` | Implemented | Tested | Ready for Review | Planned | Planned |
| HW-05 | Hiwot (`hiwotaworku`) | Prioritize upcoming `PUBLISHED` events ahead of past events in `DashboardDAO.getOrganizerEventsOverview` | `src/main/java/com/sit/campusevents/dao/DashboardDAO.java` | Implemented | Tested | Ready for Review | Planned | Planned |
| HW-06 | Hiwot (`hiwotaworku`) | Verify explicit `recordedBy` references an active organizer in `AttendanceManager.markAttendance` | `src/main/java/com/sit/campusevents/services/AttendanceManager.java` | Implemented | Tested | Ready for Review | Planned | Planned |
| HW-07 | Hiwot (`hiwotaworku`) | Fix `DashboardController` unchecked `addAll` warning (`List.of(...)`) and add Dashboard Refresh button | `src/main/java/com/sit/campusevents/controllers/DashboardController.java` | Implemented | Tested | Ready for Review | Planned | Planned |
| HW-08 | Hiwot (`hiwotaworku`) | Add `organizerId` validation and `getOverallTotals` SQL summary in `ReportDAO` and `ReportManager` | `src/main/java/com/sit/campusevents/dao/ReportDAO.java`, `src/main/java/com/sit/campusevents/services/ReportManager.java` | Implemented | Tested | Ready for Review | Planned | Planned |
| HW-09 | Hiwot (`hiwotaworku`) | Fix `ReportsController` unchecked `addAll` warnings (`List.of(...)`) and add CSV export | `src/main/java/com/sit/campusevents/controllers/ReportsController.java` | Implemented | Tested | Ready for Review | Planned | Planned |
| HW-10 | Hiwot (`hiwotaworku`) | Add `AttendanceManagerTest` JUnit 5 suite for role checks, upsert, active-recorder check, and cancelled-event block | `src/test/java/com/sit/campusevents/AttendanceManagerTest.java` | Implemented | Tested | Ready for Review | Planned | Planned |
| HW-11 | Hiwot (`hiwotaworku`) | Add `DashboardAndReportTest` JUnit 5 suite for organizer role enforcement and SQL report aggregations | `src/test/java/com/sit/campusevents/DashboardAndReportTest.java` | Implemented | Tested | Ready for Review | Planned | Planned |
| DW-01 | Dawit (`dawitdmosisa-hub`) | Fix JDBC timezone skew (`connectionTimeZone=SERVER`) in `DatabaseConnection` | `src/main/java/com/sit/campusevents/config/DatabaseConnection.java` | Implemented | Tested | Ready for Review | Planned | Planned |
| DW-02 | Dawit (`dawitdmosisa-hub`) | Add `hasUpcomingPublishedEvents` and `getAncestorAndDescendantIds` queries in `CampusLocationDAO` | `src/main/java/com/sit/campusevents/dao/CampusLocationDAO.java` | Implemented | Tested | Ready for Review | Planned | Planned |
| DW-03 | Dawit (`dawitdmosisa-hub`) | Add `equals`/`hashCode` by `locationId` and null-safe `getDisplayName()` in `CampusLocation` | `src/main/java/com/sit/campusevents/models/CampusLocation.java` | Implemented | Tested | Ready for Review | Planned | Planned |
| DW-04 | Dawit (`dawitdmosisa-hub`) | Block active child under inactive parent and block deactivating venues assigned to upcoming `PUBLISHED` events | `src/main/java/com/sit/campusevents/services/LocationManager.java` | Implemented | Tested | Ready for Review | Planned | Planned |
| DW-05 | Dawit (`dawitdmosisa-hub`) | Fix `VenueController` unchecked warning, exclude self/descendants from parent dropdown on edit, and add search filter | `src/main/java/com/sit/campusevents/controllers/VenueController.java` | Implemented | Tested | Ready for Review | Planned | Planned |
| DW-06 | Dawit (`dawitdmosisa-hub`) | Add `DatabaseConnectionTest` JUnit 5 suite verifying connection and `NOW()` vs `LocalDateTime.now()` parity | `src/test/java/com/sit/campusevents/DatabaseConnectionTest.java` | Implemented | Tested | Ready for Review | Planned | Planned |
| DW-07 | Dawit (`dawitdmosisa-hub`) | Add `CampusLocationTest` JUnit 5 suite for location identity equality and display names | `src/test/java/com/sit/campusevents/CampusLocationTest.java` | Implemented | Tested | Ready for Review | Planned | Planned |
| DW-08 | Dawit (`dawitdmosisa-hub`) | Add `LocationManagerTest` JUnit 5 suite for cycles, inactive parent guard, and active-event deactivation guard | `src/test/java/com/sit/campusevents/LocationManagerTest.java` | Implemented | Tested | Ready for Review | Planned | Planned |
| DW-09 | Dawit (`dawitdmosisa-hub`) | Add `CampusLocationDAOIntegrationTest` JUnit 5 suite for recursive CTE hierarchy and ancestor/descendant query | `src/test/java/com/sit/campusevents/CampusLocationDAOIntegrationTest.java` | Implemented | Tested | Ready for Review | Planned | Planned |
| DW-10 | Dawit (`dawitdmosisa-hub`) | Add `SchemaMigrationTest` JUnit 5 suite verifying non-destructive migration SQL and live MySQL tables | `src/test/java/com/sit/campusevents/SchemaMigrationTest.java` | Implemented | Tested | Ready for Review | Planned | Planned |
| AB-01 | Abdu (`abdulhakimjeylo`) | Add `UiHelper.confirmAction` dialog helper and `trimOrNull` utility | `src/main/java/com/sit/campusevents/utils/UiHelper.java` | Implemented | Tested | Ready for Review | Planned | Planned |
| AB-02 | Abdu (`abdulhakimjeylo`) | Enforce guest field max lengths in constructor and add `canMarkPresent()` helper in `Guest` | `src/main/java/com/sit/campusevents/models/Guest.java` | Implemented | Tested | Ready for Review | Planned | Planned |
| AB-03 | Abdu (`abdulhakimjeylo`) | Add `deleteGuest` and `GuestType`/`InvitationStatus` filter parameters in `GuestDAO` | `src/main/java/com/sit/campusevents/dao/GuestDAO.java` | Implemented | Tested | Ready for Review | Planned | Planned |
| AB-04 | Abdu (`abdulhakimjeylo`) | Align `DECLINED`->`CONFIRMED` rule, add `deleteGuest`, and pass filters in `GuestManager` | `src/main/java/com/sit/campusevents/services/GuestManager.java` | Implemented | Tested | Ready for Review | Planned | Planned |
| AB-05 | Abdu (`abdulhakimjeylo`) | Fix `GuestController` unchecked warning, add type/invitation filters, and add Remove Guest with confirmation | `src/main/java/com/sit/campusevents/controllers/GuestController.java` | Implemented | Tested | Ready for Review | Planned | Planned |
| AB-06 | Abdu (`abdulhakimjeylo`) | Fix `StudentPortalController` unchecked warnings, filter ended events, show `OPEN`/`CLOSED` state and `Registered At`, confirm cancel | `src/main/java/com/sit/campusevents/controllers/StudentPortalController.java` | Implemented | Tested | Ready for Review | Planned | Planned |
| AB-07 | Abdu (`abdulhakimjeylo`) | Document env vars, migration `001_non_destructive_updates.sql`, Maven commands, and Windows App Control note in `README.md` | `README.md` | Implemented | Tested | Ready for Review | Planned | Planned |
| AB-08 | Abdu (`abdulhakimjeylo`) | Add `GuestModelTest` JUnit 5 suite for guest constructor validation and state invariants | `src/test/java/com/sit/campusevents/GuestModelTest.java` | Implemented | Tested | Ready for Review | Planned | Planned |
| AB-09 | Abdu (`abdulhakimjeylo`) | Add `GuestManagerTest` JUnit 5 suite for role enforcement, duplicate email, filters, and delete guard | `src/test/java/com/sit/campusevents/GuestManagerTest.java` | Implemented | Tested | Ready for Review | Planned | Planned |
| AB-10 | Abdu (`abdulhakimjeylo`) | Add `StudentBrowsingTest` JUnit 5 suite verifying `DRAFT` and `CANCELLED` events are never exposed | `src/test/java/com/sit/campusevents/StudentBrowsingTest.java` | Implemented | Tested | Ready for Review | Planned | Planned |
| MK-01 | Mekdes (`mekdes456`) | Prevent FIFO waitlist promotion after `event.end_datetime` has passed in `RegistrationDAO` | `src/main/java/com/sit/campusevents/dao/RegistrationDAO.java` | Implemented | Tested | Ready for Review | Planned | Planned |
| MK-02 | Mekdes (`mekdes456`) | Add `consumesCapacity()` and `isActive()` domain helpers to `RegistrationStatus` | `src/main/java/com/sit/campusevents/models/RegistrationStatus.java` | Implemented | Tested | Ready for Review | Planned | Planned |
| MK-03 | Mekdes (`mekdes456`) | Add `isActive()`, `isConfirmed()`, `isWaitlisted()`, and null-safe status setter in `Registration` | `src/main/java/com/sit/campusevents/models/Registration.java` | Implemented | Tested | Ready for Review | Planned | Planned |
| MK-04 | Mekdes (`mekdes456`) | Enforce attendee name/email max lengths and add `searchRegistrationsForOrganizer` in `RegistrationManager` | `src/main/java/com/sit/campusevents/services/RegistrationManager.java` | Implemented | Tested | Ready for Review | Planned | Planned |
| MK-05 | Mekdes (`mekdes456`) | Validate `eventId` and add `promoteAllEligibleWaitlisted` in `WaitingListManager` | `src/main/java/com/sit/campusevents/services/WaitingListManager.java` | Implemented | Tested | Ready for Review | Planned | Planned |
| MK-06 | Mekdes (`mekdes456`) | Fix `RegistrationController` unchecked warning, add attendee/ref search, Promote Waitlisted, and cancel confirm | `src/main/java/com/sit/campusevents/controllers/RegistrationController.java` | Implemented | Tested | Ready for Review | Planned | Planned |
| MK-07 | Mekdes (`mekdes456`) | Convert `RegistrationManagerTest` to JUnit 5 `@Test` suite for registration, duplicates, FIFO promo, re-registration, deadline | `src/test/java/com/sit/campusevents/RegistrationManagerTest.java` | Implemented | Tested | Ready for Review | Planned | Planned |
| MK-08 | Mekdes (`mekdes456`) | Add `WaitingListManagerTest` JUnit 5 suite for non-confirmed cancel, cross-student block, and batch promotion | `src/test/java/com/sit/campusevents/WaitingListManagerTest.java` | Implemented | Tested | Ready for Review | Planned | Planned |
| MK-09 | Mekdes (`mekdes456`) | Add `RegistrationModelTest` JUnit 5 suite for `Registration` and `RegistrationStatus` helpers | `src/test/java/com/sit/campusevents/RegistrationModelTest.java` | Implemented | Tested | Ready for Review | Planned | Planned |
| MK-10 | Mekdes (`mekdes456`) | Add `RegistrationConcurrencyAndCapacityTest` JUnit 5 suite for ticket isolation and ticket-vs-event capacity | `src/test/java/com/sit/campusevents/RegistrationConcurrencyAndCapacityTest.java` | Implemented | Tested | Ready for Review | Planned | Planned |

---

## B. File Review Tracker (78 Project-Owned Files — 100% Reviewed)

| File path | Reviewed | Issue found | Improvement | Tested |
|---|---|---|---|---|
| `pom.xml` | Yes | Missing JUnit 5, Surefire plugin, and `--enable-native-access=javafx.graphics` | Fixed in `H-01` | Yes |
| `.gitignore` | Yes | None — ignores build output, class files, IDE dirs, logs, OS files | Left unchanged | N/A |
| `README.md` | Yes | Only contained title heading; lacked DB/env/migration/WDAC setup docs | Fixed in `AB-07` | Yes |
| `TASKS.md` | Yes | Tracking all 64 tasks, 78 files, and team contribution totals | Maintained here | N/A |
| `database/schema.sql` | Yes | Contains `DROP TABLE IF EXISTS`; matches live MySQL dump | Left unchanged (destructive; never run on populated DB) | N/A |
| `database/migrations/001_non_destructive_updates.sql` | Yes | Additive idempotent migration verified against schema requirements | Left unchanged | Yes (`SchemaMigrationTest`) |
| `src/main/java/com/sit/campusevents/MainApp.java` | Yes | Did not clear `SessionManager` on primary stage close | Fixed in `H-11` | Yes |
| `src/main/java/com/sit/campusevents/config/DatabaseConnection.java` | Yes | `serverTimezone=UTC` caused 3h skew vs MySQL `SYSTEM` clock | Fixed in `DW-01` | Yes (`DatabaseConnectionTest`) |
| `src/main/java/com/sit/campusevents/models/Attendance.java` | Yes | Missing constructor/setter validation on IDs and `AttendanceStatus` | Fixed in `HW-03` | Yes |
| `src/main/java/com/sit/campusevents/models/AttendanceStatus.java` | Yes | Lacked `isPresent()` and safe `fromString()` | Fixed in `HW-02` | Yes |
| `src/main/java/com/sit/campusevents/models/CampusLocation.java` | Yes | Lacked `equals`/`hashCode` by `locationId` and null `locationName` guard | Fixed in `DW-03` | Yes (`CampusLocationTest`) |
| `src/main/java/com/sit/campusevents/models/Event.java` | Yes | `setLocationIds(null)` threw NPE | Fixed in `MS-02` | Yes (`EventModelTest`) |
| `src/main/java/com/sit/campusevents/models/EventStatus.java` | Yes | Lacked domain lifecycle and visibility helpers | Fixed in `MS-03` | Yes (`EventModelTest`) |
| `src/main/java/com/sit/campusevents/models/Guest.java` | Yes | Lacked field length guards in constructor and `canMarkPresent()` helper | Fixed in `AB-02` | Yes (`GuestModelTest`) |
| `src/main/java/com/sit/campusevents/models/Organizer.java` | Yes | Default constructor left `role`/`accountStatus` null | Fixed in `H-04` | Yes (`SessionManagerTest`) |
| `src/main/java/com/sit/campusevents/models/Person.java` | Yes | Lacked `isActive()` helper and safe `toString()` | Fixed in `H-05` | Yes |
| `src/main/java/com/sit/campusevents/models/Registration.java` | Yes | Lacked status helpers and null-safe `setRegistrationStatus` | Fixed in `MK-03` | Yes (`RegistrationModelTest`) |
| `src/main/java/com/sit/campusevents/models/RegistrationStatus.java` | Yes | Lacked `consumesCapacity()` and `isActive()` helpers | Fixed in `MK-02` | Yes (`RegistrationModelTest`) |
| `src/main/java/com/sit/campusevents/models/Student.java` | Yes | Default constructor left `role`/`accountStatus` null | Fixed in `H-04` | Yes (`SessionManagerTest`) |
| `src/main/java/com/sit/campusevents/models/TicketType.java` | Yes | Lacked `hasAvailableSeats()` and null-safe `toString()` | Fixed in `MS-02` | Yes (`TicketTypeModelTest`) |
| `src/main/java/com/sit/campusevents/models/UserRole.java` | Yes | Role classification duplicated across classes | Fixed in `H-03` | Yes (`SessionManagerTest`) |
| `src/main/java/com/sit/campusevents/dao/AttendanceDAO.java` | Yes | Allowed attendance marking on `DRAFT`/`CANCELLED` events | Fixed in `HW-04` | Yes (`AttendanceManagerTest`) |
| `src/main/java/com/sit/campusevents/dao/CampusLocationDAO.java` | Yes | Lacked upcoming-event check and recursive ancestor/descendant query | Fixed in `DW-02` | Yes (`CampusLocationDAOIntegrationTest`) |
| `src/main/java/com/sit/campusevents/dao/DashboardDAO.java` | Yes | Overview query sorted oldest-first instead of prioritizing upcoming published events | Fixed in `HW-05` | Yes (`DashboardAndReportTest`) |
| `src/main/java/com/sit/campusevents/dao/EventDAO.java` | Yes | Overlap check missed parent/child venues; lacked `deleteDraftEvent` | Fixed in `MS-04` | Yes (`EventManagerTest`) |
| `src/main/java/com/sit/campusevents/dao/GuestDAO.java` | Yes | Lacked `deleteGuest` and type/invitation filters | Fixed in `AB-03` | Yes (`GuestManagerTest`) |
| `src/main/java/com/sit/campusevents/dao/RegistrationDAO.java` | Yes | Waitlist promotion ignored `event.end_datetime` | Fixed in `MK-01` | Yes (`RegistrationManagerTest`) |
| `src/main/java/com/sit/campusevents/dao/ReportDAO.java` | Yes | Lacked `getOverallTotals` SQL aggregation | Fixed in `HW-08` | Yes (`DashboardAndReportTest`) |
| `src/main/java/com/sit/campusevents/dao/TicketTypeDAO.java` | Yes | Lacked `deleteTicketType` and `getTotalTicketCapacityForEvent` | Fixed in `MS-05` | Yes (`TicketTypeManagerTest`) |
| `src/main/java/com/sit/campusevents/dao/UserDAO.java` | Yes | Raw SQL `23000` on duplicate ID/email; lacked profile/status updates | Fixed in `H-08` | Yes (`AuthServiceTest`) |
| `src/main/java/com/sit/campusevents/services/AttendanceManager.java` | Yes | Did not verify explicit `recordedBy` references an active organizer | Fixed in `HW-06` | Yes (`AttendanceManagerTest`) |
| `src/main/java/com/sit/campusevents/services/AuthService.java` | Yes | `createAdmin` missed email regex; missing max-length guards | Fixed in `H-07` | Yes (`AuthServiceTest`) |
| `src/main/java/com/sit/campusevents/services/EventManager.java` | Yes | Allowed invalid `EventStatus` transitions (`COMPLETED`->`PUBLISHED`, `DRAFT`->`COMPLETED`) | Fixed in `MS-01` | Yes (`EventManagerTest`) |
| `src/main/java/com/sit/campusevents/services/GuestManager.java` | Yes | Allowed `DECLINED`->`CONFIRMED` contradicting `Guest` model; lacked `deleteGuest`/filters | Fixed in `AB-04` | Yes (`GuestManagerTest`) |
| `src/main/java/com/sit/campusevents/services/LocationManager.java` | Yes | Allowed active child under inactive parent and deactivating venue with upcoming events | Fixed in `DW-04` | Yes (`LocationManagerTest`) |
| `src/main/java/com/sit/campusevents/services/RegistrationManager.java` | Yes | Lacked name/email length bounds and organizer search helper | Fixed in `MK-04` | Yes (`RegistrationManagerTest`) |
| `src/main/java/com/sit/campusevents/services/ReportManager.java` | Yes | Lacked `organizerId <= 0` guard and `getOverallTotals` | Fixed in `HW-08` | Yes (`DashboardAndReportTest`) |
| `src/main/java/com/sit/campusevents/services/SessionManager.java` | Yes | `currentUser` not `volatile`; duplicated role checks | Fixed in `H-06` | Yes (`SessionManagerTest`) |
| `src/main/java/com/sit/campusevents/services/TicketTypeManager.java` | Yes | Allowed lowering `ticketCapacity` below confirmed count or exceeding event capacity | Fixed in `MS-06` | Yes (`TicketTypeManagerTest`) |
| `src/main/java/com/sit/campusevents/services/UserManager.java` | Yes | Lacked `updateProfile`, `listAllUsers`, and `setAccountStatus` | Fixed in `H-09` | Yes (`AuthServiceTest`) |
| `src/main/java/com/sit/campusevents/services/WaitingListManager.java` | Yes | Lacked `promoteAllEligibleWaitlisted` batch promotion | Fixed in `MK-05` | Yes (`WaitingListManagerTest`) |
| `src/main/java/com/sit/campusevents/utils/AppNavigator.java` | Yes | Lacked `hasPrimaryStage()` stage check helper | Fixed in `H-11` | Yes |
| `src/main/java/com/sit/campusevents/utils/PasswordUtil.java` | Yes | `verifyPassword`/`hashPassword` threw NPE on `null` input | Fixed in `H-02` | Yes (`PasswordUtilTest`) |
| `src/main/java/com/sit/campusevents/utils/UiHelper.java` | Yes | Lacked confirmation dialog and `trimOrNull` helper | Fixed in `AB-01` | Yes |
| `src/main/java/com/sit/campusevents/controllers/AttendanceController.java` | Yes | Unchecked `addAll` warning; lacked Refresh button | Fixed in `HW-01` | Yes (`UiSmokeCheck`) |
| `src/main/java/com/sit/campusevents/controllers/DashboardController.java` | Yes | Unchecked `addAll` warning; lacked Refresh button | Fixed in `HW-07` | Yes (`UiSmokeCheck`) |
| `src/main/java/com/sit/campusevents/controllers/EventController.java` | Yes | Unchecked warnings; missing deadline column, Delete Ticket, cancel confirm | Fixed in `MS-07` | Yes (`UiSmokeCheck`) |
| `src/main/java/com/sit/campusevents/controllers/GuestController.java` | Yes | Unchecked warning; lacked type/invitation filters and Remove Guest | Fixed in `AB-05` | Yes (`UiSmokeCheck`) |
| `src/main/java/com/sit/campusevents/controllers/LoginController.java` | Yes | Lacked Enter-key submit, UI length checks, and password clear on submit | Fixed in `H-10` | Yes (`UiSmokeCheck`) |
| `src/main/java/com/sit/campusevents/controllers/RegistrationController.java` | Yes | Unchecked warning; lacked search box, Promote Waitlisted, cancel confirm | Fixed in `MK-06` | Yes (`UiSmokeCheck`) |
| `src/main/java/com/sit/campusevents/controllers/ReportsController.java` | Yes | Unchecked warnings; lacked CSV export | Fixed in `HW-09` | Yes (`UiSmokeCheck`) |
| `src/main/java/com/sit/campusevents/controllers/StudentPortalController.java` | Yes | Unchecked warnings; showed ended events; lacked `OPEN`/`CLOSED` badge, `Registered At`, cancel confirm | Fixed in `AB-06` | Yes (`UiSmokeCheck`) |
| `src/main/java/com/sit/campusevents/controllers/VenueController.java` | Yes | Unchecked warning; parent dropdown allowed self/descendants on edit; lacked search | Fixed in `DW-05` | Yes (`UiSmokeCheck`) |
| `src/main/resources/com/sit/campusevents/css/.gitkeep` | Yes | Directory placeholder | Left unchanged | N/A |
| `src/main/resources/com/sit/campusevents/fxml/.gitkeep` | Yes | Directory placeholder | Left unchanged | N/A |
| `src/main/resources/com/sit/campusevents/images/.gitkeep` | Yes | Directory placeholder | Left unchanged | N/A |
| `src/test/java/com/sit/campusevents/.gitkeep` | Yes | Directory placeholder | Left unchanged | N/A |
| `src/test/java/com/sit/campusevents/AttendanceManagerTest.java` | Yes | Added JUnit 5 test suite (`HW-10`) | New test file | Yes |
| `src/test/java/com/sit/campusevents/AuthServiceTest.java` | Yes | Added JUnit 5 test suite (`H-12`) | New test file | Yes |
| `src/test/java/com/sit/campusevents/CampusLocationDAOIntegrationTest.java` | Yes | Added JUnit 5 test suite (`DW-09`) | New test file | Yes |
| `src/test/java/com/sit/campusevents/CampusLocationTest.java` | Yes | Added JUnit 5 test suite (`DW-07`) | New test file | Yes |
| `src/test/java/com/sit/campusevents/DashboardAndReportTest.java` | Yes | Added JUnit 5 test suite (`HW-11`) | New test file | Yes |
| `src/test/java/com/sit/campusevents/DatabaseConnectionTest.java` | Yes | Added JUnit 5 test suite (`DW-06`) | New test file | Yes |
| `src/test/java/com/sit/campusevents/EventManagerTest.java` | Yes | Added JUnit 5 test suite (`MS-10`) | New test file | Yes |
| `src/test/java/com/sit/campusevents/EventModelTest.java` | Yes | Added JUnit 5 test suite (`MS-08`) | New test file | Yes |
| `src/test/java/com/sit/campusevents/GuestManagerTest.java` | Yes | Added JUnit 5 test suite (`AB-09`) | New test file | Yes |
| `src/test/java/com/sit/campusevents/GuestModelTest.java` | Yes | Added JUnit 5 test suite (`AB-08`) | New test file | Yes |
| `src/test/java/com/sit/campusevents/LocationManagerTest.java` | Yes | Added JUnit 5 test suite (`DW-08`) | New test file | Yes |
| `src/test/java/com/sit/campusevents/PasswordUtilTest.java` | Yes | Added JUnit 5 test suite (`H-02`) | New test file | Yes |
| `src/test/java/com/sit/campusevents/RegistrationConcurrencyAndCapacityTest.java` | Yes | Added JUnit 5 test suite (`MK-10`) | New test file | Yes |
| `src/test/java/com/sit/campusevents/RegistrationManagerTest.java` | Yes | Converted from `main()` script to JUnit 5 `@Test` suite (`MK-07`) | Fixed in `MK-07` | Yes |
| `src/test/java/com/sit/campusevents/RegistrationModelTest.java` | Yes | Added JUnit 5 test suite (`MK-09`) | New test file | Yes |
| `src/test/java/com/sit/campusevents/SchemaMigrationTest.java` | Yes | Added JUnit 5 test suite (`DW-10`) | New test file | Yes |
| `src/test/java/com/sit/campusevents/SessionManagerTest.java` | Yes | Added JUnit 5 test suite (`H-12`) | New test file | Yes |
| `src/test/java/com/sit/campusevents/StudentBrowsingTest.java` | Yes | Added JUnit 5 test suite (`AB-10`) | New test file | Yes |
| `src/test/java/com/sit/campusevents/TicketTypeManagerTest.java` | Yes | Added JUnit 5 test suite (`MS-11`) | New test file | Yes |
| `src/test/java/com/sit/campusevents/TicketTypeModelTest.java` | Yes | Added JUnit 5 test suite (`MS-09`) | New test file | Yes |
| `src/test/java/com/sit/campusevents/WaitingListManagerTest.java` | Yes | Added JUnit 5 test suite (`MK-08`) | New test file | Yes |

---

## C. Contribution Totals

| Member | Assigned tasks | Implemented & tested tasks (Ready for Review) | Actual commits (prior on `origin/main`) | Actual pushes (`origin/main`) |
|---|---:|---:|---:|---:|
| Halid (`HalidHussenGit`) | 12 | 12 (`H-01`..`H-12`) | 30 (`21` HalidHussenGit + `9` Halid Hussen Yebre) | 30 |
| Meseret (`meserettt`) | 11 | 11 (`MS-01`..`MS-11`) | 13 (`7` meserettt + `4` meseret + `2` Meseret) | 13 |
| Hiwot (`hiwotaworku`) | 11 | 11 (`HW-01`..`HW-11`) | 9 (`6` hiwotaworku + `3` Hiwot) | 9 |
| Dawit (`dawitdmosisa-hub`) | 10 | 10 (`DW-01`..`DW-10`) | 9 (`8` dawitdmosisa-hub + `1` Dawit) | 9 |
| Abdu (`abdulhakimjeylo`) | 10 | 10 (`AB-01`..`AB-10`) | 8 (`7` abdulhakimjeylo + `1` Abdulhakim) | 8 |
| Mekdes (`mekdes456`) | 10 | 10 (`MK-01`..`MK-10`) | 16 (`4` mekdes456 + `12` Mekdes Haile) | 16 |
| **Total** | **64** | **64** | **85** | **85** |

---

## D. Status Definitions

- **Planned:** Audited and queued in `TASKS.md`; not yet modified.
- **In Progress:** Currently being edited.
- **Implemented:** Code changes written locally; tests pending.
- **Tested:** Compiled and verified via JUnit 5 / MySQL 8.4 / JavaFX smoke checks.
- **Ready for Review:** Tested and diff-checked; ready for the responsible member to `git add` / `commit` / `push`.
- **Committed:** Verified in local `git log`.
- **Pushed:** Verified on `origin/main`.
