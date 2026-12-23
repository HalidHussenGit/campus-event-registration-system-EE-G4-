package com.sit.campusevents;

import com.sit.campusevents.dao.CampusLocationDAO;
import com.sit.campusevents.dao.EventDAO;
import com.sit.campusevents.dao.EventOrganizerDAO;
import com.sit.campusevents.dao.EventOrganizerDAO.OrganizedEventSummary;
import com.sit.campusevents.dao.EventRequestDAO;
import com.sit.campusevents.dao.EventRequestDAO.RequestCounts;
import com.sit.campusevents.dao.UserDAO;
import com.sit.campusevents.models.CampusLocation;
import com.sit.campusevents.models.DeclineReason;
import com.sit.campusevents.models.Event;
import com.sit.campusevents.models.EventOrganizer;
import com.sit.campusevents.models.EventRequest;
import com.sit.campusevents.models.EventRequestHistory;
import com.sit.campusevents.models.EventStatus;
import com.sit.campusevents.models.HistoryActionType;
import com.sit.campusevents.models.Organizer;
import com.sit.campusevents.models.Person;
import com.sit.campusevents.models.RequestStatus;
import com.sit.campusevents.models.TicketType;
import com.sit.campusevents.models.UserRole;
import com.sit.campusevents.services.AttendanceManager;
import com.sit.campusevents.services.EventManager;
import com.sit.campusevents.services.EventOrganizerService;
import com.sit.campusevents.services.EventRequestService;
import com.sit.campusevents.services.GuestManager;
import com.sit.campusevents.services.LocationManager;
import com.sit.campusevents.services.RegistrationManager;
import com.sit.campusevents.services.ReportManager;
import com.sit.campusevents.services.SessionManager;
import com.sit.campusevents.services.TicketTypeManager;
import com.sit.campusevents.services.UserManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EventRequestAndOrganizerTest {

    private Person adminUser;
    private Person studentUser;
    private Person otherUser;
    private Person inactiveUser;

    private FakeEventRequestDAO fakeRequestDAO;
    private FakeEventOrganizerDAO fakeOrganizerDAO;
    private FakeLocationDAO fakeLocationDAO;
    private FakeEventDAO fakeEventDAO;
    private FakeUserDAO fakeUserDAO;

    private EventRequestService requestService;
    private EventOrganizerService organizerService;

    @BeforeEach
    void setup() {
        adminUser = makePerson(100L, "Super Admin", "admin@sit.edu", UserRole.ADMIN, "ACTIVE");
        studentUser = makePerson(101L, "Sara Bekele", "sara@sit.edu", UserRole.STUDENT, "ACTIVE");
        otherUser = makePerson(102L, "Dawit Alemu", "dawit@sit.edu", UserRole.USER, "ACTIVE");
        inactiveUser = makePerson(103L, "Inactive User", "inactive@sit.edu", UserRole.USER, "INACTIVE");

        fakeOrganizerDAO = new FakeEventOrganizerDAO();
        fakeLocationDAO = new FakeLocationDAO();
        fakeEventDAO = new FakeEventDAO();
        fakeUserDAO = new FakeUserDAO();
        fakeUserDAO.seed(adminUser, studentUser, otherUser, inactiveUser);

        fakeRequestDAO = new FakeEventRequestDAO(fakeOrganizerDAO, fakeEventDAO, fakeLocationDAO);

        requestService = new EventRequestService(fakeRequestDAO, fakeLocationDAO);
        organizerService = new EventOrganizerService(fakeOrganizerDAO, fakeEventDAO, fakeUserDAO);
    }

    @AfterEach
    void teardown() {
        SessionManager.clearSession();
    }

    @Test
    void submitRequestValidatesAuthenticationRoleAndRequiredFields() throws Exception {
        // Unauthenticated blocked
        SessionManager.clearSession();
        assertThrows(SecurityException.class, () -> requestService.submitRequest(validRequest()));

        // Admin cannot submit user requests
        SessionManager.setCurrentUser(adminUser);
        assertThrows(SecurityException.class, () -> requestService.submitRequest(validRequest()));

        // Student validation checks
        SessionManager.setCurrentUser(studentUser);

        EventRequest missingTitle = validRequest();
        missingTitle.setTitle("   ");
        assertThrows(IllegalArgumentException.class, () -> requestService.submitRequest(missingTitle));

        EventRequest invalidCount = validRequest();
        invalidCount.setExpectedParticipants(0);
        assertThrows(IllegalArgumentException.class, () -> requestService.submitRequest(invalidCount));

        EventRequest invalidDates = validRequest();
        invalidDates.setEndDateTime(invalidDates.getStartDateTime().minusHours(1));
        assertThrows(IllegalArgumentException.class, () -> requestService.submitRequest(invalidDates));

        EventRequest inactiveVenue = validRequest();
        inactiveVenue.setLocationId(99L);
        assertThrows(IllegalArgumentException.class, () -> requestService.submitRequest(inactiveVenue));

        // Spoofed requester identity is overwritten with logged-in session user
        EventRequest req = validRequest();
        req.setRequesterId(999L);
        req.setRequesterName("Spoofed Name");
        req.setRequesterEmail("spoof@evil.com");
        EventRequest created = requestService.submitRequest(req);

        assertEquals(studentUser.getUserId(), created.getRequesterId());
        assertEquals(studentUser.getFullName(), created.getRequesterName());
        assertEquals(studentUser.getEmail(), created.getRequesterEmail());
        assertEquals(RequestStatus.PENDING, created.getRequestStatus());
        assertEquals(1, fakeRequestDAO.getHistoryForRequest(created.getRequestId()).size());
        assertEquals(HistoryActionType.SUBMITTED,
                fakeRequestDAO.getHistoryForRequest(created.getRequestId()).get(0).getActionType());
    }

    @Test
    void fullApprovalCreatesDraftEventAssignsOrganizerAndBlocksDuplicateApproval() throws Exception {
        SessionManager.setCurrentUser(studentUser);
        EventRequest submitted = requestService.submitRequest(validRequest());

        // Non-admin cannot access admin review actions
        assertThrows(SecurityException.class,
                () -> requestService.getAdminRequests(null, null));
        assertThrows(SecurityException.class,
                () -> requestService.approveRequest(submitted.getRequestId(), "Looks good"));
        assertThrows(SecurityException.class,
                () -> requestService.declineRequest(submitted.getRequestId(), 1L, null, "No"));
        assertThrows(SecurityException.class,
                () -> requestService.requestRevision(submitted.getRequestId(), "Need more details"));

        // Admin approves request
        SessionManager.setCurrentUser(adminUser);
        EventRequest approved = requestService.approveRequest(submitted.getRequestId(), "Approved for Fall");

        assertEquals(RequestStatus.APPROVED, approved.getRequestStatus());
        assertNotNull(approved.getResultingEventId());
        long eventId = approved.getResultingEventId();

        Event createdEvent = fakeEventDAO.getEventById(eventId);
        assertNotNull(createdEvent);
        assertEquals(EventStatus.DRAFT, createdEvent.getEventStatus());
        assertEquals(studentUser.getUserId(), createdEvent.getOrganizerId());
        assertTrue(fakeOrganizerDAO.isActiveOrganizer(eventId, studentUser.getUserId()));

        List<EventRequestHistory> history = requestService.getRequestHistory(submitted.getRequestId());
        assertTrue(history.stream().anyMatch(h -> h.getActionType() == HistoryActionType.APPROVED));
        assertTrue(history.stream().anyMatch(h -> h.getActionType() == HistoryActionType.ORGANIZER_ASSIGNED));

        // Duplicate approval rejected cleanly
        assertThrows(IllegalStateException.class,
                () -> requestService.approveRequest(submitted.getRequestId(), "Approve again"));
    }

    @Test
    void revisionAndResubmitWorkflowEnforcesOwnershipAndStatusRules() throws Exception {
        SessionManager.setCurrentUser(studentUser);
        EventRequest submitted = requestService.submitRequest(validRequest());

        // Cannot revise while PENDING
        assertThrows(IllegalStateException.class, () -> requestService.reviseAndResubmitRequest(submitted));

        // Admin must provide non-blank comment for revision
        SessionManager.setCurrentUser(adminUser);
        assertThrows(IllegalArgumentException.class,
                () -> requestService.requestRevision(submitted.getRequestId(), "   "));
        EventRequest revRequested = requestService.requestRevision(
                submitted.getRequestId(), "Please add speaker agenda and projector needs.");
        assertEquals(RequestStatus.REVISION_REQUESTED, revRequested.getRequestStatus());

        // Other user cannot view or revise Sara's request
        SessionManager.setCurrentUser(otherUser);
        assertThrows(SecurityException.class,
                () -> requestService.getRequestDetails(submitted.getRequestId()));
        assertThrows(SecurityException.class,
                () -> requestService.getRequestHistory(submitted.getRequestId()));
        assertThrows(SecurityException.class,
                () -> requestService.reviseAndResubmitRequest(revRequested));

        // Sara revises and resubmits
        SessionManager.setCurrentUser(studentUser);
        revRequested.setEquipmentNeeds("2 microphones and HD projector");
        EventRequest resubmitted = requestService.reviseAndResubmitRequest(revRequested);
        assertEquals(RequestStatus.PENDING, resubmitted.getRequestStatus());

        List<EventRequestHistory> history = requestService.getRequestHistory(submitted.getRequestId());
        assertEquals(4, history.size());
        assertEquals(HistoryActionType.REVISION_REQUESTED, history.get(1).getActionType());
        assertEquals(HistoryActionType.UPDATED, history.get(2).getActionType());
        assertEquals(HistoryActionType.RESUBMITTED, history.get(3).getActionType());
    }

    @Test
    void declineWorkflowValidatesPredefinedAndCustomOtherReason() throws Exception {
        SessionManager.setCurrentUser(studentUser);
        EventRequest req = requestService.submitRequest(validRequest());

        SessionManager.setCurrentUser(adminUser);
        // Invalid reason ID rejected
        assertThrows(IllegalArgumentException.class,
                () -> requestService.declineRequest(req.getRequestId(), 999L, null, "Nope"));

        // "Other" reason (ID 2) requires custom text
        assertThrows(IllegalArgumentException.class,
                () -> requestService.declineRequest(req.getRequestId(), 2L, "   ", "Note"));

        // Valid decline with Other + custom text succeeds
        EventRequest declined = requestService.declineRequest(
                req.getRequestId(), 2L, "Overlaps with university convocation", "Try next week.");
        assertEquals(RequestStatus.DECLINED, declined.getRequestStatus());
        assertEquals(2L, declined.getDeclineReasonId());
        assertEquals("Overlaps with university convocation", declined.getCustomDeclineReason());
        assertNull(declined.getResultingEventId());

        // Cannot decline again or approve declined request
        assertThrows(IllegalStateException.class,
                () -> requestService.approveRequest(req.getRequestId(), "Late approve"));
    }

    @Test
    void organizerPermissionsAreEventScopedAndRevocationTakesEffectImmediately() throws Exception {
        SessionManager.setCurrentUser(studentUser);
        EventRequest req = requestService.submitRequest(validRequest());

        SessionManager.setCurrentUser(adminUser);
        EventRequest approved = requestService.approveRequest(req.getRequestId(), "Approved");
        long eventId = approved.getResultingEventId();

        // Assign organizer requires admin
        SessionManager.setCurrentUser(studentUser);
        assertThrows(SecurityException.class,
                () -> organizerService.assignOrganizer(eventId, otherUser.getUserId()));
        assertThrows(SecurityException.class,
                () -> organizerService.revokeOrganizer(eventId, studentUser.getUserId()));
        assertThrows(SecurityException.class,
                () -> organizerService.reassignOrganizer(eventId, studentUser.getUserId(), otherUser.getUserId()));

        // Student (active organizer) has access to own event, blocked from other events
        assertEquals(studentUser.getUserId(), organizerService.requireEventAccess(eventId).getUserId());
        assertThrows(SecurityException.class, () -> organizerService.requireEventAccess(eventId + 50));

        // Other user does NOT have access before assignment
        SessionManager.setCurrentUser(otherUser);
        assertThrows(SecurityException.class, () -> organizerService.requireEventAccess(eventId));

        // Admin cannot assign inactive user or reassign to same user
        SessionManager.setCurrentUser(adminUser);
        assertThrows(IllegalArgumentException.class,
                () -> organizerService.assignOrganizer(eventId, inactiveUser.getUserId()));
        assertThrows(IllegalArgumentException.class,
                () -> organizerService.reassignOrganizer(eventId, studentUser.getUserId(), studentUser.getUserId()));

        // Reassign from studentUser -> otherUser
        organizerService.reassignOrganizer(eventId, studentUser.getUserId(), otherUser.getUserId());

        // Revoked student loses access IMMEDIATELY
        SessionManager.setCurrentUser(studentUser);
        assertFalse(organizerService.isActiveOrganizer(eventId, studentUser.getUserId()));
        assertThrows(SecurityException.class, () -> organizerService.requireEventAccess(eventId));

        // New organizer gains access immediately
        SessionManager.setCurrentUser(otherUser);
        assertTrue(organizerService.isActiveOrganizer(eventId, otherUser.getUserId()));
        assertEquals(otherUser.getUserId(), organizerService.requireEventAccess(eventId).getUserId());
    }

    @Test
    void nonAdminOrganizersAreBlockedFromGlobalAdminServices() {
        LocationManager locationManager = new LocationManager();
        UserManager userManager = new UserManager();
        ReportManager reportManager = new ReportManager();
        EventManager eventManager = new EventManager();
        TicketTypeManager ticketManager = new TicketTypeManager();
        RegistrationManager registrationManager = new RegistrationManager();
        GuestManager guestManager = new GuestManager();
        AttendanceManager attendanceManager = new AttendanceManager();

        // Standard user/organizer role cannot perform Super Admin operations
        SessionManager.setCurrentUser(otherUser);
        assertThrows(SecurityException.class, locationManager::getAllLocations);
        assertThrows(SecurityException.class, () -> locationManager.setLocationActive(1L, false));
        assertThrows(SecurityException.class, userManager::listAllUsers);
        assertThrows(SecurityException.class, () -> userManager.setAccountStatus(101L, "INACTIVE"));
        assertThrows(SecurityException.class, () -> reportManager.getOverallTotals(100L));
        assertThrows(SecurityException.class, () -> reportManager.getEventRegistrationAndAttendanceReport(100L));
        assertThrows(SecurityException.class, eventManager::getAllEvents);
        assertThrows(SecurityException.class, () -> registrationManager.getRegistrationsForOrganizer(null, null));
        assertThrows(SecurityException.class, () -> guestManager.searchGuests(null, null));

        // Unauthenticated blocked everywhere
        SessionManager.clearSession();
        TicketType sampleTicket = new TicketType(1L, "VIP", null, java.math.BigDecimal.TEN, 10);
        assertThrows(SecurityException.class, () -> ticketManager.createTicketType(sampleTicket));
        assertThrows(SecurityException.class, () -> attendanceManager.getEventAttendance(1L));
    }

    private Person makePerson(long id, String name, String email, UserRole role, String status) {
        Organizer p = new Organizer();
        p.setUserId(id);
        p.setFullName(name);
        p.setEmail(email);
        p.setRole(role);
        p.setAccountStatus(status);
        return p;
    }

    private EventRequest validRequest() {
        EventRequest req = new EventRequest();
        req.setTitle("AI Robotics Symposium");
        req.setCategory("Academic");
        req.setDescription("Annual symposium on embedded robotics and autonomous control.");
        req.setObjectives("Showcase student prototypes and host industry talks.");
        req.setEventType("Symposium");
        req.setTargetAudience("Engineering Students");
        req.setExpectedParticipants(120);
        LocalDateTime start = LocalDateTime.now().plusDays(14).withHour(9).withMinute(0);
        req.setStartDateTime(start);
        req.setEndDateTime(start.plusHours(4));
        req.setLocationId(1L);
        req.setRequesterContact("+251-900-000000");
        req.setRequiresTickets(true);
        req.setRegistrationNeeded(true);
        req.setRequestedCapacity(120);
        return req;
    }

    // --- Lightweight in-memory test doubles ---

    private static class FakeLocationDAO extends CampusLocationDAO {
        private final Map<Long, CampusLocation> locations = new LinkedHashMap<>();

        FakeLocationDAO() {
            locations.put(1L, new CampusLocation(1L, null, "Main Auditorium", "HALL", null,
                    "Main Hall", true, LocalDateTime.now(), "Main Auditorium"));
            locations.put(99L, new CampusLocation(99L, null, "Closed Lab", "ROOM", null,
                    "Inactive", false, LocalDateTime.now(), "Closed Lab"));
        }

        @Override
        public CampusLocation getLocationById(long locationId) {
            return locations.get(locationId);
        }
    }

    private static class FakeUserDAO extends UserDAO {
        private final Map<Long, Person> users = new LinkedHashMap<>();

        void seed(Person... people) {
            for (Person p : people) {
                users.put(p.getUserId(), p);
            }
        }

        @Override
        public Person findById(long userId) {
            return users.get(userId);
        }
    }

    private static class FakeEventDAO extends EventDAO {
        private final Map<Long, Event> events = new LinkedHashMap<>();
        private long nextEventId = 500L;

        long insertDraftEvent(Event e) {
            long id = nextEventId++;
            e.setEventId(id);
            events.put(id, e);
            return id;
        }

        @Override
        public Event getEventById(long eventId) {
            return events.get(eventId);
        }
    }

    private static class FakeEventOrganizerDAO extends EventOrganizerDAO {
        private final List<EventOrganizer> rows = new ArrayList<>();
        private long nextAssignId = 1L;

        @Override
        public boolean isActiveOrganizer(long eventId, long userId) {
            return rows.stream().anyMatch(r -> r.getEventId() == eventId && r.getUserId() == userId && r.isActive());
        }

        @Override
        public void assignOrganizer(long eventId, long userId, long assignedBy) {
            if (isActiveOrganizer(eventId, userId)) {
                return;
            }
            EventOrganizer eo = new EventOrganizer();
            eo.setAssignmentId(nextAssignId++);
            eo.setEventId(eventId);
            eo.setUserId(userId);
            eo.setAssignedBy(assignedBy);
            eo.setActive(true);
            eo.setAssignedAt(LocalDateTime.now());
            rows.add(eo);
        }

        @Override
        public boolean revokeOrganizer(long eventId, long userId, long actorId) {
            boolean found = false;
            for (EventOrganizer eo : rows) {
                if (eo.getEventId() == eventId && eo.getUserId() == userId && eo.isActive()) {
                    eo.setActive(false);
                    eo.setRevokedAt(LocalDateTime.now());
                    found = true;
                }
            }
            return found;
        }

        @Override
        public void reassignOrganizer(long eventId, long oldUserId, long newUserId, long actorId) {
            if (!revokeOrganizer(eventId, oldUserId, actorId)) {
                throw new IllegalArgumentException("Previous user is not an active organizer for this event.");
            }
            assignOrganizer(eventId, newUserId, actorId);
        }

        @Override
        public List<EventOrganizer> getOrganizersForEvent(long eventId) {
            return rows.stream().filter(r -> r.getEventId() == eventId).toList();
        }

        @Override
        public List<OrganizedEventSummary> getOrganizedEventsForUser(long userId) {
            return List.of();
        }
    }

    private static class FakeEventRequestDAO extends EventRequestDAO {
        private final FakeEventOrganizerDAO organizerDAO;
        private final FakeEventDAO eventDAO;
        private final FakeLocationDAO locationDAO;
        private final Map<Long, EventRequest> requests = new LinkedHashMap<>();
        private final Map<Long, List<EventRequestHistory>> historyMap = new LinkedHashMap<>();
        private final Map<Long, DeclineReason> reasons = new LinkedHashMap<>();
        private long nextReqId = 1L;
        private long nextHistId = 1L;

        FakeEventRequestDAO(FakeEventOrganizerDAO organizerDAO, FakeEventDAO eventDAO, FakeLocationDAO locationDAO) {
            this.organizerDAO = organizerDAO;
            this.eventDAO = eventDAO;
            this.locationDAO = locationDAO;
            reasons.put(1L, new DeclineReason(1L, "SCHEDULE_CONFLICT", "Schedule conflict with existing campus event", false, true));
            reasons.put(2L, new DeclineReason(2L, "OTHER", "Other", true, true));
        }

        @Override
        public List<DeclineReason> getActiveDeclineReasons() {
            return reasons.values().stream().filter(DeclineReason::isActive).toList();
        }

        @Override
        public DeclineReason getDeclineReasonById(long reasonId) {
            return reasons.get(reasonId);
        }

        @Override
        public EventRequest submitRequest(EventRequest request, long actorId) {
            long id = nextReqId++;
            request.setRequestId(id);
            request.setRequestStatus(RequestStatus.PENDING);
            request.setSubmittedAt(LocalDateTime.now());
            CampusLocation loc = locationDAO.getLocationById(request.getLocationId());
            request.setLocationName(loc != null ? loc.getLocationName() : null);
            requests.put(id, request);
            addHistory(id, actorId, HistoryActionType.SUBMITTED, "Submitted");
            return request;
        }

        @Override
        public EventRequest reviseAndResubmitRequest(EventRequest request, long actorId) {
            EventRequest existing = requests.get(request.getRequestId());
            if (existing == null) {
                throw new IllegalArgumentException("Event request not found.");
            }
            if (existing.getRequestStatus() != RequestStatus.REVISION_REQUESTED) {
                throw new IllegalStateException("Only REVISION_REQUESTED can be revised.");
            }
            request.setRequestStatus(RequestStatus.PENDING);
            requests.put(request.getRequestId(), request);
            addHistory(request.getRequestId(), actorId, HistoryActionType.UPDATED, "Updated");
            addHistory(request.getRequestId(), actorId, HistoryActionType.RESUBMITTED, "Resubmitted");
            return request;
        }

        @Override
        public EventRequest approveRequestTransactional(long requestId, long adminId, String comments) {
            EventRequest req = requests.get(requestId);
            if (req == null) {
                throw new IllegalArgumentException("Not found");
            }
            if (req.getRequestStatus() != RequestStatus.PENDING || req.getResultingEventId() != null) {
                throw new IllegalStateException("Already processed");
            }
            Event ev = new Event();
            ev.setOrganizerId(req.getRequesterId());
            ev.setTitle(req.getTitle());
            ev.setDescription(req.getDescription());
            ev.setCategory(req.getCategory());
            ev.setStartDateTime(req.getStartDateTime());
            ev.setEndDateTime(req.getEndDateTime());
            ev.setCapacity(req.getRequestedCapacity() != null ? req.getRequestedCapacity() : req.getExpectedParticipants());
            ev.setEventStatus(EventStatus.DRAFT);
            long eventId = eventDAO.insertDraftEvent(ev);

            organizerDAO.assignOrganizer(eventId, req.getRequesterId(), adminId);
            req.setRequestStatus(RequestStatus.APPROVED);
            req.setReviewedBy(adminId);
            req.setReviewedAt(LocalDateTime.now());
            req.setReviewComments(comments);
            req.setResultingEventId(eventId);
            addHistory(requestId, adminId, HistoryActionType.APPROVED, comments);
            addHistory(requestId, adminId, HistoryActionType.ORGANIZER_ASSIGNED, "Assigned requester");
            return req;
        }

        @Override
        public EventRequest declineRequestTransactional(long requestId, long adminId, long reasonId,
                                                        String customReason, String comments) {
            EventRequest req = requests.get(requestId);
            if (req == null) {
                throw new IllegalArgumentException("Not found");
            }
            if (req.getRequestStatus() != RequestStatus.PENDING && req.getRequestStatus() != RequestStatus.REVISION_REQUESTED) {
                throw new IllegalStateException("Invalid state for decline");
            }
            req.setRequestStatus(RequestStatus.DECLINED);
            req.setReviewedBy(adminId);
            req.setReviewedAt(LocalDateTime.now());
            req.setDeclineReasonId(reasonId);
            req.setCustomDeclineReason(customReason);
            req.setReviewComments(comments);
            addHistory(requestId, adminId, HistoryActionType.DECLINED, comments);
            return req;
        }

        @Override
        public EventRequest requestRevisionTransactional(long requestId, long adminId, String comments) {
            EventRequest req = requests.get(requestId);
            if (req == null) {
                throw new IllegalArgumentException("Not found");
            }
            if (req.getRequestStatus() != RequestStatus.PENDING) {
                throw new IllegalStateException("Only PENDING can request revision");
            }
            req.setRequestStatus(RequestStatus.REVISION_REQUESTED);
            req.setReviewedBy(adminId);
            req.setReviewedAt(LocalDateTime.now());
            req.setReviewComments(comments);
            addHistory(requestId, adminId, HistoryActionType.REVISION_REQUESTED, comments);
            return req;
        }

        @Override
        public EventRequest getRequestById(long requestId) {
            return requests.get(requestId);
        }

        @Override
        public List<EventRequest> getRequestsByRequester(long requesterId) {
            return requests.values().stream().filter(r -> r.getRequesterId() == requesterId).toList();
        }

        @Override
        public List<EventRequest> getRequestsForAdmin(RequestStatus statusFilter, String searchQuery) {
            return requests.values().stream()
                    .filter(r -> statusFilter == null || r.getRequestStatus() == statusFilter)
                    .toList();
        }

        @Override
        public RequestCounts getRequestCounts() {
            int p = 0, r = 0, a = 0, d = 0;
            for (EventRequest req : requests.values()) {
                switch (req.getRequestStatus()) {
                    case PENDING -> p++;
                    case REVISION_REQUESTED -> r++;
                    case APPROVED -> a++;
                    case DECLINED -> d++;
                }
            }
            return new RequestCounts(requests.size(), p, a, d, r);
        }

        @Override
        public List<EventRequestHistory> getHistoryForRequest(long requestId) {
            return historyMap.getOrDefault(requestId, List.of());
        }

        private void addHistory(long requestId, long actorId, HistoryActionType type, String comments) {
            historyMap.computeIfAbsent(requestId, k -> new ArrayList<>())
                    .add(new EventRequestHistory(nextHistId++, requestId, actorId, "Actor #" + actorId,
                            type, comments, LocalDateTime.now()));
        }
    }
}
