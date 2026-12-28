package com.sit.campusevents.services;

import com.sit.campusevents.dao.CampusLocationDAO;
import com.sit.campusevents.dao.EventDAO;
import com.sit.campusevents.dao.EventDAO.EventDetails;
import com.sit.campusevents.dao.EventOrganizerDAO;
import com.sit.campusevents.dao.EventRequestDAO;
import com.sit.campusevents.dao.TicketTypeDAO;
import com.sit.campusevents.dao.UserDAO;
import com.sit.campusevents.models.Event;
import com.sit.campusevents.models.EventStatus;
import com.sit.campusevents.models.Person;
import com.sit.campusevents.models.UserRole;
import com.sit.campusevents.utils.ValidationUtil;

import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class EventManager {

    private final EventDAO eventDAO = new EventDAO();
    private final CampusLocationDAO locationDAO = new CampusLocationDAO();
    private final UserDAO userDAO = new UserDAO();
    private final EventOrganizerDAO eventOrganizerDAO = new EventOrganizerDAO();
    private final EventRequestDAO eventRequestDAO = new EventRequestDAO();
    private final TicketTypeDAO ticketTypeDAO = new TicketTypeDAO();
    private final EventOrganizerService organizerService = new EventOrganizerService();

    // Create and save a new event (Super Admin direct creation)
    public void createEvent(Event event) throws SQLException {
        SessionManager.requireAdmin();
        validateEvent(event, null);
        eventDAO.saveEvent(event);
    }

    public void updateEvent(Event event) throws SQLException {
        if (event == null || event.getEventId() <= 0) {
            throw new IllegalArgumentException("Valid event ID is required.");
        }
        organizerService.requireEventAccess(event.getEventId());
        validateEvent(event, event.getEventId());
        eventDAO.updateEvent(event);
    }

    public boolean changeEventStatus(long eventId, EventStatus newStatus) throws SQLException {
        if (eventId <= 0 || newStatus == null) {
            throw new IllegalArgumentException("Valid event ID and status are required.");
        }
        organizerService.requireEventAccess(eventId);
        Event existing = eventDAO.getEventById(eventId);
        if (existing == null) {
            throw new IllegalArgumentException("Event not found.");
        }
        validateStatusTransition(existing.getEventStatus(), newStatus);
        if (newStatus == EventStatus.PUBLISHED) {
            validatePublishRequirements(existing);
            String overlapMsg = eventDAO.findOverlappingEventMessage(
                    existing.getLocationIds(),
                    existing.getStartDateTime(),
                    existing.getEndDateTime(),
                    existing.getEventId()
            );
            if (overlapMsg != null) {
                throw new IllegalStateException(overlapMsg);
            }
        }
        return eventDAO.updateEventStatus(eventId, newStatus);
    }

    private void validatePublishRequirements(Event event) throws SQLException {
        if (event.getTitle() == null || event.getTitle().isBlank()) {
            throw new IllegalStateException("Event title is required before announcing.");
        }
        if (event.getDescription() == null || event.getDescription().isBlank()) {
            throw new IllegalStateException("Event description is required before announcing.");
        }
        if (event.getStartDateTime() == null || event.getEndDateTime() == null
                || event.getRegistrationDeadline() == null
                || !event.getEndDateTime().isAfter(event.getStartDateTime())
                || event.getRegistrationDeadline().isAfter(event.getStartDateTime())) {
            throw new IllegalStateException("Valid event schedule and registration deadline are required before announcing.");
        }
        if (event.getLocationIds() == null || event.getLocationIds().isEmpty()
                || !locationDAO.allLocationsExistAndActive(event.getLocationIds())) {
            throw new IllegalStateException("At least one active campus venue is required before announcing.");
        }
        if (event.getCapacity() < 1) {
            throw new IllegalStateException("Event capacity must be at least 1 before announcing.");
        }
        if (eventRequestDAO.isTicketRequiredForApprovedEvent(event.getEventId())
                && ticketTypeDAO.getTicketTypesByEvent(event.getEventId()).isEmpty()) {
            throw new IllegalStateException("Create at least one ticket type before announcing this ticketed event.");
        }
    }

    private void validateStatusTransition(EventStatus current, EventStatus target) {
        if (current == target) {
            return;
        }
        if (current == EventStatus.COMPLETED) {
            throw new IllegalStateException("A Completed event cannot change status.");
        }
        if (current == EventStatus.CANCELLED) {
            throw new IllegalStateException("A Cancelled event cannot change status.");
        }
        if (current == EventStatus.DRAFT && target == EventStatus.COMPLETED) {
            throw new IllegalStateException("A Draft event must be announced before it can be marked Completed.");
        }
    }

    public List<Event> getAllEvents() throws SQLException {
        SessionManager.requireAdmin();
        return eventDAO.getAllEvents();
    }

    public List<Event> getOrganizerEvents(long organizerId, String searchQuery, EventStatus statusFilter) throws SQLException {
        Person current = SessionManager.requireLoggedIn();
        if (current.getRole() == UserRole.ADMIN) {
            return eventDAO.searchOrganizerEvents(organizerId, searchQuery, statusFilter);
        }
        return eventOrganizerDAO.getManagedEventsAsEvents(current.getUserId(), searchQuery, statusFilter);
    }

    public Event getEventByIdForOrganizer(long eventId) throws SQLException {
        organizerService.requireEventAccess(eventId);
        return eventDAO.getEventById(eventId);
    }

    public EventDetails getEventDetails(long eventId) throws SQLException {
        if (eventId <= 0) {
            throw new IllegalArgumentException("Valid event ID is required.");
        }
        organizerService.requireEventAccess(eventId);
        return eventDAO.getEventDetails(eventId);
    }

    // Student / public browsing: PUBLISHED events only
    public List<Event> getPublishedEvents(String searchQuery, String category) throws SQLException {
        return eventDAO.getPublishedEvents(searchQuery, category);
    }

    public Event getPublishedEventById(long eventId) throws SQLException {
        Event event = eventDAO.getEventById(eventId);
        if (event == null || event.getEventStatus() != EventStatus.PUBLISHED) {
            return null;
        }
        return event;
    }

    public boolean isRegistrationOpen(Event event) {
        if (event == null) {
            return false;
        }
        LocalDateTime now = LocalDateTime.now();
        return event.getEventStatus() == EventStatus.PUBLISHED
                && !now.isAfter(event.getRegistrationDeadline())
                && now.isBefore(event.getEndDateTime());
    }

    // Validate event information before saving
    private void validateEvent(Event event, Long excludeEventId) throws SQLException {
        if (event == null) {
            throw new IllegalArgumentException("Event information is required.");
        }

        if (event.getOrganizerId() <= 0) {
            throw new IllegalArgumentException("A valid organizer is required.");
        }
        Person organizer = userDAO.findById(event.getOrganizerId());
        boolean isAdminOrRole = organizer != null && organizer.isActive()
                && organizer.getRole() != null && organizer.getRole().isOrganizerRole();
        boolean isAssignedOrganizer = organizer != null && organizer.isActive()
                && excludeEventId != null
                && eventOrganizerDAO.isActiveOrganizer(excludeEventId, organizer.getUserId());
        if (!isAdminOrRole && !isAssignedOrganizer) {
            throw new IllegalArgumentException("Organizer reference is invalid or inactive.");
        }

        if (event.getTitle() == null || event.getTitle().trim().isEmpty()) {
            throw new IllegalArgumentException("Event title is required.");
        }
        if (event.getTitle().trim().length() > 150) {
            throw new IllegalArgumentException("Event title cannot exceed 150 characters.");
        }

        if (event.getStartDateTime() == null
                || event.getEndDateTime() == null
                || event.getRegistrationDeadline() == null) {
            throw new IllegalArgumentException("All event dates are required.");
        }

        if (!event.getEndDateTime().isAfter(event.getStartDateTime())) {
            throw new IllegalArgumentException("Event end time must be after its start time.");
        }

        if (event.getRegistrationDeadline().isAfter(event.getStartDateTime())) {
            throw new IllegalArgumentException("Registration deadline cannot be after the event starts.");
        }

        if (event.getCapacity() < 1) {
            throw new IllegalArgumentException("Event capacity must be at least 1.");
        }

        event.setCategory(ValidationUtil.requireText(event.getCategory(), "Event category", 80));

        List<Long> locationIds = event.getLocationIds();
        if (locationIds == null || locationIds.isEmpty()) {
            throw new IllegalArgumentException("Select at least one SIT campus location.");
        }

        Set<Long> uniqueLocations = new HashSet<>();
        for (Long locationId : locationIds) {
            if (locationId == null || locationId <= 0) {
                throw new IllegalArgumentException("Invalid campus location selected.");
            }
            if (!uniqueLocations.add(locationId)) {
                throw new IllegalArgumentException("The same campus location cannot be selected twice.");
            }
        }

        if (!locationDAO.allLocationsExistAndActive(locationIds)) {
            throw new IllegalArgumentException("One or more selected campus locations are inactive or invalid.");
        }

        if (event.getEventStatus() == null) {
            event.setEventStatus(EventStatus.DRAFT);
        }

        if (excludeEventId == null && event.getEventStatus() == EventStatus.PUBLISHED
                && event.getEndDateTime().isBefore(LocalDateTime.now())) {
            throw new IllegalArgumentException("Cannot announce a new event whose schedule is already in the past.");
        }

        if (event.getEventStatus() != EventStatus.CANCELLED) {
            String overlapMsg = eventDAO.findOverlappingEventMessage(
                    locationIds,
                    event.getStartDateTime(),
                    event.getEndDateTime(),
                    excludeEventId
            );
            if (overlapMsg != null) {
                throw new IllegalArgumentException(overlapMsg);
            }
        }

        event.setTitle(event.getTitle().trim());
    }
}
