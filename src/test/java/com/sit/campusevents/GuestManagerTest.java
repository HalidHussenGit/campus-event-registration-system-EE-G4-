package com.sit.campusevents;

import com.sit.campusevents.config.DatabaseConnection;
import com.sit.campusevents.dao.UserDAO;
import com.sit.campusevents.models.Event;
import com.sit.campusevents.models.Guest;
import com.sit.campusevents.models.Guest.GuestAttendanceStatus;
import com.sit.campusevents.models.Guest.GuestType;
import com.sit.campusevents.models.Guest.InvitationStatus;
import com.sit.campusevents.models.Person;
import com.sit.campusevents.models.Student;
import com.sit.campusevents.services.EventManager;
import com.sit.campusevents.services.GuestManager;
import com.sit.campusevents.services.SessionManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GuestManagerTest {

    private final GuestManager guestManager = new GuestManager();
    private final EventManager eventManager = new EventManager();
    private final UserDAO userDAO = new UserDAO();
    private Long eventId;

    @AfterEach
    void cleanup() throws Exception {
        SessionManager.clearSession();
        if (eventId != null) {
            try (Connection conn = DatabaseConnection.getConnection()) {
                exec(conn, "DELETE FROM guests WHERE event_id = ?", eventId);
                exec(conn, "DELETE FROM event_locations WHERE event_id = ?", eventId);
                exec(conn, "DELETE FROM events WHERE event_id = ?", eventId);
            }
            eventId = null;
        }
    }

    @Test
    void enforcesGuestWorkflowFiltersDuplicatesAndDeleteGuard() throws Exception {
        SessionManager.setCurrentUser(new Student());
        assertThrows(SecurityException.class, () -> guestManager.searchGuests(null, null));

        Person organizer = userDAO.findById(2L);
        SessionManager.setCurrentUser(organizer);

        LocalDateTime start = LocalDateTime.now().plusDays(6);
        Event ev = new Event(organizer.getUserId(), "Guest Test Event", "Desc", "Cultural",
                start, start.plusHours(3), start.minusHours(1), 30);
        ev.setLocationIds(List.of(8L));
        eventManager.createEvent(ev);
        eventId = ev.getEventId();

        String suffix = String.valueOf(System.currentTimeMillis());
        String guestEmail = "vip_" + suffix + "@sit.edu";
        Guest g1 = guestManager.addGuest(eventId, "VIP Guest", guestEmail, "0911111111", "SIT", GuestType.VIP);

        // Duplicate email on same event blocked
        assertThrows(IllegalArgumentException.class,
                () -> guestManager.addGuest(eventId, "Dup VIP", guestEmail, null, "Org", GuestType.VIP));

        // Cannot mark PRESENT before CONFIRMED
        assertThrows(IllegalStateException.class,
                () -> guestManager.markGuestAttendance(g1.getGuestId(), GuestAttendanceStatus.PRESENT));

        assertTrue(guestManager.updateInvitationStatus(g1.getGuestId(), InvitationStatus.CONFIRMED));
        assertTrue(guestManager.markGuestAttendance(g1.getGuestId(), GuestAttendanceStatus.PRESENT));

        // Filtered search works
        assertEquals(1, guestManager.searchGuests(eventId, "VIP", GuestType.VIP, InvitationStatus.CONFIRMED).size());
        assertTrue(guestManager.searchGuests(eventId, "VIP", GuestType.SPEAKER, null).isEmpty());

        // Cannot delete guest once attendance is marked
        assertThrows(IllegalStateException.class, () -> guestManager.deleteGuest(g1.getGuestId()));

        // Unmarked guest can be deleted
        Guest g2 = guestManager.addGuest(eventId, "Removable Guest", null, null, "Partner", GuestType.SPONSOR);
        assertTrue(guestManager.deleteGuest(g2.getGuestId()));
        assertFalse(guestManager.deleteGuest(g2.getGuestId()));
    }

    private void exec(Connection conn, String sql, long id) throws Exception {
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setLong(1, id);
            stmt.executeUpdate();
        }
    }
}
