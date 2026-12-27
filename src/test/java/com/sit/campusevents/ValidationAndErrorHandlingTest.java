package com.sit.campusevents;

import com.sit.campusevents.config.DatabaseConnection;
import com.sit.campusevents.dao.EventDAO;
import com.sit.campusevents.dao.EventDAO.EventDetails;
import com.sit.campusevents.dao.GuestDAO;
import com.sit.campusevents.dao.TicketTypeDAO;
import com.sit.campusevents.dao.UserDAO;
import com.sit.campusevents.models.AttendanceStatus;
import com.sit.campusevents.models.Event;
import com.sit.campusevents.models.EventStatus;
import com.sit.campusevents.models.Guest;
import com.sit.campusevents.models.Guest.GuestType;
import com.sit.campusevents.models.Person;
import com.sit.campusevents.models.Registration;
import com.sit.campusevents.models.Student;
import com.sit.campusevents.models.TicketType;
import com.sit.campusevents.services.AttendanceManager;
import com.sit.campusevents.services.AuthService;
import com.sit.campusevents.services.EventManager;
import com.sit.campusevents.services.EventOrganizerService;
import com.sit.campusevents.services.GuestManager;
import com.sit.campusevents.services.RegistrationManager;
import com.sit.campusevents.services.SessionManager;
import com.sit.campusevents.services.TicketTypeManager;
import com.sit.campusevents.services.UserManager;
import com.sit.campusevents.utils.ErrorHandler;
import com.sit.campusevents.utils.ValidationUtil;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.SQLNonTransientConnectionException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ValidationAndErrorHandlingTest {

    private final List<Long> createdUserIds = new ArrayList<>();
    private final List<Long> createdEventIds = new ArrayList<>();

    @AfterEach
    void cleanup() throws Exception {
        SessionManager.clearSession();
        try (Connection conn = DatabaseConnection.getConnection()) {
            for (Long eid : createdEventIds) {
                exec(conn, "DELETE a FROM attendance a INNER JOIN registrations r ON r.registration_id = a.registration_id WHERE r.event_id = ?", eid);
                exec(conn, "DELETE FROM registrations WHERE event_id = ?", eid);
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
    void validatesNamesAcrossStrictAndServiceRules() {
        assertEquals("Halid", ValidationUtil.validateStrictPersonName("Halid", "First name"));
        assertEquals("Halid Hussen", ValidationUtil.validateStrictPersonName("  Halid   Hussen  ", "Full name"));
        assertEquals("Abdi-Rahman", ValidationUtil.validateStrictPersonName("Abdi-Rahman", "Full name"));
        assertEquals("O'Connor", ValidationUtil.validateStrictPersonName("O'Connor", "Last name"));
        assertEquals("José García", ValidationUtil.validateStrictPersonName("José García", "Full name"));
        assertEquals("አበበ በቀለ", ValidationUtil.validateStrictPersonName("አበበ በቀለ", "Full name"));
        assertEquals("Dr. Leul Wondimu", ValidationUtil.validateGuestName("Dr. Leul Wondimu", "Guest name"));

        assertThrows(IllegalArgumentException.class, () -> ValidationUtil.validateStrictPersonName("", "First name"));
        assertThrows(IllegalArgumentException.class, () -> ValidationUtil.validatePersonName("123456", "First name"));
        assertThrows(IllegalArgumentException.class, () -> ValidationUtil.validatePersonName("WL1", "Full name"));
        assertThrows(IllegalArgumentException.class, () -> ValidationUtil.validatePersonName("Halid123", "Full name"));
        assertThrows(IllegalArgumentException.class, () -> ValidationUtil.validatePersonName("@@@@", "First name"));
        assertThrows(IllegalArgumentException.class, () -> ValidationUtil.validateGuestName("Dr. Abebe 2", "Guest name"));
        assertThrows(IllegalArgumentException.class, () -> ValidationUtil.validateGuestName("123456", "Guest name"));

        // Service-layer consistency: digits rejected across AuthService, UserManager, and RegistrationManager
        AuthService auth = new AuthService();
        assertThrows(IllegalArgumentException.class, () -> auth.registerUser("WL1", "wl_bad@example.com", "pass1234"));
        assertThrows(IllegalArgumentException.class, () -> auth.registerUser("First1", "Last", "bad2@example.com", "pass1234"));
        assertThrows(IllegalArgumentException.class, () -> auth.registerUser("First", "Last2", "bad3@example.com", "pass1234"));

        Person stu = new Student();
        stu.setUserId(1L);
        stu.setFullName("Aman Birhanu");
        SessionManager.setCurrentUser(stu);
        UserManager userManager = new UserManager();
        assertThrows(IllegalArgumentException.class, () -> userManager.updateProfile(1L, "Aman2", "Birhanu", "EE"));
        RegistrationManager regManager = new RegistrationManager();
        assertThrows(IllegalArgumentException.class, () -> regManager.registerAttendee(1L, 105L, 54L, "Student 1", "aman@example.com", null));
    }

    @Test
    void splitFirstAndLastNameRegistrationSyncsAndLoadsExistingUsers() throws Exception {
        AuthService auth = new AuthService();
        UserManager userManager = new UserManager();
        UserDAO userDAO = new UserDAO();

        String email = "split_" + System.currentTimeMillis() + "@example.com";
        Student created = auth.registerUser("Abdi-Rahman", "O’Connor", email, "pass1234");
        createdUserIds.add(created.getUserId());

        assertEquals("Abdi-Rahman", created.getFirstName());
        assertEquals("O’Connor", created.getLastName());
        assertEquals("Abdi-Rahman O’Connor", created.getFullName());

        Person loaded = userDAO.findById(created.getUserId());
        assertNotNull(loaded);
        assertEquals("Abdi-Rahman O’Connor", loaded.getFullName());
        assertEquals("Abdi-Rahman", loaded.getFirstName());

        SessionManager.setCurrentUser(loaded);
        assertTrue(userManager.updateProfile(loaded.getUserId(), "José", "García", "Software Engineering"));
        Person updated = userDAO.findById(loaded.getUserId());
        assertEquals("José", updated.getFirstName());
        assertEquals("García", updated.getLastName());
        assertEquals("José García", updated.getFullName());

        // Existing accounts (#1 Aman Birhanu, #2 Admin) continue loading cleanly
        Person existingUser = userDAO.findById(1L);
        Person existingAdmin = userDAO.findById(2L);
        assertNotNull(existingUser);
        assertNotNull(existingAdmin);
        assertEquals("Aman Birhanu", existingUser.getFullName());
        assertEquals("Admin", existingAdmin.getFullName());
    }

    @Test
    void guestPositionAndEventSpecificTicketAssignmentEnforcesIsolation() throws Exception {
        Person admin = new UserDAO().findById(2L);
        assertNotNull(admin);
        SessionManager.setCurrentUser(admin);

        // In-memory doubles verifying Guest position, ticket assignment, cross-event ticket block, and organizer access
        Event evA = new Event();
        evA.setEventId(10L);
        evA.setOrganizerId(2L);
        evA.setTitle("Event A");
        Event evB = new Event();
        evB.setEventId(20L);
        evB.setOrganizerId(2L);
        evB.setTitle("Event B");

        TicketType vipTicketA = new TicketType(501L, 10L, "VIP Pass", "VIP", BigDecimal.ZERO, 10, LocalDateTime.now());
        TicketType judgeTicketB = new TicketType(502L, 20L, "Judge Pass", "Judge", BigDecimal.ZERO, 5, LocalDateTime.now());

        EventDAO fakeEvDao = new EventDAO() {
            @Override
            public Event getEventById(long eventId) {
                return eventId == 10L ? evA : (eventId == 20L ? evB : null);
            }
        };
        TicketTypeDAO fakeTickDao = new TicketTypeDAO() {
            @Override
            public TicketType getTicketTypeById(long ticketTypeId) {
                return ticketTypeId == 501L ? vipTicketA : (ticketTypeId == 502L ? judgeTicketB : null);
            }
        };
        java.util.Map<Long, Guest> store = new java.util.LinkedHashMap<>();
        long[] nextId = {1L};
        GuestDAO fakeGuestDao = new GuestDAO() {
            @Override
            public Guest addGuest(Guest g) throws SQLException {
                long id = nextId[0]++;
                g.setGuestId(id);
                g.setEventTitle(g.getEventId() == 10L ? "Event A" : "Event B");
                if (g.getTicketTypeId() != null) {
                    TicketType t = fakeTickDao.getTicketTypeById(g.getTicketTypeId());
                    g.setTicketTypeName(t != null ? t.getTicketName() : null);
                }
                store.put(id, g);
                return g;
            }

            @Override
            public Guest getGuestById(long guestId) {
                return store.get(guestId);
            }

            @Override
            public Guest updateGuest(Guest g) throws SQLException {
                if (g.getTicketTypeId() != null) {
                    TicketType t = fakeTickDao.getTicketTypeById(g.getTicketTypeId());
                    g.setTicketTypeName(t != null ? t.getTicketName() : null);
                } else {
                    g.setTicketTypeName(null);
                }
                store.put(g.getGuestId(), g);
                return g;
            }
        };

        EventOrganizerService fakeOrgService = new EventOrganizerService() {
            @Override
            public Person requireEventAccess(long eventId) {
                Person cur = SessionManager.requireLoggedIn();
                if (cur.getUserId() == 2L) return cur;
                if (cur.getUserId() == 999L && eventId == 10L) return cur;
                throw new SecurityException("Access denied to event #" + eventId);
            }
        };

        GuestManager gm = new GuestManager(fakeGuestDao, fakeEvDao, fakeTickDao, fakeOrgService);

        // Save guest with Position + valid Event A VIP Pass
        Guest g1 = gm.addGuest(10L, "Dr. Leul Wondimu", "leul@example.com", "+251911000111",
                "SIT Alumni Network", "Guest Speaker", GuestType.VIP, 501L);
        assertEquals("Guest Speaker", g1.getPosition());
        assertEquals(501L, g1.getTicketTypeId());
        assertEquals("VIP Pass", g1.getTicketTypeName());

        // Cross-event ticket mismatch (Event B ticket on Event A guest) MUST fail
        assertThrows(IllegalArgumentException.class, () -> gm.addGuest(
                10L, "Eng. Saba Girma", "saba@example.com", null, "CodeWorks",
                "Software Engineer", GuestType.SPEAKER, 502L));

        // Update position and clear/change ticket assignment
        Guest updated = gm.updateGuest(g1.getGuestId(), 10L, "Dr. Leul Wondimu", "leul@example.com",
                "+251911000111", "SIT Alumni Network", "Keynote Professor", GuestType.SPEAKER,
                501L, g1.getInvitationStatus(), g1.getAttendanceStatus());
        assertEquals("Keynote Professor", updated.getPosition());

        // Organizer for Event A (user 999) can view Event A guest, blocked from Event B
        Student orgA = new Student();
        orgA.setUserId(999L);
        orgA.setFullName("Organizer A");
        SessionManager.setCurrentUser(orgA);
        assertEquals("Dr. Leul Wondimu", gm.getGuestById(g1.getGuestId()).getFullName());
        assertThrows(SecurityException.class, () -> gm.addGuest(
                20L, "Mr. Yared Assefa", "yared@example.com", null, "Lab", "Judge", GuestType.OFFICIAL, 502L));
    }

    @Test
    void validatesEmailsAndDuplicateRegistrationHandling() throws Exception {
        assertEquals("halid@example.com", ValidationUtil.validateEmail(" Halid@Example.COM ", "Email", true));
        assertNull(ValidationUtil.validateEmail("  ", "Email", false));

        assertThrows(IllegalArgumentException.class, () -> ValidationUtil.validateEmail("", "Email", true));
        assertThrows(IllegalArgumentException.class, () -> ValidationUtil.validateEmail("halid", "Email", true));
        assertThrows(IllegalArgumentException.class, () -> ValidationUtil.validateEmail("halid@", "Email", true));
        assertThrows(IllegalArgumentException.class, () -> ValidationUtil.validateEmail("@gmail.com", "Email", true));
        assertThrows(IllegalArgumentException.class, () -> ValidationUtil.validateEmail("halid@gmail", "Email", true));

        AuthService auth = new AuthService();
        String uniqueEmail = "val_" + System.currentTimeMillis() + "@example.com";
        Student s = auth.registerUser("Hana O'Connor", uniqueEmail, "pass1234");
        createdUserIds.add(s.getUserId());

        assertThrows(IllegalArgumentException.class, () -> auth.registerUser("123456", "x@example.com", "pass1234"));
        IllegalArgumentException dupEx = assertThrows(IllegalArgumentException.class,
                () -> auth.registerUser("Selamawit", uniqueEmail, "pass1234"));
        assertTrue(dupEx.getMessage().toLowerCase().contains("already exists"));
    }

    @Test
    void validatesEthiopianAndInternationalPhoneNumbers() {
        assertEquals("0912345678", ValidationUtil.validateAndNormalizePhone("0912345678", "Phone", true));
        assertEquals("+251912345678", ValidationUtil.validateAndNormalizePhone("+251 91 234 5678", "Phone", true));
        assertEquals("+14155552671", ValidationUtil.validateAndNormalizePhone("+1 (415) 555-2671", "Phone", true));
        assertNull(ValidationUtil.validateAndNormalizePhone("   ", "Phone", false));

        assertThrows(IllegalArgumentException.class, () -> ValidationUtil.validateAndNormalizePhone("", "Phone", true));
        assertThrows(IllegalArgumentException.class, () -> ValidationUtil.validateAndNormalizePhone("0912abc678", "Phone", true));
        assertThrows(IllegalArgumentException.class, () -> ValidationUtil.validateAndNormalizePhone("12345", "Phone", true));
        assertThrows(IllegalArgumentException.class, () -> ValidationUtil.validateAndNormalizePhone("1234567890123456", "Phone", true));
        assertThrows(IllegalArgumentException.class, () -> ValidationUtil.validateAndNormalizePhone("+251#91234567", "Phone", true));
    }

    @Test
    void validatesNumericCapacityAndMoneyFields() {
        assertEquals(150, ValidationUtil.parsePositiveInt(" 150 ", "Capacity", 100000));
        assertThrows(IllegalArgumentException.class, () -> ValidationUtil.parsePositiveInt("abc", "Capacity", 100000));
        assertThrows(IllegalArgumentException.class, () -> ValidationUtil.parsePositiveInt("0", "Capacity", 100000));
        assertThrows(IllegalArgumentException.class, () -> ValidationUtil.parsePositiveInt("-25", "Capacity", 100000));
        assertThrows(IllegalArgumentException.class, () -> ValidationUtil.parsePositiveInt("", "Capacity", 100000));

        assertEquals(new BigDecimal("0.00"), ValidationUtil.parseNonNegativeMoney("0.00", "Price"));
        assertEquals(new BigDecimal("0"), ValidationUtil.parseNonNegativeMoney("0", "Price"));
        assertEquals(new BigDecimal("150.50"), ValidationUtil.parseNonNegativeMoney("150.50", "Price"));
        assertThrows(IllegalArgumentException.class, () -> ValidationUtil.parseNonNegativeMoney("-5.00", "Price"));
        assertThrows(IllegalArgumentException.class, () -> ValidationUtil.parseNonNegativeMoney("free", "Price"));
        assertThrows(IllegalArgumentException.class, () -> ValidationUtil.parseNonNegativeMoney("10.123", "Price"));
    }

    @Test
    void translatesSqlExceptionsWithoutLeakingRawSql() {
        String connMsg = ErrorHandler.toUserMessage(
                new SQLNonTransientConnectionException("Communications link failure SELECT * FROM users"),
                "Sign in");
        assertFalse(connMsg.toUpperCase().contains("SELECT *"));
        assertTrue(connMsg.toLowerCase().contains("database server"));

        String dupRegMsg = ErrorHandler.toUserMessage(
                new SQLException("Duplicate entry 'x' for key 'registrations.uq_user_event'", "23000", 1062),
                "Registration");
        assertFalse(dupRegMsg.contains("23000"));
        assertTrue(dupRegMsg.toLowerCase().contains("already"));
    }

    @Test
    void loadsFullEventDetailsAndEnforcesValidationAcrossWorkflows() throws Exception {
        Person admin = new UserDAO().findById(2L);
        assertNotNull(admin);
        SessionManager.setCurrentUser(admin);

        EventManager eventManager = new EventManager();
        TicketTypeManager ticketManager = new TicketTypeManager();
        RegistrationManager regManager = new RegistrationManager();
        GuestManager guestManager = new GuestManager();
        AttendanceManager attManager = new AttendanceManager();

        // Missing category rejected
        LocalDateTime start = LocalDateTime.now().plusDays(40).withHour(10).withMinute(0);
        Event missingCat = new Event(admin.getUserId(), "No Category", "Desc", "  ",
                start, start.plusHours(2), start.minusHours(1), 20);
        missingCat.setLocationIds(List.of(8L));
        assertThrows(IllegalArgumentException.class, () -> eventManager.createEvent(missingCat));

        // Past published event creation rejected cleanly
        LocalDateTime pastStart = LocalDateTime.now().minusDays(5);
        Event pastPub = new Event(admin.getUserId(), "Past Published", "Desc", "Tech",
                pastStart, pastStart.plusHours(2), pastStart.minusHours(1), 20);
        pastPub.setLocationIds(List.of(8L));
        pastPub.setEventStatus(EventStatus.PUBLISHED);
        assertThrows(IllegalArgumentException.class, () -> eventManager.createEvent(pastPub));

        // Create valid event + ticket + guest + registration and inspect full EventDetails
        Event valid = new Event(admin.getUserId(), "Validation Smoke Event", "Full details check", "Academic",
                start, start.plusHours(3), start.minusHours(2), 50);
        valid.setLocationIds(List.of(8L));
        valid.setEventStatus(EventStatus.DRAFT);
        eventManager.createEvent(valid);
        createdEventIds.add(valid.getEventId());

        TicketType ticket = ticketManager.createTicketType(
                new TicketType(valid.getEventId(), "Student Pass", "Entry", BigDecimal.ZERO, 20));
        valid.setEventStatus(EventStatus.PUBLISHED);
        eventManager.updateEvent(valid);

        // Guest validation rejects numeric-only name and bad phone
        assertThrows(IllegalArgumentException.class,
                () -> guestManager.addGuest(valid.getEventId(), "123456", "g@example.com", "0911111111", "SIT", GuestType.VIP));
        assertThrows(IllegalArgumentException.class,
                () -> guestManager.addGuest(valid.getEventId(), "Dr. Abebe", "g@example.com", "abc-phone", "SIT", GuestType.VIP));

        AuthService auth = new AuthService();
        Student stu = auth.registerUser("Abdi-Rahman", "abdi_" + System.currentTimeMillis() + "@example.com", "pass1234");
        createdUserIds.add(stu.getUserId());

        // Student cannot access admin event details
        SessionManager.setCurrentUser(stu);
        assertThrows(SecurityException.class, () -> eventManager.getEventDetails(valid.getEventId()));

        // Invalid phone rejected during registration
        assertThrows(IllegalArgumentException.class,
                () -> regManager.registerStudent(stu, valid.getEventId(), ticket.getTicketTypeId(), "bad-phone"));

        Registration reg = regManager.registerStudent(stu, valid.getEventId(), ticket.getTicketTypeId(), "+251 91 234 5678");
        assertEquals("+251912345678", reg.getAttendeePhone());

        // Cancel registration -> attendance must be rejected
        regManager.cancelRegistration(reg.getRegistrationId());
        SessionManager.setCurrentUser(admin);
        assertThrows(IllegalStateException.class,
                () -> attManager.markAttendance(reg.getRegistrationId(), AttendanceStatus.PRESENT, admin.getUserId()));

        // Full EventDetails loads venue building/parent/room, ticket breakdown, registration totals, and organizer
        EventDetails details = eventManager.getEventDetails(valid.getEventId());
        assertNotNull(details);
        assertEquals("Validation Smoke Event", details.event().getTitle());
        assertFalse(details.locations().isEmpty());
        assertEquals("Lecture Hall Building", details.locations().get(0).buildingName());
        assertEquals(1, details.ticketTypes().size());
        assertEquals(1, details.registrationSummary().totalRegistrations());
        assertEquals(0, details.registrationSummary().confirmedRegistrations());
        assertEquals(1, details.registrationSummary().cancelledRegistrations());
        assertFalse(details.organizers().isEmpty());
    }

    private void exec(Connection conn, String sql, long id) throws Exception {
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setLong(1, id);
            stmt.executeUpdate();
        }
    }
}
