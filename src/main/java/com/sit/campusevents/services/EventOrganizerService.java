package com.sit.campusevents.services;

import com.sit.campusevents.dao.EventDAO;
import com.sit.campusevents.dao.EventOrganizerDAO;
import com.sit.campusevents.dao.EventOrganizerDAO.OrganizedEventSummary;
import com.sit.campusevents.dao.UserDAO;
import com.sit.campusevents.models.Event;
import com.sit.campusevents.models.EventOrganizer;
import com.sit.campusevents.models.Person;
import com.sit.campusevents.models.UserRole;

import java.sql.SQLException;
import java.util.List;

/**
 * Manages event-scoped organizer assignments and enforces event-level authorization.
 */
public class EventOrganizerService {

    private final EventOrganizerDAO organizerDAO;
    private final EventDAO eventDAO;
    private final UserDAO userDAO;

    public EventOrganizerService() {
        this(new EventOrganizerDAO(), new EventDAO(), new UserDAO());
    }

    public EventOrganizerService(EventOrganizerDAO organizerDAO, EventDAO eventDAO, UserDAO userDAO) {
        this.organizerDAO = organizerDAO;
        this.eventDAO = eventDAO;
        this.userDAO = userDAO;
    }

    /**
     * Grants access if the current session is Super Admin (ADMIN) or an active organizer for eventId.
     */
    public Person requireEventAccess(long eventId) throws SQLException {
        Person current = SessionManager.requireLoggedIn();
        if (eventId <= 0) {
            throw new IllegalArgumentException("Valid event ID is required.");
        }
        if (current.getRole() == UserRole.ADMIN) {
            return current;
        }
        if (!organizerDAO.isActiveOrganizer(eventId, current.getUserId())) {
            throw new SecurityException("Access denied: you are not an active organizer for event #" + eventId + ".");
        }
        return current;
    }

    public boolean isActiveOrganizer(long eventId, long userId) throws SQLException {
        if (eventId <= 0 || userId <= 0) {
            return false;
        }
        return organizerDAO.isActiveOrganizer(eventId, userId);
    }

    public void assignOrganizer(long eventId, long userId) throws SQLException {
        Person admin = SessionManager.requireAdmin();
        if (eventId <= 0 || userId <= 0) {
            throw new IllegalArgumentException("Valid event ID and user ID are required.");
        }
        Event event = eventDAO.getEventById(eventId);
        if (event == null) {
            throw new IllegalArgumentException("Event not found.");
        }
        Person target = userDAO.findById(userId);
        if (target == null || !target.isActive()) {
            throw new IllegalArgumentException("Target user does not exist or is inactive.");
        }
        organizerDAO.assignOrganizer(eventId, userId, admin.getUserId());
    }

    public boolean revokeOrganizer(long eventId, long userId) throws SQLException {
        Person admin = SessionManager.requireAdmin();
        if (eventId <= 0 || userId <= 0) {
            throw new IllegalArgumentException("Valid event ID and user ID are required.");
        }
        return organizerDAO.revokeOrganizer(eventId, userId, admin.getUserId());
    }

    public void reassignOrganizer(long eventId, long oldUserId, long newUserId) throws SQLException {
        Person admin = SessionManager.requireAdmin();
        if (eventId <= 0 || oldUserId <= 0 || newUserId <= 0) {
            throw new IllegalArgumentException("Valid event, previous organizer, and new organizer IDs are required.");
        }
        if (oldUserId == newUserId) {
            throw new IllegalArgumentException("New organizer must be a different user.");
        }
        Person target = userDAO.findById(newUserId);
        if (target == null || !target.isActive()) {
            throw new IllegalArgumentException("New organizer does not exist or is inactive.");
        }
        organizerDAO.reassignOrganizer(eventId, oldUserId, newUserId, admin.getUserId());
    }

    public List<EventOrganizer> getEventOrganizers(long eventId) throws SQLException {
        requireEventAccess(eventId);
        return organizerDAO.getOrganizersForEvent(eventId);
    }

    public List<OrganizedEventSummary> getMyOrganizedEvents() throws SQLException {
        Person current = SessionManager.requireLoggedIn();
        return organizerDAO.getOrganizedEventsForUser(current.getUserId());
    }

    public List<Person> listAssignableUsers() throws SQLException {
        SessionManager.requireAdmin();
        return userDAO.listAllUsers().stream()
                .filter(Person::isActive)
                .toList();
    }
}
