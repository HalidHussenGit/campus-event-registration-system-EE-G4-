package com.sit.campusevents;

import com.sit.campusevents.config.DatabaseConnection;
import com.sit.campusevents.dao.DashboardDAO;
import com.sit.campusevents.dao.RegistrationDAO;
import com.sit.campusevents.dao.ReportDAO;
import com.sit.campusevents.dao.UserDAO;
import com.sit.campusevents.models.AttendanceStatus;
import com.sit.campusevents.models.CampusLocation;
import com.sit.campusevents.models.Event;
import com.sit.campusevents.models.EventStatus;
import com.sit.campusevents.models.Guest;
import com.sit.campusevents.models.Person;
import com.sit.campusevents.models.Registration;
import com.sit.campusevents.models.RegistrationStatus;
import com.sit.campusevents.models.Student;
import com.sit.campusevents.models.TicketType;
import com.sit.campusevents.services.AttendanceManager;
import com.sit.campusevents.services.AuthService;
import com.sit.campusevents.services.EventManager;
import com.sit.campusevents.services.GuestManager;
import com.sit.campusevents.services.LocationManager;
import com.sit.campusevents.services.RegistrationManager;
import com.sit.campusevents.services.ReportManager;
import com.sit.campusevents.services.SessionManager;
import com.sit.campusevents.services.TicketTypeManager;
import com.sit.campusevents.services.WaitingListManager;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.time.LocalDateTime;
import java.util.List;

public class RegistrationManagerTest {

    public static void main(String[] args) throws Exception {
        AuthService authService = new AuthService();
        UserDAO userDAO = new UserDAO();
        LocationManager locationManager = new LocationManager();
        EventManager eventManager = new EventManager();
        TicketTypeManager ticketTypeManager = new TicketTypeManager();
        RegistrationManager registrationManager = new RegistrationManager();
        WaitingListManager waitingListManager = new WaitingListManager();
        GuestManager guestManager = new GuestManager();
        AttendanceManager attendanceManager = new AttendanceManager();
        ReportManager reportManager = new ReportManager();
        DashboardDAO dashboardDAO = new DashboardDAO();

        String suffix = String.valueOf(System.currentTimeMillis());
        Student s1 = null, s2 = null, s3 = null;
        CampusLocation loc = null;
        Event ev = null;
        Event overlapEv = null;
        TicketType ticket = null;
        Guest guest = null;

        try {
            // 1. Register 3 students (M1)
            s1 = authService.registerUser("Test Student One", "t1_" + suffix + "@sit.edu", "pass1234");
            s2 = authService.registerUser("Test Student Two", "t2_" + suffix + "@sit.edu", "pass1234");
            s3 = authService.registerUser("Test Student Three", "t3_" + suffix + "@sit.edu", "pass1234");

            // Login as student and verify organizer actions are blocked in service layer
            Person loggedS1 = authService.loginUser(s1.getEmail(), "pass1234");
            assertTrue(loggedS1 != null, "Student login should succeed");
            boolean blocked = false;
            try {
                locationManager.getAllLocations();
            } catch (SecurityException ex) {
                blocked = true;
            }
            assertTrue(blocked, "Students must be blocked from organizer service actions");

            // Login as existing organizer (user_id=2) via SessionManager for organizer operations
            Person organizer = userDAO.findById(2L);
            assertTrue(organizer != null, "Organizer account #2 must exist in DB");
            SessionManager.setCurrentUser(organizer);

            // 2. Venues (M5): create location and check circular parent rejection
            loc = locationManager.addLocation(1L, "Test Room " + suffix, "ROOM", "Temp test room", true);
            boolean cycleRejected = false;
            try {
                locationManager.updateLocation(loc.getLocationId(), loc.getLocationId(),
                        loc.getLocationName(), loc.getLocationType(), null, true);
            } catch (IllegalArgumentException ex) {
                cycleRejected = true;
            }
            assertTrue(cycleRejected, "Circular parent must be rejected");

            // 3. Events (M3) & Overlap check (M5)
            LocalDateTime start = LocalDateTime.now().plusDays(5);
            LocalDateTime end = start.plusHours(3);
            LocalDateTime deadline = start.minusHours(2);

            ev = new Event(organizer.getUserId(), "Test Event " + suffix, "Integration test",
                    "Technology", start, end, deadline, 2);
            ev.setLocationIds(List.of(loc.getLocationId()));
            ev.setEventStatus(EventStatus.DRAFT);
            eventManager.createEvent(ev);

            // Draft event must not appear in published events (M4)
            assertTrue(eventManager.getPublishedEvents("Test Event " + suffix, null).isEmpty(),
                    "Draft events must never be exposed in published browsing");

            // Overlapping event at same venue must be rejected
            overlapEv = new Event(organizer.getUserId(), "Overlap " + suffix, "Should fail",
                    "Workshop", start.plusMinutes(30), end.plusMinutes(30), deadline, 10);
            overlapEv.setLocationIds(List.of(loc.getLocationId()));
            overlapEv.setEventStatus(EventStatus.PUBLISHED);
            boolean overlapBlocked = false;
            try {
                eventManager.createEvent(overlapEv);
            } catch (IllegalArgumentException ex) {
                overlapBlocked = true;
            }
            assertTrue(overlapBlocked, "Overlapping event at same venue must be blocked");

            // Publish event
            eventManager.changeEventStatus(ev.getEventId(), EventStatus.PUBLISHED);
            assertTrue(eventManager.getPublishedEvents("Test Event " + suffix, null).size() == 1,
                    "Published event must appear in student browsing");

            // 4. Ticket types (M6)
            ticket = ticketTypeManager.createTicketType(
                    new TicketType(ev.getEventId(), "Standard", "General seat", new BigDecimal("50.00"), 2));
            assertTrue(ticket.getRemainingCapacity() == 2, "Initial remaining capacity should be 2");

            // 5. Registrations & Waitlist (M7 & M8)
            SessionManager.setCurrentUser(s1);
            Registration r1 = registrationManager.registerStudent(s1, ev.getEventId(), ticket.getTicketTypeId(), "0911000001");
            assertTrue(r1.getRegistrationStatus() == RegistrationStatus.CONFIRMED, "1st reg should be CONFIRMED");

            // Duplicate blocked
            boolean dupBlocked = false;
            try {
                registrationManager.registerStudent(s1, ev.getEventId(), ticket.getTicketTypeId(), "0911000001");
            } catch (IllegalStateException ex) {
                dupBlocked = true;
            }
            assertTrue(dupBlocked, "Duplicate active registration must be blocked");

            SessionManager.setCurrentUser(s2);
            Registration r2 = registrationManager.registerStudent(s2, ev.getEventId(), ticket.getTicketTypeId(), "0911000002");
            assertTrue(r2.getRegistrationStatus() == RegistrationStatus.CONFIRMED, "2nd reg should be CONFIRMED");

            SessionManager.setCurrentUser(s3);
            Registration r3 = registrationManager.registerStudent(s3, ev.getEventId(), ticket.getTicketTypeId(), "0911000003");
            assertTrue(r3.getRegistrationStatus() == RegistrationStatus.WAITLISTED, "3rd reg should be WAITLISTED");

            // Cancel r1 -> r3 promoted FIFO
            SessionManager.setCurrentUser(s1);
            RegistrationDAO.CancelResult cancelRes = waitingListManager.cancelAndGetPromotion(r1.getRegistrationId());
            assertTrue(cancelRes.cancelled(), "Cancellation should succeed");
            assertTrue(cancelRes.promotedRegistrationId() != null
                            && cancelRes.promotedRegistrationId() == r3.getRegistrationId(),
                    "r3 should be promoted FIFO when r1 cancels");

            // Re-register s1 after cancellation -> should succeed as WAITLISTED without breaking unique constraint
            Registration r1Again = registrationManager.registerStudent(s1, ev.getEventId(), ticket.getTicketTypeId(), "0911000001");
            assertTrue(r1Again.getRegistrationStatus() == RegistrationStatus.WAITLISTED,
                    "Re-registration after cancellation should succeed as WAITLISTED");

            // 6. Guests & Attendance & Reports & Dashboard (M9, M10, M11, M2)
            SessionManager.setCurrentUser(organizer);
            guest = guestManager.addGuest(ev.getEventId(), "Dr. Abebe", "abebe_" + suffix + "@sit.edu",
                    "0922000000", "SIT", Guest.GuestType.SPEAKER);
            guestManager.updateInvitationStatus(guest.getGuestId(), Guest.InvitationStatus.CONFIRMED);
            guestManager.markGuestAttendance(guest.getGuestId(), Guest.GuestAttendanceStatus.PRESENT);

            attendanceManager.markAttendance(r2.getRegistrationId(), AttendanceStatus.PRESENT, organizer.getUserId());
            // Upsert same registration to ABSENT
            attendanceManager.markAttendance(r2.getRegistrationId(), AttendanceStatus.ABSENT, organizer.getUserId());
            assertTrue(attendanceManager.getEventAttendance(ev.getEventId()).size() == 1,
                    "Attendance upsert must maintain 1 record per registration");

            DashboardDAO.DashboardStats stats = dashboardDAO.getOrganizerDashboardStats(organizer.getUserId());
            assertTrue(stats.totalEvents() >= 1 && stats.confirmedRegistrations() >= 2,
                    "Dashboard stats should reflect live DB counts");

            ReportDAO.EventSummaryMetrics rep = reportManager.getEventSummaryMetrics(organizer.getUserId());
            assertTrue(rep.publishedEvents() >= 1, "Report metrics should reflect live DB");

            System.out.println("ALL END-TO-END DB WORKFLOW ASSERTIONS PASSED!");

        } finally {
            // Clean up only rows created by this test run
            SessionManager.clearSession();
            try (Connection conn = DatabaseConnection.getConnection()) {
                if (ev != null && ev.getEventId() > 0) {
                    execDelete(conn, "DELETE a FROM attendance a INNER JOIN registrations r ON r.registration_id = a.registration_id WHERE r.event_id = ?", ev.getEventId());
                    execDelete(conn, "DELETE FROM guests WHERE event_id = ?", ev.getEventId());
                    execDelete(conn, "DELETE FROM registrations WHERE event_id = ?", ev.getEventId());
                    execDelete(conn, "DELETE FROM ticket_types WHERE event_id = ?", ev.getEventId());
                    execDelete(conn, "DELETE FROM event_locations WHERE event_id = ?", ev.getEventId());
                    execDelete(conn, "DELETE FROM events WHERE event_id = ?", ev.getEventId());
                }
                if (loc != null && loc.getLocationId() > 0) {
                    execDelete(conn, "DELETE FROM campus_locations WHERE location_id = ?", loc.getLocationId());
                }
                for (Student s : new Student[]{s1, s2, s3}) {
                    if (s != null && s.getUserId() > 0) {
                        execDelete(conn, "DELETE FROM users WHERE user_id = ?", s.getUserId());
                    }
                }
            }
        }
    }

    private static void execDelete(Connection conn, String sql, long id) {
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setLong(1, id);
            stmt.executeUpdate();
        } catch (Exception ignored) {
        }
    }

    private static void assertTrue(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError("ASSERTION FAILED: " + message);
        }
    }
}
