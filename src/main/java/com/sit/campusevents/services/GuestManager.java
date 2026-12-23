package com.sit.campusevents.services;

import com.sit.campusevents.dao.EventDAO;
import com.sit.campusevents.dao.GuestDAO;
import com.sit.campusevents.models.Guest;
import com.sit.campusevents.models.Guest.GuestAttendanceStatus;
import com.sit.campusevents.models.Guest.GuestType;
import com.sit.campusevents.models.Guest.InvitationStatus;
import com.sit.campusevents.models.Person;

import java.sql.SQLException;
import java.util.List;

public class GuestManager {

    private final GuestDAO guestDAO = new GuestDAO();
    private final EventDAO eventDAO = new EventDAO();
    private final EventOrganizerService organizerService = new EventOrganizerService();

    public Guest addGuest(
            long eventId,
            String fullName,
            String email,
            String phoneNumber,
            String organization,
            GuestType guestType
    ) throws SQLException {
        Person organizer = organizerService.requireEventAccess(eventId);

        if (eventId <= 0 || eventDAO.getEventById(eventId) == null) {
            throw new IllegalArgumentException("Please select a valid event.");
        }
        String cleanName = validateRequiredName(fullName);
        String cleanEmail = normalizeAndValidateEmail(email);
        String cleanPhone = trimMax(phoneNumber, 30, "Phone number");
        String cleanOrg = trimMax(organization, 150, "Organization");

        Guest guest = new Guest(
                eventId,
                cleanName,
                cleanEmail,
                cleanPhone,
                cleanOrg,
                guestType != null ? guestType : GuestType.OTHER
        );
        guest.setInvitedBy(organizer.getUserId());

        try {
            return guestDAO.addGuest(guest);
        } catch (SQLException ex) {
            if ("23000".equals(ex.getSQLState())) {
                throw new IllegalArgumentException("A guest with this email is already invited to this event.");
            }
            throw ex;
        }
    }

    public Guest updateGuest(
            long guestId,
            long eventId,
            String fullName,
            String email,
            String phoneNumber,
            String organization,
            GuestType guestType,
            InvitationStatus invitationStatus,
            GuestAttendanceStatus attendanceStatus
    ) throws SQLException {
        SessionManager.requireLoggedIn();
        Guest existing = guestDAO.getGuestById(guestId);
        if (existing == null) {
            if (!SessionManager.isAdmin()) {
                throw new SecurityException("Access denied.");
            }
            throw new IllegalArgumentException("Guest not found.");
        }
        organizerService.requireEventAccess(existing.getEventId());
        if (eventId != existing.getEventId()) {
            organizerService.requireEventAccess(eventId);
        }
        if (eventId <= 0 || eventDAO.getEventById(eventId) == null) {
            throw new IllegalArgumentException("Please select a valid event.");
        }

        existing.setEventId(eventId);
        existing.setFullName(validateRequiredName(fullName));
        existing.setEmail(normalizeAndValidateEmail(email));
        existing.setPhoneNumber(trimMax(phoneNumber, 30, "Phone number"));
        existing.setOrganization(trimMax(organization, 150, "Organization"));
        existing.setGuestType(guestType != null ? guestType : GuestType.OTHER);

        if (invitationStatus != null) {
            existing.setInvitationStatus(invitationStatus);
        }
        if (attendanceStatus != null) {
            if (attendanceStatus == GuestAttendanceStatus.PRESENT
                    && existing.getInvitationStatus() != InvitationStatus.CONFIRMED) {
                throw new IllegalStateException("Only confirmed guests can be marked present.");
            }
            existing.setAttendanceStatus(attendanceStatus);
        }

        try {
            return guestDAO.updateGuest(existing);
        } catch (SQLException ex) {
            if ("23000".equals(ex.getSQLState())) {
                throw new IllegalArgumentException("A guest with this email is already invited to this event.");
            }
            throw ex;
        }
    }

    public boolean updateInvitationStatus(long guestId, InvitationStatus status) throws SQLException {
        SessionManager.requireLoggedIn();
        if (status == null) {
            throw new IllegalArgumentException("Invitation status is required.");
        }
        Guest existing = guestDAO.getGuestById(guestId);
        if (existing == null) {
            if (!SessionManager.isAdmin()) {
                throw new SecurityException("Access denied.");
            }
            throw new IllegalArgumentException("Guest not found.");
        }
        organizerService.requireEventAccess(existing.getEventId());
        if (status == InvitationStatus.DECLINED
                && existing.getAttendanceStatus() == GuestAttendanceStatus.PRESENT) {
            throw new IllegalStateException("An attending guest cannot decline the invitation.");
        }
        if (status == InvitationStatus.CONFIRMED
                && existing.getInvitationStatus() == InvitationStatus.DECLINED) {
            throw new IllegalStateException("A declined invitation cannot be confirmed.");
        }
        return guestDAO.updateInvitationStatus(guestId, status);
    }

    public boolean markGuestAttendance(long guestId, GuestAttendanceStatus status) throws SQLException {
        SessionManager.requireLoggedIn();
        if (status == null) {
            throw new IllegalArgumentException("Attendance status is required.");
        }
        Guest existing = guestDAO.getGuestById(guestId);
        if (existing == null) {
            if (!SessionManager.isAdmin()) {
                throw new SecurityException("Access denied.");
            }
            throw new IllegalArgumentException("Guest not found.");
        }
        organizerService.requireEventAccess(existing.getEventId());
        if (status == GuestAttendanceStatus.PRESENT
                && existing.getInvitationStatus() != InvitationStatus.CONFIRMED) {
            throw new IllegalStateException("Only confirmed guests can be marked present.");
        }
        return guestDAO.updateAttendanceStatus(guestId, status);
    }

    public boolean deleteGuest(long guestId) throws SQLException {
        SessionManager.requireLoggedIn();
        if (guestId <= 0) {
            throw new IllegalArgumentException("Valid guest ID is required.");
        }
        Guest existing = guestDAO.getGuestById(guestId);
        if (existing == null) {
            if (!SessionManager.isAdmin()) {
                throw new SecurityException("Access denied.");
            }
            return false;
        }
        organizerService.requireEventAccess(existing.getEventId());
        if (existing.getAttendanceStatus() != GuestAttendanceStatus.NOT_MARKED) {
            throw new IllegalStateException("Cannot remove a guest whose attendance has already been marked.");
        }
        return guestDAO.deleteGuest(guestId);
    }

    public List<Guest> searchGuests(Long eventIdFilter, String searchQuery) throws SQLException {
        return searchGuests(eventIdFilter, searchQuery, null, null);
    }

    public List<Guest> searchGuests(
            Long eventIdFilter,
            String searchQuery,
            GuestType typeFilter,
            InvitationStatus invitationFilter
    ) throws SQLException {
        if (eventIdFilter != null && eventIdFilter > 0) {
            organizerService.requireEventAccess(eventIdFilter);
        } else {
            SessionManager.requireAdmin();
        }
        return guestDAO.searchGuests(eventIdFilter, searchQuery, typeFilter, invitationFilter);
    }

    private String validateRequiredName(String fullName) {
        if (fullName == null || fullName.isBlank()) {
            throw new IllegalArgumentException("Guest full name is required.");
        }
        String clean = fullName.trim();
        if (clean.length() > 100) {
            throw new IllegalArgumentException("Guest name cannot exceed 100 characters.");
        }
        return clean;
    }

    private String normalizeAndValidateEmail(String email) {
        if (email == null || email.isBlank()) {
            return null;
        }
        String clean = email.trim().toLowerCase();
        if (!clean.matches("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")) {
            throw new IllegalArgumentException("Enter a valid guest email address.");
        }
        if (clean.length() > 150) {
            throw new IllegalArgumentException("Email cannot exceed 150 characters.");
        }
        return clean;
    }

    private String trimMax(String value, int maxLen, String label) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String clean = value.trim();
        if (clean.length() > maxLen) {
            throw new IllegalArgumentException(label + " cannot exceed " + maxLen + " characters.");
        }
        return clean;
    }
}
