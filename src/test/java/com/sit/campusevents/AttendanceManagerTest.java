package com.sit.campusevents;

import com.sit.campusevents.config.DatabaseConnection;
import com.sit.campusevents.dao.UserDAO;
import com.sit.campusevents.models.AttendanceStatus;
import com.sit.campusevents.models.Event;
import com.sit.campusevents.models.EventStatus;
import com.sit.campusevents.models.Person;
import com.sit.campusevents.models.Registration;
import com.sit.campusevents.models.Student;
import com.sit.campusevents.models.TicketType;
import com.sit.campusevents.services.AttendanceManager;
import com.sit.campusevents.services.AuthService;
import com.sit.campusevents.services.EventManager;
import com.sit.campusevents.services.RegistrationManager;
import com.sit.campusevents.services.SessionManager;
import com.sit.campusevents.services.TicketTypeManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AttendanceManagerTest {

    private final AttendanceManager attendanceManager = new AttendanceManager();
    private final EventManager eventManager = new EventManager();
    private final TicketTypeManager ticketTypeManager = new TicketTypeManager();
    private final RegistrationManager registrationManager = new RegistrationManager();
    private final AuthService authService = new AuthService();
    private final UserDAO userDAO = new UserDAO();

    private Long eventId;
    private Long studentId;

    @AfterEach
    void cleanup() throws Exception {
        SessionManager.clearSession();
        try (Connection conn = DatabaseConnection.getConnection()) {
            if (eventId != null) {
                exec(conn, "DELETE a FROM attendance a INNER JOIN registrations r ON r.registration_id = a.registration_id WHERE r.event_id = ?", eventId);
                exec(conn, "DELETE FROM registrations WHERE event_id = ?", eventId);
                exec(conn, "DELETE FROM ticket_types WHERE event_id = ?", eventId);
                exec(conn, "DELETE FROM event_locations WHERE event_id = ?", eventId);
                exec(conn, "DELETE FROM events WHERE event_id = ?", eventId);
            }
            if (studentId != null) {
                exec(conn, "DELETE FROM users WHERE user_id = ?", studentId);
            }
        }
        eventId = null;
        studentId = null;
    }

    @Test
    void enforcesOrganizerRoleUpsertAndBlocksCancelledEventAttendance() throws Exception {
        Person organizer = userDAO.findById(2L);
        String suffix = String.valueOf(System.currentTimeMillis());
        Student student = authService.registerUser("Att Student", "att_" + suffix + "@sit.edu", "pass1234");
        studentId = student.getUserId();

        SessionManager.setCurrentUser(organizer);
        LocalDateTime start = LocalDateTime.now().plusDays(4);
        Event ev = new Event(organizer.getUserId(), "Attendance Event", "Desc", "Academic",
                start, start.plusHours(2), start.minusHours(1), 5);
        ev.setLocationIds(List.of(8L));
        ev.setEventStatus(EventStatus.PUBLISHED);
        eventManager.createEvent(ev);
        eventId = ev.getEventId();

        TicketType ticket = ticketTypeManager.createTicketType(
                new TicketType(eventId, "Free", "", BigDecimal.ZERO, 5));

        SessionManager.setCurrentUser(student);
        Registration reg = registrationManager.registerStudent(student, eventId, ticket.getTicketTypeId(), null);
        assertTrue(attendanceManager.hasEligibleRegistration(studentId, eventId));
        assertThrows(SecurityException.class,
                () -> attendanceManager.markAttendance(reg.getRegistrationId(), AttendanceStatus.PRESENT, organizer.getUserId()));

        SessionManager.setCurrentUser(organizer);
        // Invalid recorder rejected
        assertThrows(IllegalArgumentException.class,
                () -> attendanceManager.markAttendance(reg.getRegistrationId(), AttendanceStatus.PRESENT, studentId));

        attendanceManager.markAttendance(reg.getRegistrationId(), AttendanceStatus.PRESENT, organizer.getUserId());
        attendanceManager.markAttendance(reg.getRegistrationId(), AttendanceStatus.ABSENT, organizer.getUserId());
        assertEquals(1, attendanceManager.getEventAttendance(eventId).size());
        assertFalse(attendanceManager.getEventAttendance(eventId).get(0).getAttendanceStatus().isPresent());

        // Cancelling event blocks further attendance updates
        eventManager.changeEventStatus(eventId, EventStatus.CANCELLED);
        assertThrows(IllegalStateException.class,
                () -> attendanceManager.markAttendance(reg.getRegistrationId(), AttendanceStatus.PRESENT, organizer.getUserId()));
    }

    private void exec(Connection conn, String sql, long id) throws Exception {
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setLong(1, id);
            stmt.executeUpdate();
        }
    }
}
