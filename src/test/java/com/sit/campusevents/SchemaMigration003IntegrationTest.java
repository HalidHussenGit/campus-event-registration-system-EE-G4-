package com.sit.campusevents;

import com.sit.campusevents.config.DatabaseConnection;
import com.sit.campusevents.dao.GuestDAO;
import com.sit.campusevents.dao.UserDAO;
import com.sit.campusevents.models.Event;
import com.sit.campusevents.models.EventStatus;
import com.sit.campusevents.models.Guest;
import com.sit.campusevents.models.Guest.GuestType;
import com.sit.campusevents.models.Person;
import com.sit.campusevents.models.Student;
import com.sit.campusevents.models.TicketType;
import com.sit.campusevents.services.AuthService;
import com.sit.campusevents.services.EventManager;
import com.sit.campusevents.services.GuestManager;
import com.sit.campusevents.services.SessionManager;
import com.sit.campusevents.services.TicketTypeManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SchemaMigration003IntegrationTest {

    private final List<Long> createdUserIds = new ArrayList<>();
    private final List<Long> createdEventIds = new ArrayList<>();

    @AfterEach
    void cleanup() throws Exception {
        SessionManager.clearSession();
        try (Connection conn = DatabaseConnection.getConnection()) {
            for (Long eid : createdEventIds) {
                exec(conn, "DELETE FROM guests WHERE event_id = ?", eid);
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
    void migration003SqlIsNonDestructiveAndIdempotent() throws Exception {
        String sql = Files.readString(
                Path.of("database", "migrations", "003_user_names_and_guest_ticket_position.sql"),
                StandardCharsets.UTF_8
        ).toUpperCase();

        assertFalse(sql.contains("DROP TABLE"));
        assertFalse(sql.contains("DROP COLUMN"));
        assertFalse(sql.contains("TRUNCATE "));
        assertFalse(sql.contains("DELETE FROM "));
        assertTrue(sql.contains("FIRST_NAME"));
        assertTrue(sql.contains("LAST_NAME"));
        assertTrue(sql.contains("TICKET_TYPE_ID"));
        assertTrue(sql.contains("POSITION"));
        assertTrue(sql.contains("FK_GUEST_TICKET_EVENT"));
    }

    @Test
    void splitNamesAndGuestTicketPositionPersistInMySqlWhenMigrated() throws Exception {
        UserDAO userDAO = new UserDAO();
        GuestDAO guestDAO = new GuestDAO();
        boolean migrated = userDAO.hasSplitNameColumns() && guestDAO.hasExtendedGuestColumns();
        Assumptions.assumeTrue(migrated,
                "Migration 003 columns (users.first_name/last_name, guests.position/ticket_type_id) not yet applied by MySQL admin.");

        AuthService auth = new AuthService();
        String email = "m003_" + System.currentTimeMillis() + "@example.com";
        Student stu = auth.registerUser("Selamawit", "Tadesse-Bekele", email, "pass1234");
        createdUserIds.add(stu.getUserId());

        Person loaded = userDAO.findById(stu.getUserId());
        assertNotNull(loaded);
        assertEquals("Selamawit", loaded.getFirstName());
        assertEquals("Tadesse-Bekele", loaded.getLastName());
        assertEquals("Selamawit Tadesse-Bekele", loaded.getFullName());

        // Verify existing users retained full_name and split cleanly
        Person orig = userDAO.findById(1L);
        assertNotNull(orig);
        assertEquals("Aman Birhanu", orig.getFullName());
        assertEquals("Aman", orig.getFirstName());
        assertEquals("Birhanu", orig.getLastName());

        Person admin = userDAO.findById(2L);
        SessionManager.setCurrentUser(admin);

        EventManager em = new EventManager();
        TicketTypeManager tm = new TicketTypeManager();
        GuestManager gm = new GuestManager();

        LocalDateTime s = LocalDateTime.now().plusDays(50);
        Event ev1 = new Event(admin.getUserId(), "M003 Event A", "Desc", "Tech", s, s.plusHours(2), s.minusHours(1), 20);
        ev1.setLocationIds(List.of(8L));
        ev1.setEventStatus(EventStatus.PUBLISHED);
        em.createEvent(ev1);
        createdEventIds.add(ev1.getEventId());

        Event ev2 = new Event(admin.getUserId(), "M003 Event B", "Desc", "Tech", s.plusDays(1), s.plusDays(1).plusHours(2), s, 20);
        ev2.setLocationIds(List.of(8L));
        ev2.setEventStatus(EventStatus.PUBLISHED);
        em.createEvent(ev2);
        createdEventIds.add(ev2.getEventId());

        TicketType t1 = tm.createTicketType(new TicketType(ev1.getEventId(), "VIP Pass", "VIP", BigDecimal.ZERO, 5));
        TicketType t2 = tm.createTicketType(new TicketType(ev2.getEventId(), "Judge Pass", "Judge", BigDecimal.ZERO, 5));

        Guest saved = gm.addGuest(ev1.getEventId(), "Dr. Leul Wondimu", "leul_m003@example.com",
                "+251912345678", "SIT Alumni", "Keynote Speaker", GuestType.SPEAKER, t1.getTicketTypeId());
        assertEquals("Keynote Speaker", saved.getPosition());
        assertEquals(t1.getTicketTypeId(), saved.getTicketTypeId());
        assertEquals("VIP Pass", saved.getTicketTypeName());

        // Cross-event ticket rejected at service layer AND composite FK blocks raw SQL bypass
        assertThrows(IllegalArgumentException.class, () -> gm.addGuest(
                ev1.getEventId(), "Eng. Saba", "saba_m003@example.com", null, "Org",
                "Software Engineer", GuestType.VIP, t2.getTicketTypeId()));

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement rawFkCheck = conn.prepareStatement(
                     "INSERT INTO guests (event_id, ticket_type_id, full_name, guest_type, invited_by) VALUES (?, ?, 'Raw Bypass', 'VIP', ?)")) {
            rawFkCheck.setLong(1, ev1.getEventId());
            rawFkCheck.setLong(2, t2.getTicketTypeId());
            rawFkCheck.setLong(3, admin.getUserId());
            assertThrows(SQLException.class, rawFkCheck::executeUpdate);
        }
    }

    private void exec(Connection conn, String sql, long id) throws Exception {
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setLong(1, id);
            stmt.executeUpdate();
        }
    }
}
