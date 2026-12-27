package com.sit.campusevents.services;

import com.sit.campusevents.dao.CampusLocationDAO;
import com.sit.campusevents.dao.EventRequestDAO;
import com.sit.campusevents.dao.EventRequestDAO.RequestCounts;
import com.sit.campusevents.models.CampusLocation;
import com.sit.campusevents.models.DeclineReason;
import com.sit.campusevents.models.EventRequest;
import com.sit.campusevents.models.EventRequestHistory;
import com.sit.campusevents.models.Person;
import com.sit.campusevents.models.RequestStatus;
import com.sit.campusevents.models.UserRole;
import com.sit.campusevents.utils.ValidationUtil;

import java.sql.SQLException;
import java.util.List;

/**
 * Business logic and authorization for user event creation requests and admin review workflows.
 */
public class EventRequestService {

    private final EventRequestDAO requestDAO;
    private final CampusLocationDAO locationDAO;

    public EventRequestService() {
        this(new EventRequestDAO(), new CampusLocationDAO());
    }

    public EventRequestService(EventRequestDAO requestDAO, CampusLocationDAO locationDAO) {
        this.requestDAO = requestDAO;
        this.locationDAO = locationDAO;
    }

    public EventRequest submitRequest(EventRequest request) throws SQLException {
        Person current = SessionManager.requireLoggedIn();
        if (current.getRole() == UserRole.ADMIN) {
            throw new SecurityException("Super Admins create events directly; requests are for users/students.");
        }
        // Always derive requester identity from the authenticated session, never UI input
        String sessionName = ValidationUtil.validatePersonName(current.getFullName(), "Requester name");
        request.setRequesterId(current.getUserId());
        request.setRequesterName(sessionName);
        request.setRequesterEmail(ValidationUtil.validateEmail(current.getEmail(), "Requester email", true));

        validateRequestFields(request);
        return requestDAO.submitRequest(request, current.getUserId());
    }

    public EventRequest reviseAndResubmitRequest(EventRequest request) throws SQLException {
        Person current = SessionManager.requireLoggedIn();
        if (request == null || request.getRequestId() <= 0) {
            throw new IllegalArgumentException("Valid request ID is required.");
        }
        EventRequest existing = requestDAO.getRequestById(request.getRequestId());
        if (existing == null) {
            throw new IllegalArgumentException("Event request not found.");
        }
        if (existing.getRequesterId() != current.getUserId()) {
            throw new SecurityException("Access denied: you can only revise your own event requests.");
        }
        if (existing.getRequestStatus() != RequestStatus.REVISION_REQUESTED) {
            throw new IllegalStateException("Only requests with REVISION_REQUESTED status can be revised.");
        }

        String sessionName = ValidationUtil.validatePersonName(current.getFullName(), "Requester name");
        request.setRequesterId(current.getUserId());
        request.setRequesterName(sessionName);
        request.setRequesterEmail(ValidationUtil.validateEmail(current.getEmail(), "Requester email", true));
        validateRequestFields(request);

        return requestDAO.reviseAndResubmitRequest(request, current.getUserId());
    }

    public List<EventRequest> getMyRequests() throws SQLException {
        Person current = SessionManager.requireLoggedIn();
        return requestDAO.getRequestsByRequester(current.getUserId());
    }

    public EventRequest getRequestDetails(long requestId) throws SQLException {
        Person current = SessionManager.requireLoggedIn();
        if (requestId <= 0) {
            throw new IllegalArgumentException("Valid request ID is required.");
        }
        EventRequest request = requestDAO.getRequestById(requestId);
        if (request == null) {
            return null;
        }
        if (current.getRole() != UserRole.ADMIN && request.getRequesterId() != current.getUserId()) {
            throw new SecurityException("Access denied: you can only view your own requests.");
        }
        return request;
    }

    public List<EventRequestHistory> getRequestHistory(long requestId) throws SQLException {
        Person current = SessionManager.requireLoggedIn();
        EventRequest request = requestDAO.getRequestById(requestId);
        if (request == null) {
            throw new IllegalArgumentException("Event request not found.");
        }
        if (current.getRole() != UserRole.ADMIN && request.getRequesterId() != current.getUserId()) {
            throw new SecurityException("Access denied: you can only view history for your own requests.");
        }
        return requestDAO.getHistoryForRequest(requestId);
    }

    public List<EventRequest> getAdminRequests(RequestStatus statusFilter, String searchQuery) throws SQLException {
        SessionManager.requireAdmin();
        return requestDAO.getRequestsForAdmin(statusFilter, searchQuery);
    }

    public RequestCounts getAdminRequestCounts() throws SQLException {
        SessionManager.requireAdmin();
        return requestDAO.getRequestCounts();
    }

    public List<DeclineReason> getActiveDeclineReasons() throws SQLException {
        SessionManager.requireLoggedIn();
        return requestDAO.getActiveDeclineReasons();
    }

    public EventRequest approveRequest(long requestId, String comments) throws SQLException {
        Person admin = SessionManager.requireAdmin();
        if (requestId <= 0) {
            throw new IllegalArgumentException("Valid request ID is required.");
        }
        String cleanComments = trimToNull(comments);
        return requestDAO.approveRequestTransactional(requestId, admin.getUserId(), cleanComments);
    }

    public EventRequest declineRequest(
            long requestId,
            long reasonId,
            String customReason,
            String comments
    ) throws SQLException {
        Person admin = SessionManager.requireAdmin();
        if (requestId <= 0) {
            throw new IllegalArgumentException("Valid request ID is required.");
        }
        if (reasonId <= 0) {
            throw new IllegalArgumentException("Please select a decline reason.");
        }
        DeclineReason reason = requestDAO.getDeclineReasonById(reasonId);
        if (reason == null || !reason.isActive()) {
            throw new IllegalArgumentException("Selected decline reason is invalid.");
        }
        String cleanCustom = trimToNull(customReason);
        if (reason.isRequiresCustomText() && cleanCustom == null) {
            throw new IllegalArgumentException("Please provide a custom reason when 'Other' is selected.");
        }
        if (cleanCustom != null && cleanCustom.length() > 255) {
            throw new IllegalArgumentException("Custom decline reason cannot exceed 255 characters.");
        }
        return requestDAO.declineRequestTransactional(
                requestId, admin.getUserId(), reasonId, cleanCustom, trimToNull(comments));
    }

    public EventRequest requestRevision(long requestId, String comments) throws SQLException {
        Person admin = SessionManager.requireAdmin();
        if (requestId <= 0) {
            throw new IllegalArgumentException("Valid request ID is required.");
        }
        String cleanComments = trimToNull(comments);
        if (cleanComments == null) {
            throw new IllegalArgumentException("Revision comments are required.");
        }
        return requestDAO.requestRevisionTransactional(requestId, admin.getUserId(), cleanComments);
    }

    private void validateRequestFields(EventRequest req) throws SQLException {
        if (req == null) {
            throw new IllegalArgumentException("Event request data is required.");
        }
        req.setTitle(requireText(req.getTitle(), "Event title", 150));
        req.setCategory(requireText(req.getCategory(), "Category", 80));
        req.setDescription(requireText(req.getDescription(), "Description", 5000));
        req.setObjectives(requireText(req.getObjectives(), "Objectives", 5000));
        req.setEventType(requireText(req.getEventType(), "Event type", 80));
        req.setTargetAudience(requireText(req.getTargetAudience(), "Target audience", 150));

        if (req.getExpectedParticipants() < 1) {
            throw new IllegalArgumentException("Expected participants must be at least 1.");
        }
        if (req.getStartDateTime() == null || req.getEndDateTime() == null) {
            throw new IllegalArgumentException("Start and end date/time are required.");
        }
        if (!req.getEndDateTime().isAfter(req.getStartDateTime())) {
            throw new IllegalArgumentException("End date/time must be after start date/time.");
        }
        if (req.getLocationId() <= 0) {
            throw new IllegalArgumentException("Please select a valid campus venue.");
        }
        CampusLocation location = locationDAO.getLocationById(req.getLocationId());
        if (location == null || !location.isActive()) {
            throw new IllegalArgumentException("Selected campus venue does not exist or is inactive.");
        }

        if (req.getRequestedCapacity() != null && req.getRequestedCapacity() < 1) {
            throw new IllegalArgumentException("Requested capacity must be at least 1.");
        }

        req.setRequesterContact(ValidationUtil.validateAndNormalizePhone(
                req.getRequesterContact(), "Contact phone", false));
        req.setVenueType(trimMax(req.getVenueType(), 80, "Venue type"));
        req.setAlternativeVenue(trimMax(req.getAlternativeVenue(), 150, "Alternative venue"));
        req.setVenueNeeds(trimToNull(req.getVenueNeeds()));
        req.setOrganizingClub(trimMax(req.getOrganizingClub(), 150, "Organizing club"));
        req.setExtraContact(trimMax(req.getExtraContact(), 150, "Extra contact"));
        req.setEquipmentNeeds(trimToNull(req.getEquipmentNeeds()));
        req.setTechnicalNeeds(trimToNull(req.getTechnicalNeeds()));
        req.setSpecialArrangements(trimToNull(req.getSpecialArrangements()));
        req.setNotes(trimToNull(req.getNotes()));
    }

    private String requireText(String val, String label, int maxLen) {
        String clean = trimToNull(val);
        if (clean == null) {
            throw new IllegalArgumentException(label + " is required.");
        }
        if (clean.length() > maxLen) {
            throw new IllegalArgumentException(label + " cannot exceed " + maxLen + " characters.");
        }
        return clean;
    }

    private String trimMax(String val, int maxLen, String label) {
        String clean = trimToNull(val);
        if (clean != null && clean.length() > maxLen) {
            throw new IllegalArgumentException(label + " cannot exceed " + maxLen + " characters.");
        }
        return clean;
    }

    private String trimToNull(String val) {
        if (val == null) {
            return null;
        }
        String trimmed = val.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
