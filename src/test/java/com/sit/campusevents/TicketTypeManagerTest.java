package com.sit.campusevents;

import com.sit.campusevents.config.DatabaseConnection;
import com.sit.campusevents.dao.UserDAO;
import com.sit.campusevents.models.Event;
import com.sit.campusevents.models.Person;
import com.sit.campusevents.models.Student;
import com.sit.campusevents.models.TicketType;
import com.sit.campusevents.services.EventManager;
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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TicketTypeManagerTest {

    private final EventManager eventManager = new EventManager();
    private final TicketTypeManager ticketTypeManager = new TicketTypeManager();
    private final UserDAO userDAO = new UserDAO();
    private Long createdEventId;

    @AfterEach
    void cleanup() throws Exception {
        SessionManager.clearSession();
        if (createdEventId != null) {
            try (Connection conn = DatabaseConnection.getConnection()) {
                exec(conn, "DELETE FROM ticket_types WHERE event_id = ?", createdEventId);
                exec(conn, "DELETE FROM event_locations WHERE event_id = ?", createdEventId);
                exec(conn, "DELETE FROM events WHERE event_id = ?", createdEventId);
            }
            createdEventId = null;
        }
    }

    @Test
    void validatesPriceCapacityBoundsAndSafeDelete() throws Exception {
        Person organizer = userDAO.findById(2L);
        SessionManager.setCurrentUser(organizer);

        LocalDateTime start = LocalDateTime.now().plusDays(8);
        Event ev = new Event(organizer.getUserId(), "Ticket Test Event", "Desc", "Conference",
                start, start.plusHours(3), start.minusHours(2), 10);
        ev.setLocationIds(List.of(9L));
        eventManager.createEvent(ev);
        createdEventId = ev.getEventId();

        // Negative price and zero capacity rejected
        assertThrows(IllegalArgumentException.class, () -> ticketTypeManager.createTicketType(
                new TicketType(ev.getEventId(), "BadPrice", "", new BigDecimal("-1.00"), 5)));
        assertThrows(IllegalArgumentException.class, () -> ticketTypeManager.createTicketType(
                new TicketType(ev.getEventId(), "BadCap", "", BigDecimal.ZERO, 0)));
        assertThrows(IllegalArgumentException.class, () -> ticketTypeManager.createTicketType(
                new TicketType(ev.getEventId(), "OverCap", "", BigDecimal.TEN, 15)));

        TicketType created = ticketTypeManager.createTicketType(
                new TicketType(ev.getEventId(), "Early Bird", "Discount", new BigDecimal("25.50"), 8));
        assertEquals(8, created.getRemainingCapacity());

        created.setPrice(new BigDecimal("30.00"));
        TicketType updated = ticketTypeManager.updateTicketType(created);
        assertEquals(new BigDecimal("30.00"), updated.getPrice());

        // Student cannot delete ticket
        SessionManager.setCurrentUser(new Student());
        assertThrows(SecurityException.class,
                () -> ticketTypeManager.deleteTicketType(created.getTicketTypeId(), ev.getEventId()));

        SessionManager.setCurrentUser(organizer);
        assertTrue(ticketTypeManager.deleteTicketType(created.getTicketTypeId(), ev.getEventId()));
    }

    private void exec(Connection conn, String sql, long id) throws Exception {
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setLong(1, id);
            stmt.executeUpdate();
        }
    }
}
