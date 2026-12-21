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

    public WaitingListManager() {
    }

    public WaitingListManager(RegistrationManager ignored) {
    }

    public boolean cancelRegistration(long registrationId) throws SQLException {
        Person current = SessionManager.requireLoggedIn();
        Registration existing = registrationDAO.getRegistrationById(registrationId);
        if (existing == null) {
            return false;
        }
        boolean isOwner = existing.getUserId() != null && existing.getUserId() == current.getUserId();
        if (!isOwner && !SessionManager.isOrganizer()) {
            throw new SecurityException("You can only cancel your own registrations.");
        }
        RegistrationDAO.CancelResult result = registrationDAO.cancelAndPromoteTransactional(registrationId);
        return result.cancelled();
    }

    public RegistrationDAO.CancelResult cancelAndGetPromotion(long registrationId) throws SQLException {
        Person current = SessionManager.requireLoggedIn();
        Registration existing = registrationDAO.getRegistrationById(registrationId);
        if (existing == null) {
            return new RegistrationDAO.CancelResult(false, null);
        }
        boolean isOwner = existing.getUserId() != null && existing.getUserId() == current.getUserId();
        if (!isOwner && !SessionManager.isOrganizer()) {
            throw new SecurityException("You can only cancel your own registrations.");
        }
        return registrationDAO.cancelAndPromoteTransactional(registrationId);
    }

    public Long promoteNextWaitlisted(long eventId) throws SQLException {
        SessionManager.requireOrganizer();
        return registrationDAO.promoteNextWaitlisted(eventId);
    }
}
