package com.sit.campusevents.services;

import com.sit.campusevents.dao.RegistrationDAO;
import com.sit.campusevents.models.Person;
import com.sit.campusevents.models.Registration;

import java.sql.SQLException;

/**
 * Coordinates cancellation and transactional FIFO waitlist promotion.
 */
public class WaitingListManager {

    private final RegistrationDAO registrationDAO = new RegistrationDAO();
    private final EventOrganizerService organizerService = new EventOrganizerService();

    public WaitingListManager() {
    }

    public WaitingListManager(RegistrationManager ignored) {
    }

    public boolean cancelRegistration(long registrationId) throws SQLException {
        return cancelAndGetPromotion(registrationId).cancelled();
    }

    public RegistrationDAO.CancelResult cancelAndGetPromotion(long registrationId) throws SQLException {
        Person current = SessionManager.requireLoggedIn();
        Registration existing = registrationDAO.getRegistrationById(registrationId);
        if (existing == null) {
            return new RegistrationDAO.CancelResult(false, null);
        }
        boolean isOwner = existing.getUserId() != null && existing.getUserId() == current.getUserId();
        boolean isEventManager = SessionManager.isAdmin()
                || organizerService.isActiveOrganizer(existing.getEventId(), current.getUserId());
        if (!isOwner && !isEventManager) {
            throw new SecurityException("You can only cancel your own registrations.");
        }
        return registrationDAO.cancelAndPromoteTransactional(registrationId);
    }

    public Long promoteNextWaitlisted(long eventId) throws SQLException {
        if (eventId <= 0) {
            throw new IllegalArgumentException("Valid event ID is required.");
        }
        organizerService.requireEventAccess(eventId);
        return registrationDAO.promoteNextWaitlisted(eventId);
    }

    public int promoteAllEligibleWaitlisted(long eventId) throws SQLException {
        if (eventId <= 0) {
            throw new IllegalArgumentException("Valid event ID is required.");
        }
        organizerService.requireEventAccess(eventId);
        int promoted = 0;
        while (promoted < 10_000 && registrationDAO.promoteNextWaitlisted(eventId) != null) {
            promoted++;
        }
        return promoted;
    }
}
