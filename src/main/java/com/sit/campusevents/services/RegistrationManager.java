package com.sit.campusevents.services;

import com.sit.campusevents.dao.RegistrationDAO;
import com.sit.campusevents.models.Person;
import com.sit.campusevents.models.Registration;
import com.sit.campusevents.models.RegistrationStatus;

import java.sql.SQLException;
import java.util.List;

/**
 * Database-backed registration service using transactional row locking in RegistrationDAO.
 */
public class RegistrationManager {

    private final RegistrationDAO registrationDAO = new RegistrationDAO();
    private final EventOrganizerService organizerService = new EventOrganizerService();

    public Registration registerStudent(
            Person student,
            long eventId,
            long ticketTypeId,
            String phone
    ) throws SQLException {
        if (student == null) {
            throw new SecurityException("You must sign in to register for an event.");
        }
        return registerAttendee(
                student.getUserId(),
                eventId,
                ticketTypeId,
                student.getFullName(),
                student.getEmail(),
                phone
        );
    }

    public Registration registerAttendee(
            Long userId,
            long eventId,
            long ticketTypeId,
            String attendeeName,
            String attendeeEmail,
            String attendeePhone
    ) throws SQLException {
        SessionManager.requireLoggedIn();

        if (eventId <= 0 || ticketTypeId <= 0) {
            throw new IllegalArgumentException("Valid event and ticket type are required.");
        }
        if (attendeeName == null || attendeeName.isBlank()) {
            throw new IllegalArgumentException("Attendee name is required.");
        }
        if (attendeeName.trim().length() > 100) {
            throw new IllegalArgumentException("Attendee name cannot exceed 100 characters.");
        }
        if (attendeeEmail == null || !attendeeEmail.trim().matches(
                "^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")) {
            throw new IllegalArgumentException("A valid attendee email address is required.");
        }
        if (attendeeEmail.trim().length() > 150) {
            throw new IllegalArgumentException("Attendee email cannot exceed 150 characters.");
        }
        String cleanPhone = attendeePhone == null ? null : attendeePhone.trim();
        if (cleanPhone != null && cleanPhone.length() > 30) {
            throw new IllegalArgumentException("Phone number cannot exceed 30 characters.");
        }

        return registrationDAO.registerTransactional(
                userId,
                eventId,
                ticketTypeId,
                attendeeName.trim(),
                attendeeEmail.trim().toLowerCase(),
                (cleanPhone == null || cleanPhone.isEmpty()) ? null : cleanPhone
        );
    }

    public RegistrationDAO.CancelResult cancelRegistration(long registrationId) throws SQLException {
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

    public Registration getRegistrationById(long registrationId) throws SQLException {
        return registrationDAO.getRegistrationById(registrationId);
    }

    public List<Registration> getRegistrationsByUser(long userId) throws SQLException {
        Person current = SessionManager.requireLoggedIn();
        if (current.getUserId() != userId && !SessionManager.isAdmin()) {
            throw new SecurityException("Access denied.");
        }
        return registrationDAO.getRegistrationsByUser(userId);
    }

    public List<RegistrationDAO.RegistrationDetail> getRegistrationHistoryForUser(long userId)
            throws SQLException {
        Person current = SessionManager.requireLoggedIn();
        if (current.getUserId() != userId && !SessionManager.isAdmin()) {
            throw new SecurityException("Access denied.");
        }
        return registrationDAO.getRegistrationDetailsByUser(userId);
    }

    public List<RegistrationDAO.RegistrationDetail> getRegistrationsForOrganizer(
            Long eventIdFilter,
            RegistrationStatus statusFilter
    ) throws SQLException {
        requireRegistrationQueryAccess(eventIdFilter);
        return registrationDAO.getRegistrationDetails(eventIdFilter, statusFilter);
    }

    public List<RegistrationDAO.RegistrationDetail> searchRegistrationsForOrganizer(
            Long eventIdFilter,
            RegistrationStatus statusFilter,
            String searchQuery
    ) throws SQLException {
        requireRegistrationQueryAccess(eventIdFilter);
        List<RegistrationDAO.RegistrationDetail> all =
                registrationDAO.getRegistrationDetails(eventIdFilter, statusFilter);
        if (searchQuery == null || searchQuery.isBlank()) {
            return all;
        }
        String q = searchQuery.trim().toLowerCase();
        return all.stream()
                .filter(r -> (r.attendeeName() != null && r.attendeeName().toLowerCase().contains(q))
                        || (r.attendeeEmail() != null && r.attendeeEmail().toLowerCase().contains(q))
                        || (r.bookingReference() != null && r.bookingReference().toLowerCase().contains(q)))
                .toList();
    }

    private void requireRegistrationQueryAccess(Long eventIdFilter) throws SQLException {
        if (eventIdFilter != null && eventIdFilter > 0) {
            organizerService.requireEventAccess(eventIdFilter);
        } else {
            SessionManager.requireAdmin();
        }
    }

    public boolean hasActiveRegistration(String attendeeEmail, long eventId) throws SQLException {
        return registrationDAO.hasActiveRegistrationForEventAndEmail(attendeeEmail, eventId);
    }

    public int getConfirmedCount(long eventId, long ticketTypeId) throws SQLException {
        return registrationDAO.getConfirmedCount(eventId, ticketTypeId);
    }

    public int getWaitlistedCount(long eventId, long ticketTypeId) throws SQLException {
        return registrationDAO.getWaitlistedCount(eventId, ticketTypeId);
    }

    public List<Registration> getAllRegistrations() throws SQLException {
        SessionManager.requireAdmin();
        return registrationDAO.getAllRegistrations();
    }
}
