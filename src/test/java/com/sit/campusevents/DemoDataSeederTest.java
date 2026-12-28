package com.sit.campusevents;

import com.sit.campusevents.config.DatabaseConnection;
import com.sit.campusevents.dao.CampusLocationDAO;
import com.sit.campusevents.dao.DashboardDAO;
import com.sit.campusevents.dao.EventDAO;
import com.sit.campusevents.dao.EventOrganizerDAO;
import com.sit.campusevents.dao.EventRequestDAO;
import com.sit.campusevents.dao.ReportDAO;
import com.sit.campusevents.dao.TicketTypeDAO;
import com.sit.campusevents.dao.UserDAO;
import com.sit.campusevents.models.AttendanceStatus;
import com.sit.campusevents.models.CampusLocation;
import com.sit.campusevents.models.DeclineReason;
import com.sit.campusevents.models.Event;
import com.sit.campusevents.models.EventRequest;
import com.sit.campusevents.models.EventStatus;
import com.sit.campusevents.models.Guest;
import com.sit.campusevents.models.Guest.GuestAttendanceStatus;
import com.sit.campusevents.models.Guest.GuestType;
import com.sit.campusevents.models.Guest.InvitationStatus;
import com.sit.campusevents.models.HistoryActionType;
import com.sit.campusevents.models.Person;
import com.sit.campusevents.models.Registration;
import com.sit.campusevents.models.RegistrationStatus;
import com.sit.campusevents.models.RequestStatus;
import com.sit.campusevents.models.TicketType;
import com.sit.campusevents.models.UserRole;
import com.sit.campusevents.services.AuthService;
import com.sit.campusevents.services.EventManager;
import com.sit.campusevents.services.EventOrganizerService;
import com.sit.campusevents.services.GuestManager;
import com.sit.campusevents.services.RegistrationManager;
import com.sit.campusevents.services.SessionManager;
import com.sit.campusevents.services.TicketTypeManager;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Idempotent one-year demonstration data seeder for CERS.
 *
 * Only mutates the database when explicitly invoked with:
 *   mvn -Dtest=DemoDataSeederTest -Dcers.demo.seed=true test
 */
public class DemoDataSeederTest {

    private static final String SEED_PROPERTY = "cers.demo.seed";
    private static final String DEMO_PASSWORD = "123456";
    private static final String ADMIN_EMAIL = "bijisterbosch@gmail.com";

    private record DemoUserSpec(String code, String firstName, String lastName, String email, String department, LocalDateTime createdAt) {
        String fullName() {
            return firstName + " " + lastName;
        }
    }

    private record TicketSpec(String name, String priceEtb, int capacity) {}

    private record EventSpec(
            String code,
            String title,
            LocalDateTime start,
            LocalDateTime end,
            String category,
            long locationId,
            int capacity,
            String ownerUserCode,
            EventStatus finalStatus,
            String requestCode,
            LocalDateTime submittedAt,
            LocalDateTime reviewedAt,
            String description,
            List<TicketSpec> tickets
    ) {}

    private record NonApprovedRequestSpec(
            String code,
            String requesterCode,
            String title,
            LocalDateTime submittedAt,
            LocalDateTime proposedStart,
            LocalDateTime reviewedAt,
            long locationId,
            int expectedParticipants,
            String category,
            String description,
            RequestStatus status,
            String declineReasonCode,
            String customDeclineReason,
            String reviewComments
    ) {}

    private record GuestSpec(
            String code,
            String eventCode,
            String fullName,
            String position,
            String organization,
            GuestType guestType,
            boolean historicalCompleted,
            GuestAttendanceStatus historicalAttendance
    ) {
        String email() {
            String slug = fullName.toLowerCase()
                    .replace("dr.", "")
                    .replace("eng.", "")
                    .replace("mr.", "")
                    .replace("ms.", "")
                    .trim()
                    .replaceAll("[^a-z]+", ".");
            slug = slug.replaceAll("^\\.|\\.$", "");
            return slug + "@example.com";
        }
    }

    @Test
    void seedDemoDataWhenExplicitlyEnabledAndVerifySafety() throws Exception {
        try (Connection conn = DatabaseConnection.getConnection()) {
            String url = conn.getMetaData().getURL();
            assertTrue(url.contains("localhost") || url.contains("127.0.0.1"),
                    "Refusing non-local database: " + url);
            assertTrue(url.contains("/campus_event_registration"),
                    "Expected campus_event_registration DB: " + url);
        }

        if (!"true".equalsIgnoreCase(System.getProperty(SEED_PROPERTY))) {
            // Read-only guard passes cleanly during normal `mvn clean test` without mutating DB
            return;
        }

        executeIdempotentSeed();
    }

    private void executeIdempotentSeed() throws Exception {
        UserDAO userDAO = new UserDAO();
        EventDAO eventDAO = new EventDAO();
        TicketTypeDAO ticketTypeDAO = new TicketTypeDAO();
        EventRequestDAO requestDAO = new EventRequestDAO();
        EventOrganizerDAO organizerDAO = new EventOrganizerDAO();
        CampusLocationDAO locationDAO = new CampusLocationDAO();

        AuthService authService = new AuthService();
        EventManager eventManager = new EventManager();
        TicketTypeManager ticketManager = new TicketTypeManager();
        RegistrationManager registrationManager = new RegistrationManager();
        GuestManager guestManager = new GuestManager();

        Person admin = userDAO.findByEmailIncludingStatus(ADMIN_EMAIL);
        assertNotNull(admin, "Existing Super Admin account not found: " + ADMIN_EMAIL);
        assertEquals(UserRole.ADMIN, admin.getRole());

        // Verify all target location IDs exist and are active
        Map<Long, CampusLocation> locations = new HashMap<>();
        for (CampusLocation loc : locationDAO.getAllActiveLocations()) {
            locations.put(loc.getLocationId(), loc);
        }
        assertFalse(locations.isEmpty(), "No active campus locations seeded.");

        try {
            // 1. Create/reuse 25 demo users U01..U25 and write local credentials file
            List<DemoUserSpec> userSpecs = buildUserSpecs();
            Map<String, Person> usersByCode = seedUsers(userSpecs, userDAO, authService);
            writeCredentialFile(userSpecs);

            // Verify all 25 users can authenticate cleanly
            for (DemoUserSpec u : userSpecs) {
                Person logged = authService.loginUser(u.email(), DEMO_PASSWORD);
                assertNotNull(logged, "Authentication failed for " + u.email());
                assertEquals(UserRole.USER, logged.getRole());
            }
            SessionManager.clearSession();

            // 2. Seed/reuse all 20 events E01..E20 + Approved Requests R01..R08 + Organizer assignments + Ticket Types
            List<EventSpec> eventSpecs = buildEventSpecs();
            Map<String, Event> eventsByCode = new LinkedHashMap<>();
            Map<String, List<TicketType>> ticketsByEventCode = new LinkedHashMap<>();
            Map<String, Long> approvedRequestIdsByCode = new LinkedHashMap<>();

            for (EventSpec spec : eventSpecs) {
                assertTrue(locations.containsKey(spec.locationId()),
                        "Invalid location_id " + spec.locationId() + " for " + spec.code());
                int ticketSum = spec.tickets().stream().mapToInt(TicketSpec::capacity).sum();

                Event existing = findEventByTitleAndDate(eventDAO, spec.title(), spec.start().toLocalDate());
                Event event;
                if (existing != null) {
                    event = existing;
                    // Reuse existing E14..E20 from previous seed without duplicating
                    if ("E14".equals(spec.code())) {
                        Person orgUser = usersByCode.get(spec.ownerUserCode());
                        SessionManager.setCurrentUser(admin);
                        long reqId = ensureApprovedRequestForExistingEvent(
                                spec, orgUser, admin, event, locations.get(spec.locationId()), requestDAO, organizerDAO);
                        approvedRequestIdsByCode.put(spec.requestCode(), reqId);
                    } else if ("E20".equals(spec.code()) && event.getEventStatus() != EventStatus.DRAFT) {
                        SessionManager.setCurrentUser(admin);
                        eventManager.changeEventStatus(event.getEventId(), EventStatus.DRAFT);
                        event = eventDAO.getEventById(event.getEventId());
                    }
                } else {
                    assertEquals(spec.capacity(), ticketSum,
                            "Ticket sum mismatch for " + spec.code());
                    if (spec.requestCode() != null) {
                        Person requester = usersByCode.get(spec.ownerUserCode());
                        SessionManager.setCurrentUser(requester);
                        EventRequest req = findRequestByRequesterTitleDate(
                                requester.getUserId(), spec.title(), spec.submittedAt().toLocalDate());
                        if (req == null) {
                            req = buildEventRequestObject(spec, requester, locations.get(spec.locationId()));
                            req = requestDAO.submitRequest(req, requester.getUserId());
                        }
                        SessionManager.setCurrentUser(admin);
                        if (req.getRequestStatus() == RequestStatus.PENDING) {
                            req = requestDAO.approveRequestTransactional(
                                    req.getRequestId(),
                                    admin.getUserId(),
                                    "Approved for SIT 2026 event calendar."
                            );
                        }
                        approvedRequestIdsByCode.put(spec.requestCode(), req.getRequestId());
                        event = eventDAO.getEventById(req.getResultingEventId());

                        backdateRequestAndHistory(
                                req.getRequestId(),
                                event.getEventId(),
                                requester.getUserId(),
                                spec.submittedAt(),
                                spec.reviewedAt(),
                                spec.start().minusDays(1)
                        );
                    } else {
                        SessionManager.setCurrentUser(admin);
                        event = new Event(
                                admin.getUserId(),
                                spec.title(),
                                spec.description(),
                                spec.category(),
                                spec.start(),
                                spec.end(),
                                spec.start().minusDays(1),
                                spec.capacity()
                        );
                        event.setLocationIds(List.of(spec.locationId()));
                        event.setEventStatus(EventStatus.DRAFT);
                        eventManager.createEvent(event);
                    }

                    // Ensure exact description & registration deadline
                    backdateEventCreated(event.getEventId(),
                            spec.submittedAt() != null ? spec.submittedAt() : spec.start().minusDays(21),
                            spec.start().minusDays(1));
                    event = eventDAO.getEventById(event.getEventId());

                    // Create ticket types using TicketTypeManager while DRAFT
                    SessionManager.setCurrentUser(admin);
                    for (TicketSpec ts : spec.tickets()) {
                        if (!ticketExists(ticketTypeDAO, event.getEventId(), ts.name())) {
                            ticketManager.createTicketType(new TicketType(
                                    event.getEventId(),
                                    ts.name(),
                                    spec.title() + " — " + ts.name(),
                                    new BigDecimal(ts.priceEtb()),
                                    ts.capacity()
                            ));
                        }
                    }

                    // Transition status cleanly to COMPLETED / CANCELLED / PUBLISHED
                    setHistoricalEventStatus(event.getEventId(), spec.finalStatus(), spec.end());
                    event = eventDAO.getEventById(event.getEventId());
                }

                eventsByCode.put(spec.code(), event);
                ticketsByEventCode.put(spec.code(), ticketTypeDAO.getTicketTypesByEvent(event.getEventId()));
            }

            // 3. Seed/reuse Non-Approved Event Requests (3 DECLINED, 3 PENDING, 3 REVISION_REQUESTED)
            Map<String, Long> declineReasonIds = loadDeclineReasonIdsByCode(requestDAO);
            Map<String, Long> otherRequestIds = new LinkedHashMap<>();
            for (NonApprovedRequestSpec rSpec : buildNonApprovedRequestSpecs()) {
                Person requester = usersByCode.get(rSpec.requesterCode());
                EventRequest existing = findRequestByRequesterTitleDate(
                        requester.getUserId(), rSpec.title(), rSpec.submittedAt().toLocalDate());
                long reqId;
                if (existing != null) {
                    reqId = existing.getRequestId();
                } else {
                    SessionManager.setCurrentUser(requester);
                    EventRequest req = new EventRequest();
                    req.setRequesterId(requester.getUserId());
                    req.setRequesterName(requester.getFullName());
                    req.setRequesterEmail(requester.getEmail());
                    req.setRequesterContact("+251-911-7000" + rSpec.requesterCode().substring(1));
                    req.setTitle(rSpec.title());
                    req.setCategory(rSpec.category());
                    req.setDescription(rSpec.description());
                    req.setObjectives("Promote student engagement and applied technical learning at SIT.");
                    req.setEventType(rSpec.category().split("/")[0].trim());
                    req.setTargetAudience("SIT Students");
                    req.setExpectedParticipants(rSpec.expectedParticipants());
                    req.setStartDateTime(rSpec.proposedStart());
                    req.setEndDateTime(rSpec.proposedStart().plusHours(4));
                    req.setLocationId(rSpec.locationId());
                    req.setRequiresTickets(true);
                    req.setRegistrationNeeded(true);
                    req.setRequestedCapacity(rSpec.expectedParticipants());

                    EventRequest created = requestDAO.submitRequest(req, requester.getUserId());
                    reqId = created.getRequestId();

                    if (rSpec.status() == RequestStatus.DECLINED) {
                        SessionManager.setCurrentUser(admin);
                        long reasonId = declineReasonIds.get(rSpec.declineReasonCode());
                        requestDAO.declineRequestTransactional(
                                reqId, admin.getUserId(), reasonId,
                                rSpec.customDeclineReason(), rSpec.reviewComments());
                    } else if (rSpec.status() == RequestStatus.REVISION_REQUESTED) {
                        SessionManager.setCurrentUser(admin);
                        requestDAO.requestRevisionTransactional(
                                reqId, admin.getUserId(), rSpec.reviewComments());
                    }

                    backdateNonApprovedRequestAndHistory(reqId, rSpec.submittedAt(), rSpec.reviewedAt());
                }
                otherRequestIds.put(rSpec.code(), reqId);
            }

            // 4. Registrations, Waiting Lists & Attendance
            seedRegistrationsAndAttendance(
                    eventSpecs, eventsByCode, ticketsByEventCode,
                    userSpecs, usersByCode, admin, registrationManager);

            // 5. Seed/reuse Special Guests G01..G20
            List<GuestSpec> guestSpecs = buildGuestSpecs();
            Map<String, Long> guestIds = seedGuests(guestSpecs, eventsByCode, admin, guestManager);

            // 6. Write local manifest
            writeManifest(usersByCode, eventsByCode, approvedRequestIdsByCode, otherRequestIds, guestIds);

            // 7. Run comprehensive post-seed integrity & report checks
            verifySeedIntegrity(admin, userDAO, eventDAO, organizerDAO, requestDAO, locations);

        } finally {
            SessionManager.clearSession();
        }
    }

    private Map<String, Person> seedUsers(
            List<DemoUserSpec> specs,
            UserDAO userDAO,
            AuthService authService
    ) throws SQLException {
        Map<String, Person> map = new LinkedHashMap<>();
        try (Connection conn = DatabaseConnection.getConnection()) {
            for (DemoUserSpec spec : specs) {
                Person p = userDAO.findByEmailIncludingStatus(spec.email());
                if (p == null) {
                    p = authService.registerUser(spec.fullName(), spec.email(), DEMO_PASSWORD);
                }
                try (PreparedStatement upd = conn.prepareStatement(
                        "UPDATE users SET department = ?, institutional_id = ?, created_at = ? WHERE user_id = ?")) {
                    upd.setString(1, spec.department());
                    upd.setString(2, "SIT-2026-" + spec.code());
                    upd.setTimestamp(3, Timestamp.valueOf(spec.createdAt()));
                    upd.setLong(4, p.getUserId());
                    upd.executeUpdate();
                }
                map.put(spec.code(), userDAO.findByEmailIncludingStatus(spec.email()));
            }
        }
        return map;
    }

    private long ensureApprovedRequestForExistingEvent(
            EventSpec spec,
            Person requester,
            Person admin,
            Event existingEvent,
            CampusLocation location,
            EventRequestDAO requestDAO,
            EventOrganizerDAO organizerDAO
    ) throws SQLException {
        EventRequest req = findRequestByRequesterTitleDate(
                requester.getUserId(), spec.title(), spec.submittedAt().toLocalDate());
        long reqId;
        if (req != null) {
            reqId = req.getRequestId();
        } else {
            try (Connection conn = DatabaseConnection.getConnection()) {
                conn.setAutoCommit(false);
                try {
                    String insReq = """
                            INSERT INTO event_requests (
                                requester_id, requester_name, requester_email, requester_contact,
                                title, category, description, objectives, event_type, target_audience,
                                expected_participants, start_datetime, end_datetime, location_id,
                                venue_type, requires_tickets, registration_needed, requested_capacity,
                                request_status, submitted_at, reviewed_at, reviewed_by,
                                review_comments, resulting_event_id
                            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 1, ?, 'APPROVED', ?, ?, ?, ?, ?)
                            """;
                    try (PreparedStatement stmt = conn.prepareStatement(insReq, PreparedStatement.RETURN_GENERATED_KEYS)) {
                        stmt.setLong(1, requester.getUserId());
                        stmt.setString(2, requester.getFullName());
                        stmt.setString(3, requester.getEmail());
                        stmt.setString(4, "+251-911-700008");
                        stmt.setString(5, spec.title());
                        stmt.setString(6, spec.category());
                        stmt.setString(7, spec.description());
                        stmt.setString(8, "Showcase campus innovation and collaborative student prototypes.");
                        stmt.setString(9, "Exhibition");
                        stmt.setString(10, "SIT Students & Visitors");
                        stmt.setInt(11, existingEvent.getCapacity());
                        stmt.setTimestamp(12, Timestamp.valueOf(existingEvent.getStartDateTime()));
                        stmt.setTimestamp(13, Timestamp.valueOf(existingEvent.getEndDateTime()));
                        stmt.setLong(14, existingEvent.getLocationIds().get(0));
                        stmt.setString(15, location.getLocationType());
                        stmt.setBoolean(16, true);
                        stmt.setInt(17, existingEvent.getCapacity());
                        stmt.setTimestamp(18, Timestamp.valueOf(spec.submittedAt()));
                        stmt.setTimestamp(19, Timestamp.valueOf(spec.reviewedAt()));
                        stmt.setLong(20, admin.getUserId());
                        stmt.setString(21, "Approved for January 2027 campus exhibition.");
                        stmt.setLong(22, existingEvent.getEventId());
                        stmt.executeUpdate();
                        try (ResultSet keys = stmt.getGeneratedKeys()) {
                            keys.next();
                            reqId = keys.getLong(1);
                        }
                    }

                    insertHistoryRow(conn, reqId, requester.getUserId(), HistoryActionType.SUBMITTED,
                            "Event creation request submitted.", spec.submittedAt());
                    insertHistoryRow(conn, reqId, admin.getUserId(), HistoryActionType.APPROVED,
                            "Approved and linked to event #" + existingEvent.getEventId() + ".", spec.reviewedAt());
                    insertHistoryRow(conn, reqId, admin.getUserId(), HistoryActionType.ORGANIZER_ASSIGNED,
                            "Assigned " + requester.getFullName() + " as event organizer.", spec.reviewedAt());

                    try (PreparedStatement updEv = conn.prepareStatement(
                            "UPDATE events SET organizer_id = ? WHERE event_id = ?")) {
                        updEv.setLong(1, requester.getUserId());
                        updEv.setLong(2, existingEvent.getEventId());
                        updEv.executeUpdate();
                    }
                    if (!organizerDAO.isActiveOrganizer(existingEvent.getEventId(), requester.getUserId())) {
                        organizerDAO.assignOrganizerInTransaction(
                                conn, existingEvent.getEventId(), requester.getUserId(), admin.getUserId(), false);
                    }
                    try (PreparedStatement updOrg = conn.prepareStatement(
                            "UPDATE event_organizers SET assigned_at = ? WHERE event_id = ? AND user_id = ? AND is_active = 1")) {
                        updOrg.setTimestamp(1, Timestamp.valueOf(spec.reviewedAt()));
                        updOrg.setLong(2, existingEvent.getEventId());
                        updOrg.setLong(3, requester.getUserId());
                        updOrg.executeUpdate();
                    }
                    conn.commit();
                } catch (SQLException | RuntimeException ex) {
                    conn.rollback();
                    throw ex;
                }
            }
        }
        return reqId;
    }

    private void insertHistoryRow(
            Connection conn,
            long requestId,
            long actorId,
            HistoryActionType actionType,
            String comments,
            LocalDateTime createdAt
    ) throws SQLException {
        String sql = "INSERT INTO event_request_history (request_id, actor_id, action_type, comments, created_at) VALUES (?, ?, ?, ?, ?)";
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setLong(1, requestId);
            stmt.setLong(2, actorId);
            stmt.setString(3, actionType.name());
            stmt.setString(4, comments);
            stmt.setTimestamp(5, Timestamp.valueOf(createdAt));
            stmt.executeUpdate();
        }
    }

    private void seedRegistrationsAndAttendance(
            List<EventSpec> eventSpecs,
            Map<String, Event> eventsByCode,
            Map<String, List<TicketType>> ticketsByEventCode,
            List<DemoUserSpec> userSpecs,
            Map<String, Person> usersByCode,
            Person admin,
            RegistrationManager registrationManager
    ) throws SQLException {
        try (Connection conn = DatabaseConnection.getConnection()) {
            conn.setAutoCommit(false);
            try {
                for (int eIdx = 0; eIdx < eventSpecs.size(); eIdx++) {
                    EventSpec spec = eventSpecs.get(eIdx);
                    Event event = eventsByCode.get(spec.code());
                    List<TicketType> tickets = ticketsByEventCode.get(spec.code()).stream()
                            .sorted(java.util.Comparator.comparingLong(TicketType::getTicketTypeId))
                            .toList();

                    if (spec.finalStatus() == EventStatus.DRAFT) {
                        // Keep E20 as draft with zero registrations & zero attendance
                        continue;
                    }

                    if (spec.finalStatus() == EventStatus.COMPLETED) {
                        // 15 CONFIRMED + 2 CANCELLED (+1 WAITLISTED for E03, E06, E08)
                        boolean hasWaitlist = "E03".equals(spec.code())
                                || "E06".equals(spec.code())
                                || "E08".equals(spec.code());
                        int startOffset = (eIdx * 5) % userSpecs.size();
                        List<Long> confirmedRegIds = new ArrayList<>();

                        for (int k = 0; k < 15; k++) {
                            DemoUserSpec uSpec = userSpecs.get((startOffset + k) % userSpecs.size());
                            Person user = usersByCode.get(uSpec.code());
                            TicketType ticket = chooseHistoricalTicket(spec.code(), tickets, k);

                            LocalDateTime regTime = spec.start().minusDays(10 - (k % 7)).withHour(9 + (k % 6)).withMinute(15);
                            long regId = ensureHistoricalRegistration(
                                    conn, event.getEventId(), user, ticket.getTicketTypeId(),
                                    RegistrationStatus.CONFIRMED, regTime, eIdx, k);
                            confirmedRegIds.add(regId);
                        }

                        for (int c = 0; c < 2; c++) {
                            DemoUserSpec uSpec = userSpecs.get((startOffset + 15 + c) % userSpecs.size());
                            Person user = usersByCode.get(uSpec.code());
                            TicketType ticket = tickets.get(Math.min(1, tickets.size() - 1));
                            LocalDateTime regTime = spec.start().minusDays(6 - c).withHour(14).withMinute(10);
                            ensureHistoricalRegistration(
                                    conn, event.getEventId(), user, ticket.getTicketTypeId(),
                                    RegistrationStatus.CANCELLED, regTime, eIdx, 15 + c);
                        }

                        if (hasWaitlist) {
                            // Ticket #0 is filled exactly to capacity (15/15 for E03 & E08, 12/12 for E06)
                            DemoUserSpec uSpec = userSpecs.get((startOffset + 17) % userSpecs.size());
                            Person user = usersByCode.get(uSpec.code());
                            TicketType fullTicket = tickets.get(0);
                            LocalDateTime waitTime = spec.start().minusDays(2).withHour(16).withMinute(45);
                            ensureHistoricalRegistration(
                                    conn, event.getEventId(), user, fullTicket.getTicketTypeId(),
                                    RegistrationStatus.WAITLISTED, waitTime, eIdx, 17);
                        }

                        // Attendance for the 15 CONFIRMED registrations:
                        // 11 on-time PRESENT, 2 late-arrival PRESENT, 2 ABSENT (null marked_at)
                        long recorderId = spec.requestCode() != null
                                ? usersByCode.get(spec.ownerUserCode()).getUserId()
                                : admin.getUserId();

                        for (int k = 0; k < confirmedRegIds.size(); k++) {
                            long regId = confirmedRegIds.get(k);
                            AttendanceStatus status;
                            LocalDateTime markedAt;
                            if (k < 11) {
                                status = AttendanceStatus.PRESENT;
                                markedAt = spec.start().minusMinutes(25).plusMinutes(k * 2L);
                            } else if (k < 13) {
                                status = AttendanceStatus.PRESENT; // Late check-in after scheduled start
                                markedAt = spec.start().plusMinutes(25L + (k - 11) * 15L);
                            } else {
                                status = AttendanceStatus.ABSENT;
                                markedAt = null;
                            }
                            ensureAttendanceRow(conn, regId, status, recorderId, markedAt);
                        }
                    } else if (spec.finalStatus() == EventStatus.CANCELLED) {
                        // 8 CANCELLED registrations on E12 and E13, zero attendance
                        int startOffset = (eIdx * 5) % userSpecs.size();
                        for (int k = 0; k < 8; k++) {
                            DemoUserSpec uSpec = userSpecs.get((startOffset + k) % userSpecs.size());
                            Person user = usersByCode.get(uSpec.code());
                            TicketType ticket = tickets.get(k < 6 ? 0 : 1);
                            LocalDateTime regTime = spec.start().minusDays(12 - k).withHour(11).withMinute(20);
                            ensureHistoricalRegistration(
                                    conn, event.getEventId(), user, ticket.getTicketTypeId(),
                                    RegistrationStatus.CANCELLED, regTime, eIdx, k);
                        }
                    } else if (spec.finalStatus() == EventStatus.PUBLISHED) {
                        // Commit E01..E13 batch before using RegistrationManager's own connections
                        conn.commit();
                        int startOffset = (eIdx * 4) % userSpecs.size();
                        int seededCount = 0;
                        int cursor = 0;
                        while (seededCount < 8 && cursor < userSpecs.size()) {
                            DemoUserSpec uSpec = userSpecs.get((startOffset + cursor) % userSpecs.size());
                            cursor++;
                            Person user = usersByCode.get(uSpec.code());
                            if (existingRegistrationId(conn, event.getEventId(), user.getUserId()) != null) {
                                seededCount++;
                                continue;
                            }
                            TicketType ticket = tickets.get(seededCount < 5 ? 0 : (seededCount < 7 ? 1 : 2));
                            SessionManager.setCurrentUser(user);
                            Registration reg = registrationManager.registerStudent(
                                    user,
                                    event.getEventId(),
                                    ticket.getTicketTypeId(),
                                    "+251-911-7100" + uSpec.code().substring(1)
                            );
                            assertEquals(RegistrationStatus.CONFIRMED, reg.getRegistrationStatus());
                            seededCount++;
                        }
                    }
                }
                conn.commit();
            } catch (SQLException | RuntimeException ex) {
                conn.rollback();
                throw ex;
            }
        }
    }

    private TicketType chooseHistoricalTicket(String eventCode, List<TicketType> tickets, int confirmedIndex) {
        if ("E03".equals(eventCode) || "E08".equals(eventCode)) {
            return tickets.get(0); // Fills ticket #0 cleanly to 15/15 capacity
        }
        if ("E06".equals(eventCode)) {
            return confirmedIndex < 12 ? tickets.get(0) : tickets.get(1); // Fills 12/12 + 3/18
        }
        if (confirmedIndex < 10) {
            return tickets.get(0);
        } else if (confirmedIndex < 14 || tickets.size() < 3) {
            return tickets.get(1);
        } else {
            return tickets.get(2);
        }
    }

    private long ensureHistoricalRegistration(
            Connection conn,
            long eventId,
            Person user,
            long ticketTypeId,
            RegistrationStatus status,
            LocalDateTime registeredAt,
            int eventIdx,
            int itemIdx
    ) throws SQLException {
        Long existingId = existingRegistrationId(conn, eventId, user.getUserId());
        if (existingId != null) {
            return existingId;
        }
        String phone = "+251-911-60" + String.format("%02d%02d", eventIdx + 1, itemIdx + 1);
        String ref = "SIT-" + eventId + "-"
                + UUID.nameUUIDFromBytes((eventId + ":" + user.getUserId()).getBytes(StandardCharsets.UTF_8))
                .toString().replace("-", "").substring(0, 8).toUpperCase();
        String sql = """
                INSERT INTO registrations (
                    user_id, event_id, ticket_type_id, registration_status,
                    registered_at, updated_at, attendee_name, attendee_email, attendee_phone, booking_reference
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        try (PreparedStatement stmt = conn.prepareStatement(sql, PreparedStatement.RETURN_GENERATED_KEYS)) {
            stmt.setLong(1, user.getUserId());
            stmt.setLong(2, eventId);
            stmt.setLong(3, ticketTypeId);
            stmt.setString(4, status.name());
            stmt.setTimestamp(5, Timestamp.valueOf(registeredAt));
            LocalDateTime updatedAt = status == RegistrationStatus.CANCELLED
                    ? registeredAt.plusHours(18)
                    : registeredAt;
            stmt.setTimestamp(6, Timestamp.valueOf(updatedAt));
            stmt.setString(7, user.getFullName());
            stmt.setString(8, user.getEmail());
            stmt.setString(9, phone);
            stmt.setString(10, ref);
            stmt.executeUpdate();
            try (ResultSet keys = stmt.getGeneratedKeys()) {
                keys.next();
                return keys.getLong(1);
            }
        }
    }

    private Long existingRegistrationId(Connection conn, long eventId, long userId) throws SQLException {
        try (PreparedStatement stmt = conn.prepareStatement(
                "SELECT registration_id FROM registrations WHERE event_id = ? AND user_id = ?")) {
            stmt.setLong(1, eventId);
            stmt.setLong(2, userId);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() ? rs.getLong(1) : null;
            }
        }
    }

    private void ensureAttendanceRow(
            Connection conn,
            long registrationId,
            AttendanceStatus status,
            long recordedBy,
            LocalDateTime markedAt
    ) throws SQLException {
        try (PreparedStatement check = conn.prepareStatement(
                "SELECT attendance_id FROM attendance WHERE registration_id = ?")) {
            check.setLong(1, registrationId);
            try (ResultSet rs = check.executeQuery()) {
                if (rs.next()) {
                    return;
                }
            }
        }
        String ins = "INSERT INTO attendance (registration_id, attendance_status, recorded_by, marked_at) VALUES (?, ?, ?, ?)";
        try (PreparedStatement stmt = conn.prepareStatement(ins)) {
            stmt.setLong(1, registrationId);
            stmt.setString(2, status.name());
            stmt.setLong(3, recordedBy);
            if (markedAt == null) {
                stmt.setNull(4, java.sql.Types.TIMESTAMP);
            } else {
                stmt.setTimestamp(4, Timestamp.valueOf(markedAt));
            }
            stmt.executeUpdate();
        }
    }

    private Map<String, Long> seedGuests(
            List<GuestSpec> guestSpecs,
            Map<String, Event> eventsByCode,
            Person admin,
            GuestManager guestManager
    ) throws SQLException {
        SessionManager.setCurrentUser(admin);
        Map<String, Long> guestIds = new LinkedHashMap<>();
        int index = 1;
        for (GuestSpec gs : guestSpecs) {
            Event event = eventsByCode.get(gs.eventCode());
            assertNotNull(event, "Missing event " + gs.eventCode() + " for guest " + gs.code());
            Guest existing = guestManager.searchGuests(event.getEventId(), gs.email()).stream()
                    .filter(g -> g.getEmail() != null && g.getEmail().equalsIgnoreCase(gs.email()))
                    .findFirst()
                    .orElse(null);

            Guest g = existing;
            if (g == null) {
                String phone = "+251-911-800" + String.format("%03d", index);
                g = guestManager.addGuest(
                        event.getEventId(),
                        gs.fullName(),
                        gs.email(),
                        phone,
                        gs.organization() + " (" + gs.position() + ")",
                        gs.guestType()
                );
                if (gs.historicalCompleted()) {
                    guestManager.updateInvitationStatus(g.getGuestId(), InvitationStatus.CONFIRMED);
                    guestManager.markGuestAttendance(g.getGuestId(), gs.historicalAttendance());
                } else {
                    guestManager.updateInvitationStatus(g.getGuestId(), InvitationStatus.CONFIRMED);
                }
            }
            guestIds.put(gs.code(), g.getGuestId());
            index++;
        }
        return guestIds;
    }

    private void verifySeedIntegrity(
            Person admin,
            UserDAO userDAO,
            EventDAO eventDAO,
            EventOrganizerDAO organizerDAO,
            EventRequestDAO requestDAO,
            Map<Long, CampusLocation> locations
    ) throws SQLException {
        SessionManager.setCurrentUser(admin);

        // Original event #2 preserved
        Event orig = eventDAO.getEventById(2L);
        assertNotNull(orig, "Original event #2 missing");
        assertEquals("AI Seminar", orig.getTitle());

        // Check DB counts & integrity invariants
        try (Connection conn = DatabaseConnection.getConnection()) {
            // Only 1 ADMIN in database
            assertEquals(1, countQuery(conn, "SELECT COUNT(*) FROM users WHERE role = 'ADMIN'"));
            // 25 demo @example.com user accounts
            assertEquals(25, countQuery(conn, "SELECT COUNT(*) FROM users WHERE email LIKE '%@example.com' AND role = 'USER'"));
            // All 20 specified events exist + 1 original (#2) = 21
            assertEquals(21, countQuery(conn, "SELECT COUNT(*) FROM events"));
            assertEquals(12, countQuery(conn, "SELECT COUNT(*) FROM events WHERE event_status = 'COMPLETED'"));
            assertEquals(2, countQuery(conn, "SELECT COUNT(*) FROM events WHERE event_status = 'CANCELLED'"));
            assertEquals(6, countQuery(conn, "SELECT COUNT(*) FROM events WHERE event_status = 'PUBLISHED'"));
            assertEquals(1, countQuery(conn, "SELECT COUNT(*) FROM events WHERE event_status = 'DRAFT'"));

            // Requests: 8 APPROVED, 3 DECLINED, 3 PENDING, 3 REVISION_REQUESTED
            EventRequestDAO.RequestCounts rc = requestDAO.getRequestCounts();
            assertEquals(17, rc.total());
            assertEquals(8, rc.approved());
            assertEquals(3, rc.declined());
            assertEquals(3, rc.pending());
            assertEquals(3, rc.revisionRequested());

            // 8 active organizer assignments
            assertEquals(8, countQuery(conn, "SELECT COUNT(*) FROM event_organizers WHERE is_active = 1"));
            assertEquals(0, countQuery(conn, "SELECT COUNT(*) FROM event_requests WHERE request_status IN ('DECLINED','PENDING','REVISION_REQUESTED') AND resulting_event_id IS NOT NULL"));
            assertEquals(0, countQuery(conn, "SELECT COUNT(*) FROM event_requests WHERE request_status = 'APPROVED' AND resulting_event_id IS NULL"));

            // Draft event E20 (111) must have zero registrations & zero attendance
            assertEquals(0, countQuery(conn, """
                    SELECT COUNT(*) FROM registrations r
                    INNER JOIN events e ON e.event_id = r.event_id
                    WHERE e.event_status = 'DRAFT'
                    """));

            // Every seeded/reused event (all except optional legacy #2) has ticket capacities summing to event.capacity
            assertEquals(0, countQuery(conn, """
                    SELECT COUNT(*) FROM events e
                    JOIN (SELECT event_id, SUM(ticket_capacity) AS total_cap FROM ticket_types GROUP BY event_id) t
                      ON t.event_id = e.event_id
                    WHERE e.event_id <> 2 AND t.total_cap <> e.capacity
                    """));

            // Ticket capacity sums & confirmed capacity constraints
            assertEquals(0, countQuery(conn, """
                    SELECT COUNT(*) FROM ticket_types t
                    LEFT JOIN registrations r ON r.ticket_type_id = t.ticket_type_id AND r.registration_status = 'CONFIRMED'
                    GROUP BY t.ticket_type_id, t.ticket_capacity
                    HAVING COUNT(r.registration_id) > t.ticket_capacity
                    """));

            // Attendance constraints: no attendance on CANCELLED or WAITLISTED or upcoming PUBLISHED/DRAFT
            assertEquals(165, countQuery(conn, "SELECT COUNT(*) FROM attendance"));
            assertEquals(143, countQuery(conn, "SELECT COUNT(*) FROM attendance WHERE attendance_status = 'PRESENT'"));
            assertEquals(22, countQuery(conn, "SELECT COUNT(*) FROM attendance WHERE attendance_status = 'ABSENT'"));
            assertEquals(0, countQuery(conn, """
                    SELECT COUNT(*) FROM attendance a
                    INNER JOIN registrations r ON r.registration_id = a.registration_id
                    INNER JOIN events e ON e.event_id = r.event_id
                    WHERE r.registration_status <> 'CONFIRMED' OR e.event_status <> 'COMPLETED'
                    """));
            assertEquals(0, countQuery(conn, """
                    SELECT COUNT(*) FROM guests g
                    INNER JOIN events e ON e.event_id = g.event_id
                    WHERE (e.event_status IN ('PUBLISHED','DRAFT') AND g.attendance_status <> 'NOT_MARKED')
                       OR e.event_status = 'CANCELLED'
                    """));
        }

        // Verify organizer isolation: U01 can access E03, blocked from E05; Admin accesses everything
        Person u01 = userDAO.findByEmailIncludingStatus("amanuel.bekele@example.com");
        Person u07 = userDAO.findByEmailIncludingStatus("abel.getachew@example.com");
        long e03Id = findEventByTitleAndDate(eventDAO, "Interdepartmental Programming Hackathon", LocalDate.of(2026, 3, 7)).getEventId();
        long e05Id = findEventByTitleAndDate(eventDAO, "National Technology and Innovation Exhibition", LocalDate.of(2026, 4, 18)).getEventId();

        EventOrganizerService orgService = new EventOrganizerService();
        SessionManager.setCurrentUser(u01);
        assertNotNull(orgService.requireEventAccess(e03Id));
        boolean blocked = false;
        try {
            orgService.requireEventAccess(e05Id);
        } catch (SecurityException expected) {
            blocked = true;
        }
        assertTrue(blocked, "U01 should not access E05 assigned to U07");
        assertEquals(1, orgService.getMyOrganizedEvents().size());
        assertNotNull(u07);

        // Verify dashboard & reports compute live data without error
        SessionManager.setCurrentUser(admin);
        DashboardDAO.DashboardStats globalStats = new DashboardDAO().getDashboardStats();
        assertEquals(21, globalStats.totalEvents());
        assertEquals(6, globalStats.publishedEvents());
        assertTrue(new EventManager().getPublishedEvents(null, null).size() >= 6);
        assertNotNull(new ReportDAO().getEventSummaryMetrics(admin.getUserId()));
    }

    private int countQuery(Connection conn, String sql) throws SQLException {
        try (PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {
            if (sql.toUpperCase().contains("HAVING")) {
                int rows = 0;
                while (rs.next()) rows++;
                return rows;
            }
            return rs.next() ? rs.getInt(1) : 0;
        }
    }

    private Event findEventByTitleAndDate(EventDAO eventDAO, String title, LocalDate date) throws SQLException {
        for (Event e : eventDAO.getAllEvents()) {
            if (e.getTitle().equalsIgnoreCase(title.trim())
                    && e.getStartDateTime().toLocalDate().equals(date)) {
                return e;
            }
        }
        return null;
    }

    private EventRequest findRequestByRequesterTitleDate(long requesterId, String title, LocalDate submittedDate)
            throws SQLException {
        String sql = """
                SELECT request_id, request_status, resulting_event_id
                FROM event_requests
                WHERE requester_id = ? AND LOWER(title) = LOWER(?) AND DATE(submitted_at) = ?
                LIMIT 1
                """;
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setLong(1, requesterId);
            stmt.setString(2, title.trim());
            stmt.setDate(3, java.sql.Date.valueOf(submittedDate));
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    EventRequest req = new EventRequest();
                    req.setRequestId(rs.getLong("request_id"));
                    req.setRequestStatus(RequestStatus.valueOf(rs.getString("request_status")));
                    long evId = rs.getLong("resulting_event_id");
                    req.setResultingEventId(rs.wasNull() ? null : evId);
                    return req;
                }
            }
        }
        return null;
    }

    private boolean ticketExists(TicketTypeDAO dao, long eventId, String name) throws SQLException {
        return dao.getTicketTypesByEvent(eventId).stream()
                .anyMatch(t -> t.getTicketName().equalsIgnoreCase(name.trim()));
    }

    private Map<String, Long> loadDeclineReasonIdsByCode(EventRequestDAO dao) throws SQLException {
        Map<String, Long> map = new HashMap<>();
        for (DeclineReason r : dao.getActiveDeclineReasons()) {
            map.put(r.getReasonCode(), r.getReasonId());
        }
        return map;
    }

    private EventRequest buildEventRequestObject(EventSpec spec, Person requester, CampusLocation location) {
        EventRequest req = new EventRequest();
        req.setRequesterId(requester.getUserId());
        req.setRequesterName(requester.getFullName());
        req.setRequesterEmail(requester.getEmail());
        req.setRequesterContact("+251-911-7000" + spec.ownerUserCode().substring(1));
        req.setTitle(spec.title());
        req.setCategory(spec.category());
        req.setDescription(spec.description());
        req.setObjectives("Advance SIT student practical experience and institutional collaboration.");
        req.setEventType(spec.category().split("/")[0].trim());
        req.setTargetAudience("SIT Students & Academic Community");
        req.setExpectedParticipants(spec.capacity());
        req.setStartDateTime(spec.start());
        req.setEndDateTime(spec.end());
        req.setLocationId(spec.locationId());
        req.setVenueType(location.getLocationType());
        req.setRequiresTickets(true);
        req.setRegistrationNeeded(true);
        req.setRequestedCapacity(spec.capacity());
        return req;
    }

    private void backdateRequestAndHistory(
            long requestId,
            long eventId,
            long organizerUserId,
            LocalDateTime submittedAt,
            LocalDateTime reviewedAt,
            LocalDateTime deadline
    ) throws SQLException {
        try (Connection conn = DatabaseConnection.getConnection()) {
            try (PreparedStatement s = conn.prepareStatement(
                    "UPDATE event_requests SET submitted_at = ?, reviewed_at = ?, updated_at = ? WHERE request_id = ?")) {
                s.setTimestamp(1, Timestamp.valueOf(submittedAt));
                s.setTimestamp(2, Timestamp.valueOf(reviewedAt));
                s.setTimestamp(3, Timestamp.valueOf(reviewedAt));
                s.setLong(4, requestId);
                s.executeUpdate();
            }
            try (PreparedStatement s = conn.prepareStatement(
                    "UPDATE event_organizers SET assigned_at = ? WHERE event_id = ? AND user_id = ? AND is_active = 1")) {
                s.setTimestamp(1, Timestamp.valueOf(reviewedAt));
                s.setLong(2, eventId);
                s.setLong(3, organizerUserId);
                s.executeUpdate();
            }
            try (PreparedStatement s = conn.prepareStatement(
                    "UPDATE event_request_history SET created_at = ? WHERE request_id = ? AND action_type = 'SUBMITTED'")) {
                s.setTimestamp(1, Timestamp.valueOf(submittedAt));
                s.setLong(2, requestId);
                s.executeUpdate();
            }
            try (PreparedStatement s = conn.prepareStatement(
                    "UPDATE event_request_history SET created_at = ? WHERE request_id = ? AND action_type <> 'SUBMITTED'")) {
                s.setTimestamp(1, Timestamp.valueOf(reviewedAt));
                s.setLong(2, requestId);
                s.executeUpdate();
            }
            try (PreparedStatement s = conn.prepareStatement(
                    "UPDATE events SET registration_deadline = ? WHERE event_id = ?")) {
                s.setTimestamp(1, Timestamp.valueOf(deadline));
                s.setLong(2, eventId);
                s.executeUpdate();
            }
        }
    }

    private void backdateNonApprovedRequestAndHistory(
            long requestId,
            LocalDateTime submittedAt,
            LocalDateTime reviewedAt
    ) throws SQLException {
        try (Connection conn = DatabaseConnection.getConnection()) {
            try (PreparedStatement s = conn.prepareStatement(
                    "UPDATE event_requests SET submitted_at = ?, reviewed_at = ?, updated_at = ? WHERE request_id = ?")) {
                s.setTimestamp(1, Timestamp.valueOf(submittedAt));
                if (reviewedAt == null) {
                    s.setNull(2, java.sql.Types.TIMESTAMP);
                    s.setTimestamp(3, Timestamp.valueOf(submittedAt));
                } else {
                    s.setTimestamp(2, Timestamp.valueOf(reviewedAt));
                    s.setTimestamp(3, Timestamp.valueOf(reviewedAt));
                }
                s.setLong(4, requestId);
                s.executeUpdate();
            }
            try (PreparedStatement s = conn.prepareStatement(
                    "UPDATE event_request_history SET created_at = ? WHERE request_id = ? AND action_type = 'SUBMITTED'")) {
                s.setTimestamp(1, Timestamp.valueOf(submittedAt));
                s.setLong(2, requestId);
                s.executeUpdate();
            }
            if (reviewedAt != null) {
                try (PreparedStatement s = conn.prepareStatement(
                        "UPDATE event_request_history SET created_at = ? WHERE request_id = ? AND action_type <> 'SUBMITTED'")) {
                    s.setTimestamp(1, Timestamp.valueOf(reviewedAt));
                    s.setLong(2, requestId);
                    s.executeUpdate();
                }
            }
        }
    }

    private void backdateEventCreated(long eventId, LocalDateTime createdAt, LocalDateTime deadline) throws SQLException {
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement s = conn.prepareStatement(
                     "UPDATE events SET created_at = ?, updated_at = ?, registration_deadline = ? WHERE event_id = ?")) {
            s.setTimestamp(1, Timestamp.valueOf(createdAt));
            s.setTimestamp(2, Timestamp.valueOf(createdAt));
            s.setTimestamp(3, Timestamp.valueOf(deadline));
            s.setLong(4, eventId);
            s.executeUpdate();
        }
    }

    private void setHistoricalEventStatus(long eventId, EventStatus status, LocalDateTime updatedAt) throws SQLException {
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement s = conn.prepareStatement(
                     "UPDATE events SET event_status = ?, updated_at = ? WHERE event_id = ?")) {
            s.setString(1, status.name());
            s.setTimestamp(2, Timestamp.valueOf(updatedAt));
            s.setLong(3, eventId);
            s.executeUpdate();
        }
    }

    private void writeCredentialFile(List<DemoUserSpec> specs) throws Exception {
        StringBuilder sb = new StringBuilder();
        sb.append("# Campus Event Registration System (CERS) - Local Demo Accounts\n");
        sb.append("# DO NOT COMMIT OR STAGE IN GIT\n\n");
        sb.append("Super Admin (existing, unchanged): bijisterbosch@gmail.com | role=ADMIN\n\n");
        sb.append("ID\tFirst Name\tLast Name\tEmail\tPassword\tDepartment\tRole\n");
        for (DemoUserSpec s : specs) {
            sb.append(s.code()).append('\t')
                    .append(s.firstName()).append('\t')
                    .append(s.lastName()).append('\t')
                    .append(s.email()).append('\t')
                    .append(DEMO_PASSWORD).append('\t')
                    .append(s.department()).append('\t')
                    .append("USER\n");
        }
        Files.writeString(Path.of("DEMO_TEST_ACCOUNTS.local.txt"), sb.toString(), StandardCharsets.UTF_8);
    }

    private void writeManifest(
            Map<String, Person> users,
            Map<String, Event> events,
            Map<String, Long> approvedReqs,
            Map<String, Long> otherReqs,
            Map<String, Long> guests
    ) throws Exception {
        StringBuilder sb = new StringBuilder();
        sb.append("{\n");
        sb.append("  \"generatedAt\": \"").append(LocalDateTime.now()).append("\",\n");
        sb.append("  \"users\": {");
        sb.append(users.entrySet().stream()
                .map(e -> "\"" + e.getKey() + "\": " + e.getValue().getUserId())
                .reduce((a, b) -> a + ", " + b).orElse(""));
        sb.append("},\n");
        sb.append("  \"events\": {");
        sb.append(events.entrySet().stream()
                .map(e -> "\"" + e.getKey() + "\": " + e.getValue().getEventId())
                .reduce((a, b) -> a + ", " + b).orElse(""));
        sb.append("},\n");
        sb.append("  \"approvedRequests\": {");
        sb.append(approvedReqs.entrySet().stream()
                .map(e -> "\"" + e.getKey() + "\": " + e.getValue())
                .reduce((a, b) -> a + ", " + b).orElse(""));
        sb.append("},\n");
        sb.append("  \"otherRequests\": {");
        sb.append(otherReqs.entrySet().stream()
                .map(e -> "\"" + e.getKey() + "\": " + e.getValue())
                .reduce((a, b) -> a + ", " + b).orElse(""));
        sb.append("},\n");
        sb.append("  \"guests\": {");
        sb.append(guests.entrySet().stream()
                .map(e -> "\"" + e.getKey() + "\": " + e.getValue())
                .reduce((a, b) -> a + ", " + b).orElse(""));
        sb.append("}\n}\n");
        Files.writeString(Path.of("demo_seed_manifest.local.json"), sb.toString(), StandardCharsets.UTF_8);
    }

    // --- Static dataset specifications ---

    private List<DemoUserSpec> buildUserSpecs() {
        List<DemoUserSpec> list = new ArrayList<>();
        Object[][] raw = {
                {"U01", "Amanuel", "Bekele", "amanuel.bekele@example.com", "Electrical Engineering"},
                {"U02", "Selamawit", "Tadesse", "selamawit.tadesse@example.com", "Computer Science"},
                {"U03", "Nahom", "Girma", "nahom.girma@example.com", "Electrical Engineering"},
                {"U04", "Rahel", "Tesfaye", "rahel.tesfaye@example.com", "Computer Science"},
                {"U05", "Yonas", "Alemu", "yonas.alemu@example.com", "Mechanical Engineering"},
                {"U06", "Hana", "Mekonnen", "hana.mekonnen@example.com", "Electrical Engineering"},
                {"U07", "Abel", "Getachew", "abel.getachew@example.com", "Computer Science"},
                {"U08", "Meron", "Kebede", "meron.kebede@example.com", "Business and Management"},
                {"U09", "Samuel", "Worku", "samuel.worku@example.com", "Electrical Engineering"},
                {"U10", "Bethlehem", "Assefa", "bethlehem.assefa@example.com", "Computer Science"},
                {"U11", "Natnael", "Hailu", "natnael.hailu@example.com", "Mechanical Engineering"},
                {"U12", "Eden", "Fikru", "eden.fikru@example.com", "Electrical Engineering"},
                {"U13", "Kalkidan", "Demissie", "kalkidan.demissie@example.com", "Computer Science"},
                {"U14", "Mihret", "Abebe", "mihret.abebe@example.com", "Electrical Engineering"},
                {"U15", "Fikru", "Mulugeta", "fikru.mulugeta@example.com", "Civil Engineering"},
                {"U16", "Liya", "Solomon", "liya.solomon@example.com", "Computer Science"},
                {"U17", "Henok", "Dawit", "henok.dawit@example.com", "Electrical Engineering"},
                {"U18", "Tigist", "Wondimu", "tigist.wondimu@example.com", "Civil Engineering"},
                {"U19", "Robel", "Asrat", "robel.asrat@example.com", "Mechanical Engineering"},
                {"U20", "Saron", "Kassa", "saron.kassa@example.com", "Computer Science"},
                {"U21", "Meklit", "Teshome", "meklit.teshome@example.com", "Electrical Engineering"},
                {"U22", "Yonatan", "Kassahun", "yonatan.kassahun@example.com", "Information Technology"},
                {"U23", "Martha", "Endale", "martha.endale@example.com", "Business and Management"},
                {"U24", "Bereket", "Mamo", "bereket.mamo@example.com", "Electrical Engineering"},
                {"U25", "Elsa", "Gemechu", "elsa.gemechu@example.com", "Computer Science"}
        };
        LocalDateTime base = LocalDateTime.of(2026, 1, 5, 8, 5, 0);
        for (int i = 0; i < raw.length; i++) {
            list.add(new DemoUserSpec(
                    (String) raw[i][0],
                    (String) raw[i][1],
                    (String) raw[i][2],
                    (String) raw[i][3],
                    (String) raw[i][4],
                    base.plusMinutes(i * 11L)
            ));
        }
        return list;
    }

    private List<EventSpec> buildEventSpecs() {
        return List.of(
                new EventSpec("E01", "SIT Engineering Orientation and Innovation Open Day",
                        LocalDateTime.of(2026, 1, 24, 9, 0), LocalDateTime.of(2026, 1, 24, 13, 0),
                        "Education / Technology", 8L, 40, null, EventStatus.COMPLETED, null, null, null,
                        "A campus-wide orientation and innovation event introducing SIT students to engineering disciplines, technology development, research opportunities, student projects and innovation activities. The event includes demonstrations from different academic departments and introductory presentations about campus technical activities.",
                        List.of(new TicketSpec("Standard Student Pass", "0", 30),
                                new TicketSpec("General Visitor Pass", "50", 8),
                                new TicketSpec("VIP Pass", "0", 2))),
                new EventSpec("E02", "Python Programming and Problem-Solving Workshop",
                        LocalDateTime.of(2026, 2, 14, 9, 0), LocalDateTime.of(2026, 2, 14, 16, 0),
                        "Technology / Education", 3L, 30, null, EventStatus.COMPLETED, null, null, null,
                        "A practical programming workshop introducing students to Python programming, problem-solving, variables, data structures, functions, file handling and basic software development. Participants complete programming exercises and small practical projects.",
                        List.of(new TicketSpec("Student Workshop Pass", "0", 24),
                                new TicketSpec("External Participant Pass", "100", 5),
                                new TicketSpec("Instructor Pass", "0", 1))),
                new EventSpec("E03", "Interdepartmental Programming Hackathon",
                        LocalDateTime.of(2026, 3, 7, 8, 0), LocalDateTime.of(2026, 3, 7, 19, 0),
                        "Technology / Competition", 9L, 50, "U01", EventStatus.COMPLETED, "R01",
                        LocalDateTime.of(2026, 2, 2, 10, 15), LocalDateTime.of(2026, 2, 5, 14, 20),
                        "A programming competition where student teams design and implement software solutions to real-world problems. Teams work on web development, mobile applications, automation, databases and digital innovation. Projects are evaluated according to creativity, functionality, software quality and presentation.",
                        List.of(new TicketSpec("Hackathon Participant Pass", "0", 15),
                                new TicketSpec("Mentor Pass", "0", 33),
                                new TicketSpec("Judge Pass", "0", 2))),
                new EventSpec("E04", "Women in Engineering and Technology Forum",
                        LocalDateTime.of(2026, 3, 28, 10, 0), LocalDateTime.of(2026, 3, 28, 15, 0),
                        "Education / Engineering", 4L, 40, null, EventStatus.COMPLETED, null, null, null,
                        "A forum focused on women in engineering, technology and scientific research. The program includes professional discussions, career development experiences, student engagement, leadership presentations and opportunities for networking.",
                        List.of(new TicketSpec("Student Pass", "0", 32),
                                new TicketSpec("General Guest Pass", "0", 6),
                                new TicketSpec("Speaker Pass", "0", 2))),
                new EventSpec("E05", "National Technology and Innovation Exhibition",
                        LocalDateTime.of(2026, 4, 18, 9, 0), LocalDateTime.of(2026, 4, 18, 17, 0),
                        "Technology / Exhibition", 2L, 60, "U07", EventStatus.COMPLETED, "R02",
                        LocalDateTime.of(2026, 3, 10, 9, 30), LocalDateTime.of(2026, 3, 12, 15, 0),
                        "A technology exhibition presenting student-built software applications, robotics projects, embedded systems, electronic devices, engineering prototypes, research work and innovative solutions. Visitors can interact with student teams and explore technical demonstrations.",
                        List.of(new TicketSpec("Student Exhibition Pass", "0", 45),
                                new TicketSpec("General Visitor Pass", "50", 12),
                                new TicketSpec("VIP Pass", "0", 3))),
                new EventSpec("E06", "AI and Data Science Practical Workshop",
                        LocalDateTime.of(2026, 5, 9, 9, 0), LocalDateTime.of(2026, 5, 9, 15, 0),
                        "Artificial Intelligence / Education", 3L, 35, "U02", EventStatus.COMPLETED, "R03",
                        LocalDateTime.of(2026, 4, 10, 11, 0), LocalDateTime.of(2026, 4, 12, 16, 10),
                        "A hands-on workshop introducing artificial intelligence, machine learning, data analysis, Python-based practical work and responsible AI applications. Participants work with example datasets and complete introductory exercises.",
                        List.of(new TicketSpec("Student Workshop Pass", "0", 12),
                                new TicketSpec("External Participant Pass", "100", 18),
                                new TicketSpec("Instructor Pass", "0", 5))),
                new EventSpec("E07", "Renewable Energy and Smart Grid Symposium",
                        LocalDateTime.of(2026, 6, 6, 9, 0), LocalDateTime.of(2026, 6, 6, 16, 0),
                        "Electrical Engineering / Research", 8L, 45, "U05", EventStatus.COMPLETED, "R04",
                        LocalDateTime.of(2026, 5, 10, 10, 45), LocalDateTime.of(2026, 5, 12, 13, 30),
                        "An engineering symposium about renewable energy, solar systems, wind power, electrical distribution, energy storage, smart grids and sustainable power systems. Researchers and students present ideas and discuss technical developments.",
                        List.of(new TicketSpec("Student Pass", "0", 35),
                                new TicketSpec("Researcher Pass", "100", 8),
                                new TicketSpec("Speaker Pass", "0", 2))),
                new EventSpec("E08", "Robotics and Embedded Systems Challenge",
                        LocalDateTime.of(2026, 7, 18, 8, 30), LocalDateTime.of(2026, 7, 18, 17, 30),
                        "Engineering / Competition", 5L, 50, "U03", EventStatus.COMPLETED, "R05",
                        LocalDateTime.of(2026, 6, 15, 9, 15), LocalDateTime.of(2026, 6, 18, 11, 45),
                        "A practical competition involving robotics, microcontrollers, sensors, embedded electronics, automation, control systems and prototype development. Teams demonstrate their systems and explain their engineering decisions to invited judges.",
                        List.of(new TicketSpec("Robotics Participant Pass", "0", 15),
                                new TicketSpec("General Visitor Pass", "50", 30),
                                new TicketSpec("Judge Pass", "0", 5))),
                new EventSpec("E09", "Entrepreneurship and Startup Development Forum",
                        LocalDateTime.of(2026, 8, 22, 9, 0), LocalDateTime.of(2026, 8, 22, 16, 0),
                        "Business / Entrepreneurship", 6L, 40, "U04", EventStatus.COMPLETED, "R06",
                        LocalDateTime.of(2026, 7, 20, 13, 20), LocalDateTime.of(2026, 7, 22, 15, 40),
                        "A forum introducing students to entrepreneurship, startup formation, business models, product development, fundraising, investment, innovation and technology-based businesses. The program includes discussions with entrepreneurs and practical startup development sessions.",
                        List.of(new TicketSpec("Student Pass", "0", 30),
                                new TicketSpec("Entrepreneur Pass", "100", 8),
                                new TicketSpec("Investor Pass", "0", 2))),
                new EventSpec("E10", "Campus Innovation and Student Project Fair",
                        LocalDateTime.of(2026, 9, 19, 9, 0), LocalDateTime.of(2026, 9, 19, 17, 0),
                        "Technology / Innovation", 10L, 70, null, EventStatus.COMPLETED, null, null, null,
                        "A campus-wide project fair where student groups display engineering designs, science projects, software applications, electronic systems and innovative solutions. The event supports collaboration between departments and allows visitors to evaluate student work.",
                        List.of(new TicketSpec("Student Innovation Pass", "0", 55),
                                new TicketSpec("General Visitor Pass", "50", 12),
                                new TicketSpec("VIP Pass", "0", 3))),
                new EventSpec("E11", "Engineering Career and Industry Networking Conference",
                        LocalDateTime.of(2026, 10, 17, 9, 0), LocalDateTime.of(2026, 10, 17, 17, 0),
                        "Career / Conference", 8L, 60, "U06", EventStatus.COMPLETED, "R07",
                        LocalDateTime.of(2026, 9, 10, 10, 0), LocalDateTime.of(2026, 9, 12, 14, 15),
                        "A career-development conference connecting SIT students with engineers, technology professionals, researchers, employers and entrepreneurs. Topics include professional development, internships, engineering careers, job preparation, graduate studies and industry opportunities.",
                        List.of(new TicketSpec("Student Pass", "0", 45),
                                new TicketSpec("Professional Pass", "150", 12),
                                new TicketSpec("Speaker Pass", "0", 3))),
                new EventSpec("E12", "Cybersecurity Awareness and Safe Computing Seminar",
                        LocalDateTime.of(2026, 11, 14, 10, 0), LocalDateTime.of(2026, 11, 14, 13, 0),
                        "Cybersecurity / Education", 4L, 35, null, EventStatus.CANCELLED, null, null, null,
                        "An educational seminar planned to introduce students to cybersecurity fundamentals, password safety, phishing awareness, information protection, safe online behaviour and common security threats.",
                        List.of(new TicketSpec("Student Pass", "0", 25),
                                new TicketSpec("Guest Pass", "0", 10))),
                new EventSpec("E13", "Internet of Things Field Demonstration Day",
                        LocalDateTime.of(2026, 12, 5, 8, 0), LocalDateTime.of(2026, 12, 5, 15, 0),
                        "Engineering / Technology", 6L, 35, null, EventStatus.CANCELLED, null, null, null,
                        "A practical demonstration event focused on Internet of Things systems, connected devices, sensors, microcontrollers, wireless communication and real-time data collection. Students demonstrate potential IoT applications in campus environments.",
                        List.of(new TicketSpec("Student Pass", "0", 25),
                                new TicketSpec("General Visitor Pass", "0", 10))),
                // Upcoming E14..E20 (reused from 105..111 when matching title+date already exist)
                new EventSpec("E14", "SIT National Technology and Innovation Exhibition",
                        LocalDateTime.of(2027, 1, 12, 9, 0), LocalDateTime.of(2027, 1, 12, 17, 0),
                        "Technology / Exhibition", 2L, 60, "U08", EventStatus.PUBLISHED, "R08",
                        LocalDateTime.of(2026, 12, 1, 10, 15), LocalDateTime.of(2026, 12, 3, 14, 30),
                        "A large campus technology exhibition featuring software applications, robotics demonstrations, electronic prototypes, engineering research, student innovations and technology-based solutions. Students and invited visitors can explore projects and interact with their creators.",
                        List.of(new TicketSpec("Standard Student Pass", "0", 45),
                                new TicketSpec("General Visitor Pass", "50", 12),
                                new TicketSpec("VIP Pass", "0", 3))),
                new EventSpec("E15", "Interdepartmental Programming Hackathon",
                        LocalDateTime.of(2027, 1, 23, 8, 0), LocalDateTime.of(2027, 1, 23, 20, 0),
                        "Technology / Competition", 8L, 50, null, EventStatus.PUBLISHED, null, null, null,
                        "An interdepartmental programming competition where student teams collaborate to build software solutions. Activities include problem definition, software implementation, database development, application testing and final project demonstrations.",
                        List.of(new TicketSpec("Hackathon Participant Pass", "0", 40),
                                new TicketSpec("Mentor Pass", "0", 8),
                                new TicketSpec("Judge Pass", "0", 2))),
                new EventSpec("E16", "Electrical Engineering Research and Innovation Symposium",
                        LocalDateTime.of(2027, 2, 5, 9, 0), LocalDateTime.of(2027, 2, 5, 16, 0),
                        "Research / Electrical Engineering", 9L, 45, null, EventStatus.PUBLISHED, null, null, null,
                        "An academic symposium presenting research and engineering projects in microelectronics, semiconductor technology, embedded systems, renewable energy, communication systems, instrumentation, electronics and control engineering.",
                        List.of(new TicketSpec("Student Researcher Pass", "0", 35),
                                new TicketSpec("External Researcher Pass", "100", 8),
                                new TicketSpec("Lecturer Pass", "0", 2))),
                new EventSpec("E17", "Entrepreneurship and Startup Development Forum",
                        LocalDateTime.of(2027, 2, 14, 10, 0), LocalDateTime.of(2027, 2, 14, 16, 0),
                        "Business / Entrepreneurship", 6L, 40, null, EventStatus.PUBLISHED, null, null, null,
                        "A campus entrepreneurship event where students learn about creating startups, validating business ideas, developing products, funding new ventures and building sustainable businesses.",
                        List.of(new TicketSpec("Student Pass", "0", 32),
                                new TicketSpec("Entrepreneur Pass", "100", 6),
                                new TicketSpec("Investor Pass", "0", 2))),
                new EventSpec("E18", "Robotics and Embedded Systems Challenge",
                        LocalDateTime.of(2027, 2, 27, 8, 30), LocalDateTime.of(2027, 2, 27, 17, 30),
                        "Engineering / Competition", 3L, 50, null, EventStatus.PUBLISHED, null, null, null,
                        "A practical engineering challenge featuring robots, embedded systems, Arduino-based prototypes, sensors, automation, electronic control and real-world engineering problem solving.",
                        List.of(new TicketSpec("Robotics Participant Pass", "0", 38),
                                new TicketSpec("General Visitor Pass", "50", 10),
                                new TicketSpec("Judge Pass", "0", 2))),
                new EventSpec("E19", "Digital Skills and Artificial Intelligence Workshop",
                        LocalDateTime.of(2027, 3, 10, 9, 0), LocalDateTime.of(2027, 3, 10, 15, 0),
                        "Education / Artificial Intelligence", 4L, 35, null, EventStatus.PUBLISHED, null, null, null,
                        "A practical workshop covering digital literacy, artificial intelligence fundamentals, machine learning concepts, data analysis, software development and responsible AI usage.",
                        List.of(new TicketSpec("Student Workshop Pass", "0", 28),
                                new TicketSpec("External Participant Pass", "100", 5),
                                new TicketSpec("Instructor Pass", "0", 2))),
                new EventSpec("E20", "SIT Annual Science and Engineering Career Conference",
                        LocalDateTime.of(2027, 3, 25, 9, 0), LocalDateTime.of(2027, 3, 25, 17, 0),
                        "Career / Engineering", 10L, 70, null, EventStatus.DRAFT, null, null, null,
                        "An annual career and professional development conference connecting students with engineers, companies, researchers and technology professionals. The event covers career planning, internships, research opportunities, entrepreneurship and graduate education.",
                        List.of(new TicketSpec("Student Conference Pass", "0", 50),
                                new TicketSpec("Professional Pass", "150", 15),
                                new TicketSpec("Speaker Pass", "0", 5)))
        );
    }

    private List<NonApprovedRequestSpec> buildNonApprovedRequestSpecs() {
        return List.of(
                new NonApprovedRequestSpec("R09", "U09", "Outdoor Film and Cultural Night",
                        LocalDateTime.of(2026, 1, 30, 14, 0), LocalDateTime.of(2026, 2, 20, 17, 0),
                        LocalDateTime.of(2026, 2, 1, 10, 0), 6L, 60, "Cultural / Student Life",
                        "An evening cultural showcase and open-air educational film screening for SIT students.",
                        RequestStatus.DECLINED, "VENUE_UNAVAILABLE", null,
                        "The requested outdoor location is unavailable for this activity. Please select an alternative campus venue before submitting another request."),
                new NonApprovedRequestSpec("R10", "U10", "Campus Food and Startup Market",
                        LocalDateTime.of(2026, 4, 1, 11, 20), LocalDateTime.of(2026, 4, 25, 10, 0),
                        LocalDateTime.of(2026, 4, 3, 15, 0), 2L, 80, "Business / Student Market",
                        "A student market highlighting campus food startups and small student-owned enterprises.",
                        RequestStatus.DECLINED, "INSUFFICIENT_INFO", null,
                        "The request does not contain sufficient information about vendors, the proposed activities and the required arrangements. Please provide more complete information in a new submission."),
                new NonApprovedRequestSpec("R11", "U11", "Drone Technology Demonstration",
                        LocalDateTime.of(2026, 8, 5, 9, 45), LocalDateTime.of(2026, 8, 30, 9, 0),
                        LocalDateTime.of(2026, 8, 7, 16, 0), 10L, 50, "Engineering / Robotics",
                        "An autonomous quadcopter and drone telemetry demonstration on campus.",
                        RequestStatus.DECLINED, "OTHER",
                        "The proposed demonstration does not sufficiently address campus safety requirements and operational arrangements for drone activities.",
                        "Please resubmit only after obtaining campus safety clearance and certified flight boundaries."),
                new NonApprovedRequestSpec("R12", "U12", "Cloud Computing and Cybersecurity Seminar",
                        LocalDateTime.of(2026, 12, 20, 10, 30), LocalDateTime.of(2027, 2, 3, 14, 0),
                        null, 4L, 35, "Technology / Security",
                        "A student seminar introducing cloud computing, cybersecurity fundamentals, secure infrastructure, data protection and modern IT services.",
                        RequestStatus.PENDING, null, null, null),
                new NonApprovedRequestSpec("R13", "U13", "Women in Technology Mentorship Day",
                        LocalDateTime.of(2026, 12, 22, 13, 15), LocalDateTime.of(2027, 2, 12, 9, 30),
                        null, 6L, 40, "Education / Mentorship",
                        "A mentorship event connecting students with women working in engineering, software development, scientific research and technology leadership.",
                        RequestStatus.PENDING, null, null, null),
                new NonApprovedRequestSpec("R14", "U14", "Digital Finance and FinTech Workshop",
                        LocalDateTime.of(2026, 12, 24, 15, 45), LocalDateTime.of(2027, 2, 20, 9, 0),
                        null, 3L, 30, "Business / Technology",
                        "A workshop introducing digital payments, financial technology, financial software systems, data security and digital financial innovation.",
                        RequestStatus.PENDING, null, null, null),
                new NonApprovedRequestSpec("R15", "U15", "Campus Photography and Media Exhibition",
                        LocalDateTime.of(2026, 7, 2, 10, 0), LocalDateTime.of(2027, 1, 30, 9, 0),
                        LocalDateTime.of(2026, 7, 5, 11, 30), 2L, 45, "Media / Exhibition",
                        "A student photography and digital media exhibition capturing engineering life and campus projects.",
                        RequestStatus.REVISION_REQUESTED, null, null,
                        "Please provide a more detailed exhibition layout, list the required equipment and explain how the photographs and media installations will be arranged."),
                new NonApprovedRequestSpec("R16", "U16", "Student Startup Pitch Day",
                        LocalDateTime.of(2026, 8, 18, 9, 0), LocalDateTime.of(2027, 2, 27, 13, 0),
                        LocalDateTime.of(2026, 8, 20, 14, 45), 9L, 50, "Entrepreneurship",
                        "An interdepartmental student startup pitch competition before local entrepreneurs.",
                        RequestStatus.REVISION_REQUESTED, null, null,
                        "Please provide the proposed judging panel, judging criteria, expected number of startup teams and the required event budget."),
                new NonApprovedRequestSpec("R17", "U17", "Green Campus Sustainability Forum",
                        LocalDateTime.of(2026, 10, 2, 11, 10), LocalDateTime.of(2027, 3, 15, 9, 0),
                        LocalDateTime.of(2026, 10, 5, 16, 20), 4L, 45, "Engineering / Sustainability",
                        "A student-led sustainability forum covering campus energy conservation and waste reduction.",
                        RequestStatus.REVISION_REQUESTED, null, null,
                        "Please provide a clearer description of the sustainability activities, expected participants, proposed institutional partners and required resources.")
        );
    }

    private List<GuestSpec> buildGuestSpecs() {
        return List.of(
                new GuestSpec("G01", "E01", "Dr. Leul Wondimu", "Technology Speaker", "SIT Alumni Network", GuestType.SPEAKER, true, GuestAttendanceStatus.PRESENT),
                new GuestSpec("G02", "E02", "Eng. Saba Girma", "Software Engineer", "CodeWorks Demo Organization", GuestType.SPEAKER, true, GuestAttendanceStatus.PRESENT),
                new GuestSpec("G03", "E03", "Mr. Yared Assefa", "Hackathon Judge", "Innovation Lab Demo Group", GuestType.OFFICIAL, true, GuestAttendanceStatus.PRESENT),
                new GuestSpec("G04", "E04", "Dr. Tigist Alemu", "Lecturer", "Engineering Research Network", GuestType.SPEAKER, true, GuestAttendanceStatus.PRESENT),
                new GuestSpec("G05", "E05", "Eng. Robel Hailu", "Technology Professional", "Tech Solutions Demo Group", GuestType.VIP, true, GuestAttendanceStatus.PRESENT),
                new GuestSpec("G06", "E06", "Ms. Eden Worku", "AI Instructor", "Data Science Demo Institute", GuestType.SPEAKER, true, GuestAttendanceStatus.PRESENT),
                new GuestSpec("G07", "E07", "Dr. Mulugeta Bekele", "Researcher", "Renewable Energy Demo Institute", GuestType.SPEAKER, true, GuestAttendanceStatus.PRESENT),
                new GuestSpec("G08", "E08", "Eng. Rahel Kebede", "Robotics Engineer", "Embedded Systems Demo Group", GuestType.OFFICIAL, true, GuestAttendanceStatus.PRESENT),
                new GuestSpec("G09", "E09", "Mr. Samuel Demissie", "Entrepreneur", "Startup Demo Network", GuestType.VIP, true, GuestAttendanceStatus.PRESENT),
                new GuestSpec("G10", "E10", "Dr. Meron Mamo", "Research Speaker", "Innovation Research Group", GuestType.SPEAKER, true, GuestAttendanceStatus.PRESENT),
                new GuestSpec("G11", "E11", "Ms. Kalkidan Solomon", "HR Professional", "Engineering Careers Demo Group", GuestType.VIP, true, GuestAttendanceStatus.PRESENT),
                new GuestSpec("G12", "E14", "Mr. Henok Abebe", "Industry Representative", "Technology Industry Demo Network", GuestType.VIP, false, GuestAttendanceStatus.NOT_MARKED),
                new GuestSpec("G13", "E11", "Dr. Biniyam Tesfaye", "Engineering Lecturer", "Engineering Research Network", GuestType.SPEAKER, true, GuestAttendanceStatus.ABSENT),
                new GuestSpec("G14", "E05", "Eng. Saron Bekele", "Technology Speaker", "Digital Innovation Group", GuestType.SPEAKER, true, GuestAttendanceStatus.PRESENT),
                new GuestSpec("G15", "E15", "Mr. Daniel Fikru", "Programming Mentor", "Software Development Demo Group", GuestType.OFFICIAL, false, GuestAttendanceStatus.NOT_MARKED),
                new GuestSpec("G16", "E16", "Dr. Betelhem Kassa", "Researcher", "Science and Technology Demo Institute", GuestType.SPEAKER, false, GuestAttendanceStatus.NOT_MARKED),
                new GuestSpec("G17", "E18", "Eng. Natnael Girma", "Electrical Engineer", "Energy Systems Demo Group", GuestType.OFFICIAL, false, GuestAttendanceStatus.NOT_MARKED),
                new GuestSpec("G18", "E09", "Ms. Martha Tadesse", "Startup Advisor", "Entrepreneurship Demo Network", GuestType.SPONSOR, true, GuestAttendanceStatus.PRESENT),
                new GuestSpec("G19", "E19", "Mr. Yonatan Molla", "Cybersecurity Professional", "Digital Security Demo Group", GuestType.VIP, false, GuestAttendanceStatus.NOT_MARKED),
                new GuestSpec("G20", "E20", "Dr. Hana Solomon", "Academic Speaker", "Engineering Education Demo Group", GuestType.SPEAKER, false, GuestAttendanceStatus.NOT_MARKED)
        );
    }
}
