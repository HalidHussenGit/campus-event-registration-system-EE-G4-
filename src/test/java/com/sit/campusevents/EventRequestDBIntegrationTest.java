package com.sit.campusevents;

import com.sit.campusevents.config.DatabaseConnection;
import com.sit.campusevents.dao.CampusLocationDAO;
import com.sit.campusevents.dao.EventDAO;
import com.sit.campusevents.dao.UserDAO;
import com.sit.campusevents.models.CampusLocation;
import com.sit.campusevents.models.DeclineReason;
import com.sit.campusevents.models.Event;
import com.sit.campusevents.models.EventRequest;
import com.sit.campusevents.models.EventStatus;
import com.sit.campusevents.models.Person;
import com.sit.campusevents.models.RequestStatus;
import com.sit.campusevents.models.TicketType;
import com.sit.campusevents.services.EventManager;
import com.sit.campusevents.services.EventOrganizerService;
import com.sit.campusevents.services.EventRequestService;
import com.sit.campusevents.services.SessionManager;
import com.sit.campusevents.services.TicketTypeManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EventRequestDBIntegrationTest {

    private final List<Long> createdRequestIds = new ArrayList<>();
    private final List<Long> createdEventIds = new ArrayList<>();

    @AfterEach
    void cleanup() throws Exception {
        SessionManager.clearSession();
        if (createdRequestIds.isEmpty() && createdEventIds.isEmpty()) {
            return;
        }
        try (Connection conn = DatabaseConnection.getConnection()) {
            for (Long reqId : createdRequestIds) {
                try (PreparedStatement s1 = conn.prepareStatement("DELETE FROM event_request_history WHERE request_id = ?");
                     PreparedStatement s2 = conn.prepareStatement("DELETE FROM event_requests WHERE request_id = ?")) {
                    s1.setLong(1, reqId);
                    s1.executeUpdate();
                    s2.setLong(1, reqId);
                    s2.executeUpdate();
                }
            }
            for (Long evId : createdEventIds) {
                try (PreparedStatement s1 = conn.prepareStatement("DELETE FROM event_organizers WHERE event_id = ?");
                     PreparedStatement s2 = conn.prepareStatement("DELETE FROM ticket_types WHERE event_id = ?");
                     PreparedStatement s3 = conn.prepareStatement("DELETE FROM event_locations WHERE event_id = ?");
                     PreparedStatement s4 = conn.prepareStatement("DELETE FROM events WHERE event_id = ?")) {
                    s1.setLong(1, evId);
                    s1.executeUpdate();
                    s2.setLong(1, evId);
                    s2.executeUpdate();
                    s3.setLong(1, evId);
                    s3.executeUpdate();
                    s4.setLong(1, evId);
                    s4.executeUpdate();
                }
            }
        }
        createdRequestIds.clear();
        createdEventIds.clear();
    }

    @Test
    void migration002SqlIsNonDestructiveAndIdempotent() throws Exception {
        String sql = Files.readString(
                Path.of("database", "migrations", "002_event_requests_and_organizers.sql"),
                StandardCharsets.UTF_8
        ).toUpperCase();

        assertFalse(sql.contains("DROP TABLE"));
        assertFalse(sql.contains("TRUNCATE "));
        assertFalse(sql.contains("DELETE FROM "));
        assertTrue(sql.contains("CREATE TABLE IF NOT EXISTS `DECLINE_REASONS`"));
        assertTrue(sql.contains("CREATE TABLE IF NOT EXISTS `EVENT_REQUESTS`"));
        assertTrue(sql.contains("CREATE TABLE IF NOT EXISTS `EVENT_ORGANIZERS`"));
        assertTrue(sql.contains("CREATE TABLE IF NOT EXISTS `EVENT_REQUEST_HISTORY`"));
        assertTrue(sql.contains("INSERT INTO `DECLINE_REASONS`"));
        assertTrue(sql.contains("ON DUPLICATE KEY UPDATE"));
    }

    @Test
    void endToEndRequestApprovalOrganizerIsolationAndRevocationInMySql() throws Exception {
        Set<String> tables = new HashSet<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement("SHOW TABLES");
             ResultSet rs = stmt.executeQuery()) {
            while (rs.next()) {
                tables.add(rs.getString(1).toLowerCase());
            }
        }
        boolean migrated = tables.containsAll(Set.of(
                "decline_reasons", "event_requests", "event_organizers", "event_request_history"));
        Assumptions.assumeTrue(migrated,
                "Migration 002 tables not yet applied in campus_event_registration; skipping live SQL workflow test.");

        UserDAO userDAO = new UserDAO();
        Person requester = userDAO.findById(1L);
        Person admin = userDAO.findById(2L);
        Person secondUser = userDAO.findById(6L);
        Assumptions.assumeTrue(requester != null && admin != null && secondUser != null,
                "Required seed users (1, 2, 6) not found.");

        CampusLocationDAO locationDAO = new CampusLocationDAO();
        List<CampusLocation> activeLocations = locationDAO.getAllActiveLocations();
        Assumptions.assumeTrue(!activeLocations.isEmpty(), "No active campus locations seeded.");
        long locId = activeLocations.get(0).getLocationId();

        EventRequestService reqService = new EventRequestService();
        EventOrganizerService orgService = new EventOrganizerService();
        EventManager eventManager = new EventManager();
        TicketTypeManager ticketManager = new TicketTypeManager();

        // 1. User submits request
        SessionManager.setCurrentUser(requester);
        EventRequest req = new EventRequest();
        req.setTitle("Integration Smoke Event " + System.currentTimeMillis());
        req.setCategory("Workshop");
        req.setDescription("Automated integration verification event.");
        req.setObjectives("Verify SQL transaction and organizer lifecycle.");
        req.setEventType("Workshop");
        req.setTargetAudience("All SIT Students");
        req.setExpectedParticipants(30);
        LocalDateTime start = LocalDateTime.now().plusDays(25).withHour(14).withMinute(0).withSecond(0).withNano(0);
        req.setStartDateTime(start);
        req.setEndDateTime(start.plusHours(2));
        req.setLocationId(locId);
        req.setRequiresTickets(true);
        req.setRequestedCapacity(30);

        EventRequest created = reqService.submitRequest(req);
        createdRequestIds.add(created.getRequestId());
        assertEquals(RequestStatus.PENDING, created.getRequestStatus());

        // 2. Admin requests revision -> User revises & resubmits
        SessionManager.setCurrentUser(admin);
        reqService.requestRevision(created.getRequestId(), "Specify capacity details.");

        SessionManager.setCurrentUser(requester);
        created.setNotes("Confirmed 30 seats.");
        EventRequest resubmitted = reqService.reviseAndResubmitRequest(created);
        assertEquals(RequestStatus.PENDING, resubmitted.getRequestStatus());

        // 3. Admin approves -> DRAFT event + organizer assigned + duplicate approval blocked
        SessionManager.setCurrentUser(admin);
        EventRequest approved = reqService.approveRequest(created.getRequestId(), "Approved");
        assertNotNull(approved.getResultingEventId());
        long eventId = approved.getResultingEventId();
        createdEventIds.add(eventId);
        assertThrows(IllegalStateException.class,
                () -> reqService.approveRequest(created.getRequestId(), "Duplicate"));

        // 4. Assigned organizer adds ticket & publishes; unassigned user blocked
        SessionManager.setCurrentUser(secondUser);
        assertThrows(SecurityException.class, () -> eventManager.changeEventStatus(eventId, EventStatus.PUBLISHED));

        SessionManager.setCurrentUser(requester);
        // Ticket required before publishing since requiresTickets = true
        IllegalStateException publishEx = assertThrows(
                IllegalStateException.class,
                () -> eventManager.changeEventStatus(eventId, EventStatus.PUBLISHED));
        assertTrue(publishEx.getMessage().contains("ticket type"));
        ticketManager.createTicketType(
                new TicketType(eventId, "General", "Free entry", java.math.BigDecimal.ZERO, 30));
        eventManager.changeEventStatus(eventId, EventStatus.PUBLISHED);
        Event published = new EventDAO().getEventById(eventId);
        assertEquals(EventStatus.PUBLISHED, published.getEventStatus());

        // 5. Revoke organizer -> immediate loss of access
        SessionManager.setCurrentUser(admin);
        assertTrue(orgService.revokeOrganizer(eventId, requester.getUserId()));
        SessionManager.setCurrentUser(requester);
        assertThrows(SecurityException.class, () -> eventManager.getEventByIdForOrganizer(eventId));

        // 6. Verify decline flow as well
        EventRequest declineCandidate = new EventRequest();
        declineCandidate.setTitle("Decline Smoke Event " + System.currentTimeMillis());
        declineCandidate.setCategory("Seminar");
        declineCandidate.setDescription("Testing decline persistence.");
        declineCandidate.setObjectives("Verify decline reason.");
        declineCandidate.setEventType("Seminar");
        declineCandidate.setTargetAudience("Students");
        declineCandidate.setExpectedParticipants(20);
        declineCandidate.setStartDateTime(start.plusDays(1));
        declineCandidate.setEndDateTime(start.plusDays(1).plusHours(2));
        declineCandidate.setLocationId(locId);
        EventRequest pendingDecline = reqService.submitRequest(declineCandidate);
        createdRequestIds.add(pendingDecline.getRequestId());

        SessionManager.setCurrentUser(admin);
        List<DeclineReason> reasons = reqService.getActiveDeclineReasons();
        assertFalse(reasons.isEmpty());
        EventRequest declined = reqService.declineRequest(
                pendingDecline.getRequestId(), reasons.get(0).getReasonId(), null, "Declined in test");
        assertEquals(RequestStatus.DECLINED, declined.getRequestStatus());
    }
}
