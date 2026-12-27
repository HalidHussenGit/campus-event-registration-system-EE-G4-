package com.sit.campusevents;

import com.sit.campusevents.config.DatabaseConnection;
import com.sit.campusevents.dao.UserDAO;
import com.sit.campusevents.models.Event;
import com.sit.campusevents.models.EventStatus;
import com.sit.campusevents.models.Person;
import com.sit.campusevents.models.Registration;
import com.sit.campusevents.models.RegistrationStatus;
import com.sit.campusevents.models.Student;
import com.sit.campusevents.models.TicketType;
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
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RegistrationConcurrencyAndCapacityTest {

    private final AuthService authService = new AuthService();
    private final UserDAO userDAO = new UserDAO();
    private final EventManager eventManager = new EventManager();
    private final TicketTypeManager ticketTypeManager = new TicketTypeManager();
    private final RegistrationManager registrationManager = new RegistrationManager();

    private final List<Long> eventIds = new ArrayList<>();
    private final List<Long> userIds = new ArrayList<>();

    @AfterEach
    void cleanup() throws Exception {
        SessionManager.clearSession();
        try (Connection conn = DatabaseConnection.getConnection()) {
            for (Long eid : eventIds) {
                exec(conn, "DELETE FROM registrations WHERE event_id = ?", eid);
                exec(conn, "DELETE FROM ticket_types WHERE event_id = ?", eid);
                exec(conn, "DELETE FROM event_locations WHERE event_id = ?", eid);
                exec(conn, "DELETE FROM events WHERE event_id = ?", eid);
            }
            for (Long uid : userIds) {
                exec(conn, "DELETE FROM users WHERE user_id = ?", uid);
            }
        }
        eventIds.clear();
        userIds.clear();
    }

    @Test
    void enforcesTicketIsolationAndSeparateTicketVsEventCaps() throws Exception {
        String suffix = String.valueOf(System.currentTimeMillis());
        Student s1 = authService.registerUser("Dawit", "Mamo", "cap1_" + suffix + "@sit.edu", "pass1234");
        Student s2 = authService.registerUser("Eden", "Solomon", "cap2_" + suffix + "@sit.edu", "pass1234");
        userIds.addAll(List.of(s1.getUserId(), s2.getUserId()));

        Person organizer = userDAO.findById(2L);
        SessionManager.setCurrentUser(organizer);

        LocalDateTime start = LocalDateTime.now().plusDays(11);
        Event ev1 = new Event(organizer.getUserId(), "Ev1 " + suffix, "Desc", "Tech",
                start, start.plusHours(2), start.minusHours(1), 5);
        ev1.setLocationIds(List.of(8L));
        ev1.setEventStatus(EventStatus.PUBLISHED);
        eventManager.createEvent(ev1);
        eventIds.add(ev1.getEventId());

        Event ev2 = new Event(organizer.getUserId(), "Ev2 " + suffix, "Desc", "Tech",
                start.plusDays(1), start.plusDays(1).plusHours(2), start, 5);
        ev2.setLocationIds(List.of(8L));
        ev2.setEventStatus(EventStatus.PUBLISHED);
        eventManager.createEvent(ev2);
        eventIds.add(ev2.getEventId());

        TicketType t1 = ticketTypeManager.createTicketType(
                new TicketType(ev1.getEventId(), "Limited", "", BigDecimal.ZERO, 1));
        TicketType t2 = ticketTypeManager.createTicketType(
                new TicketType(ev2.getEventId(), "OtherEventTicket", "", BigDecimal.ZERO, 5));

        SessionManager.setCurrentUser(s1);
        // Cross-event ticket mismatch rejected
        assertThrows(IllegalArgumentException.class,
                () -> registrationManager.registerStudent(s1, ev1.getEventId(), t2.getTicketTypeId(), null));

        // 1st fits t1 capacity (1/1)
        Registration r1 = registrationManager.registerStudent(s1, ev1.getEventId(), t1.getTicketTypeId(), null);
        assertEquals(RegistrationStatus.CONFIRMED, r1.getRegistrationStatus());

        // 2nd hits ticket cap (1) even though event cap (5) is not full -> WAITLISTED
        SessionManager.setCurrentUser(s2);
        Registration r2 = registrationManager.registerStudent(s2, ev1.getEventId(), t1.getTicketTypeId(), null);
        assertEquals(RegistrationStatus.WAITLISTED, r2.getRegistrationStatus());
    }

    private void exec(Connection conn, String sql, long id) throws Exception {
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setLong(1, id);
            stmt.executeUpdate();
        }
    }
}
