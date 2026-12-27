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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WaitingListManagerTest {

    private final AuthService authService = new AuthService();
    private final UserDAO userDAO = new UserDAO();
    private final EventManager eventManager = new EventManager();
    private final TicketTypeManager ticketTypeManager = new TicketTypeManager();
    private final RegistrationManager registrationManager = new RegistrationManager();
    private final WaitingListManager waitingListManager = new WaitingListManager();

    private Long eventId;
    private final List<Long> userIds = new ArrayList<>();

    @AfterEach
    void cleanup() throws Exception {
        SessionManager.clearSession();
        try (Connection conn = DatabaseConnection.getConnection()) {
            if (eventId != null) {
                exec(conn, "DELETE FROM registrations WHERE event_id = ?", eventId);
                exec(conn, "DELETE FROM ticket_types WHERE event_id = ?", eventId);
                exec(conn, "DELETE FROM event_locations WHERE event_id = ?", eventId);
                exec(conn, "DELETE FROM events WHERE event_id = ?", eventId);
            }
            for (Long uid : userIds) {
                exec(conn, "DELETE FROM users WHERE user_id = ?", uid);
            }
        }
        eventId = null;
        userIds.clear();
    }

    @Test
    void cancellingWaitlistedDoesNotPromoteAndCapacityIncreasePromotesAll() throws Exception {
        String suffix = String.valueOf(System.currentTimeMillis());
        Student s1 = authService.registerUser("Abebe", "Bikila", "wl1_" + suffix + "@sit.edu", "pass1234");
        Student s2 = authService.registerUser("Birtukan", "Tadesse", "wl2_" + suffix + "@sit.edu", "pass1234");
        Student s3 = authService.registerUser("Chala", "Bekele", "wl3_" + suffix + "@sit.edu", "pass1234");
        userIds.addAll(List.of(s1.getUserId(), s2.getUserId(), s3.getUserId()));

        Person organizer = userDAO.findById(2L);
        SessionManager.setCurrentUser(organizer);

        LocalDateTime start = LocalDateTime.now().plusDays(6);
        Event ev = new Event(organizer.getUserId(), "WL Test " + suffix, "Desc", "Seminar",
                start, start.plusHours(2), start.minusHours(1), 1);
        ev.setLocationIds(List.of(8L));
        ev.setEventStatus(EventStatus.PUBLISHED);
        eventManager.createEvent(ev);
        eventId = ev.getEventId();

        TicketType ticket = ticketTypeManager.createTicketType(
                new TicketType(eventId, "General", "", BigDecimal.ZERO, 1));

        SessionManager.setCurrentUser(s1);
        Registration r1 = registrationManager.registerStudent(s1, eventId, ticket.getTicketTypeId(), null);

        SessionManager.setCurrentUser(s2);
        Registration r2 = registrationManager.registerStudent(s2, eventId, ticket.getTicketTypeId(), null);
        assertEquals(RegistrationStatus.WAITLISTED, r2.getRegistrationStatus());

        // s2 cannot cancel s1's registration
        assertThrows(SecurityException.class, () -> waitingListManager.cancelRegistration(r1.getRegistrationId()));

        SessionManager.setCurrentUser(s3);
        Registration r3 = registrationManager.registerStudent(s3, eventId, ticket.getTicketTypeId(), null);
        assertEquals(RegistrationStatus.WAITLISTED, r3.getRegistrationStatus());

        // Cancelling waitlisted r2 should NOT promote r3
        SessionManager.setCurrentUser(s2);
        RegistrationDAO.CancelResult wlCancel = waitingListManager.cancelAndGetPromotion(r2.getRegistrationId());
        assertTrue(wlCancel.cancelled());
        assertNull(wlCancel.promotedRegistrationId());

        // Increase event & ticket capacity -> batch promote brings r3 to CONFIRMED
        SessionManager.setCurrentUser(organizer);
        ev.setCapacity(2);
        eventManager.updateEvent(ev);
        ticket.setTicketCapacity(2);
        ticketTypeManager.updateTicketType(ticket);

        assertEquals(1, waitingListManager.promoteAllEligibleWaitlisted(eventId));
        assertEquals(RegistrationStatus.CONFIRMED,
                registrationManager.getRegistrationById(r3.getRegistrationId()).getRegistrationStatus());
    }

    private void exec(Connection conn, String sql, long id) throws Exception {
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setLong(1, id);
            stmt.executeUpdate();
        }
    }
}
