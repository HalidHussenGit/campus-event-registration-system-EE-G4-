package com.sit.campusevents;

import com.sit.campusevents.config.DatabaseConnection;
import com.sit.campusevents.dao.RegistrationDAO;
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
import com.sit.campusevents.services.WaitingListManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RegistrationManagerTest {

    private final AuthService authService = new AuthService();
    private final UserDAO userDAO = new UserDAO();
    private final EventManager eventManager = new EventManager();
    private final TicketTypeManager ticketTypeManager = new TicketTypeManager();
    private final RegistrationManager registrationManager = new RegistrationManager();
    private final WaitingListManager waitingListManager = new WaitingListManager();

    private final List<Long> createdEventIds = new ArrayList<>();
    private final List<Long> createdUserIds = new ArrayList<>();

    @AfterEach
    void cleanup() throws Exception {
        SessionManager.clearSession();
        try (Connection conn = DatabaseConnection.getConnection()) {
            for (Long eid : createdEventIds) {
                exec(conn, "DELETE FROM registrations WHERE event_id = ?", eid);
                exec(conn, "DELETE FROM ticket_types WHERE event_id = ?", eid);
                exec(conn, "DELETE FROM event_locations WHERE event_id = ?", eid);
                exec(conn, "DELETE FROM events WHERE event_id = ?", eid);
            }
            for (Long uid : createdUserIds) {
                exec(conn, "DELETE FROM users WHERE user_id = ?", uid);
            }
        }
        createdEventIds.clear();
        createdUserIds.clear();
    }

    @Test
    void fullRegistrationWaitlistPromotionAndReregistrationFlow() throws Exception {
        String suffix = String.valueOf(System.currentTimeMillis());
        Student s1 = authService.registerUser("Hanna", "Alemu", "rs1_" + suffix + "@sit.edu", "pass1234");
        Student s2 = authService.registerUser("Kebede", "Tesfaye", "rs2_" + suffix + "@sit.edu", "pass1234");
        Student s3 = authService.registerUser("Lensa", "Worku", "rs3_" + suffix + "@sit.edu", "pass1234");
        createdUserIds.addAll(List.of(s1.getUserId(), s2.getUserId(), s3.getUserId()));

        Person organizer = userDAO.findById(2L);
        SessionManager.setCurrentUser(organizer);

        LocalDateTime start = LocalDateTime.now().plusDays(5);
        Event ev = new Event(organizer.getUserId(), "Reg Flow " + suffix, "Desc", "Technology",
                start, start.plusHours(3), start.minusHours(1), 2);
        ev.setLocationIds(List.of(8L));
        ev.setEventStatus(EventStatus.PUBLISHED);
        eventManager.createEvent(ev);
        createdEventIds.add(ev.getEventId());

        TicketType ticket = ticketTypeManager.createTicketType(
                new TicketType(ev.getEventId(), "Standard", "Seat", new BigDecimal("50.00"), 2));

        SessionManager.setCurrentUser(s1);
        Registration r1 = registrationManager.registerStudent(s1, ev.getEventId(), ticket.getTicketTypeId(), "0911000001");
        assertEquals(RegistrationStatus.CONFIRMED, r1.getRegistrationStatus());

        // Duplicate blocked
        assertThrows(IllegalStateException.class,
                () -> registrationManager.registerStudent(s1, ev.getEventId(), ticket.getTicketTypeId(), "0911000001"));

        SessionManager.setCurrentUser(s2);
        Registration r2 = registrationManager.registerStudent(s2, ev.getEventId(), ticket.getTicketTypeId(), "0911000002");
        assertEquals(RegistrationStatus.CONFIRMED, r2.getRegistrationStatus());

        SessionManager.setCurrentUser(s3);
        Registration r3 = registrationManager.registerStudent(s3, ev.getEventId(), ticket.getTicketTypeId(), "0911000003");
        assertEquals(RegistrationStatus.WAITLISTED, r3.getRegistrationStatus());

        // Cancel r1 -> r3 promoted FIFO
        SessionManager.setCurrentUser(s1);
        RegistrationDAO.CancelResult cancelRes = waitingListManager.cancelAndGetPromotion(r1.getRegistrationId());
        assertTrue(cancelRes.cancelled());
        assertNotNull(cancelRes.promotedRegistrationId());
        assertEquals(r3.getRegistrationId(), cancelRes.promotedRegistrationId());

        // Re-register s1 after cancellation without violating unique constraints
        Registration r1Again = registrationManager.registerStudent(s1, ev.getEventId(), ticket.getTicketTypeId(), "0911000001");
        assertEquals(RegistrationStatus.WAITLISTED, r1Again.getRegistrationStatus());
        assertEquals(2, registrationManager.getConfirmedCount(ev.getEventId(), ticket.getTicketTypeId()));
        assertEquals(1, registrationManager.getWaitlistedCount(ev.getEventId(), ticket.getTicketTypeId()));
    }

    @Test
    void blocksRegistrationAfterDeadline() throws Exception {
        String suffix = String.valueOf(System.currentTimeMillis());
        Student s = authService.registerUser("Late Student", "late_" + suffix + "@sit.edu", "pass1234");
        createdUserIds.add(s.getUserId());

        Person organizer = userDAO.findById(2L);
        SessionManager.setCurrentUser(organizer);

        LocalDateTime start = LocalDateTime.now().plusDays(3);
        Event closedEv = new Event(organizer.getUserId(), "Closed Deadline " + suffix, "Desc", "Academic",
                start, start.plusHours(2), LocalDateTime.now().minusMinutes(10), 10);
        closedEv.setLocationIds(List.of(9L));
        closedEv.setEventStatus(EventStatus.PUBLISHED);
        eventManager.createEvent(closedEv);
        createdEventIds.add(closedEv.getEventId());

        TicketType ticket = ticketTypeManager.createTicketType(
                new TicketType(closedEv.getEventId(), "Free", "", BigDecimal.ZERO, 10));

        SessionManager.setCurrentUser(s);
        assertThrows(IllegalStateException.class,
                () -> registrationManager.registerStudent(s, closedEv.getEventId(), ticket.getTicketTypeId(), null));
    }

    private void exec(Connection conn, String sql, long id) throws Exception {
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setLong(1, id);
            stmt.executeUpdate();
        }
    }
}
