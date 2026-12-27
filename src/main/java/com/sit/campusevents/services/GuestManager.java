package com.sit.campusevents.services;

import com.sit.campusevents.dao.EventDAO;
import com.sit.campusevents.dao.GuestDAO;
import com.sit.campusevents.dao.TicketTypeDAO;
import com.sit.campusevents.models.Guest;
import com.sit.campusevents.models.Guest.GuestAttendanceStatus;
import com.sit.campusevents.models.Guest.GuestType;
import com.sit.campusevents.models.Guest.InvitationStatus;
import com.sit.campusevents.models.Person;
import com.sit.campusevents.models.TicketType;
import com.sit.campusevents.utils.ValidationUtil;

import java.sql.SQLException;
import java.util.List;

public class GuestManager {

    private final GuestDAO guestDAO;
    private final EventDAO eventDAO;
    private final TicketTypeDAO ticketTypeDAO;
    private final EventOrganizerService organizerService;

    public GuestManager() {
        this(new GuestDAO(), new EventDAO(), new TicketTypeDAO(), new EventOrganizerService());
    }

    public GuestManager(
            GuestDAO guestDAO,
            EventDAO eventDAO,
            TicketTypeDAO ticketTypeDAO,
            EventOrganizerService organizerService
    ) {
        this.guestDAO = guestDAO;
        this.eventDAO = eventDAO;
        this.ticketTypeDAO = ticketTypeDAO;
        this.organizerService = organizerService;
    }

    public Guest addGuest(
            long eventId,
            String fullName,
            String email,
            String phoneNumber,
            String organization,
            GuestType guestType
    ) throws SQLException {
        return addGuest(eventId, fullName, email, phoneNumber, organization, null, guestType, null);
    }

    public Guest addGuest(
            long eventId,
            String fullName,
            String email,
            String phoneNumber,
            String organization,
            String position,
            GuestType guestType,
            Long ticketTypeId
    ) throws SQLException {
        Person organizer = organizerService.requireEventAccess(eventId);

        if (eventId <= 0 || eventDAO.getEventById(eventId) == null) {
            throw new IllegalArgumentException("Please select a valid event.");
        }
        String cleanName = ValidationUtil.validateGuestName(fullName, "Guest full name");
        String cleanEmail = ValidationUtil.validateEmail(email, "Guest email", false);
        String cleanPhone = ValidationUtil.validateAndNormalizePhone(phoneNumber, "Phone number", false);
        String cleanOrg = ValidationUtil.trimMax(organization, 150, "Organization");
        String cleanPos = ValidationUtil.trimMax(position, 100, "Guest position");

        validateEventTicketMatch(eventId, ticketTypeId);

        Guest guest = new Guest(
                eventId,
                cleanName,
                cleanEmail,
                cleanPhone,
                cleanOrg,
                guestType != null ? guestType : GuestType.OTHER
        );
        guest.setPosition(cleanPos);
        guest.setTicketTypeId(ticketTypeId);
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
        return updateGuest(
                guestId, eventId, fullName, email, phoneNumber, organization,
                null, guestType, null, invitationStatus, attendanceStatus);
    }

    public Guest updateGuest(
            long guestId,
            long eventId,
            String fullName,
            String email,
            String phoneNumber,
            String organization,
            String position,
            GuestType guestType,
            Long ticketTypeId,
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

        validateEventTicketMatch(eventId, ticketTypeId);

        existing.setEventId(eventId);
        existing.setTicketTypeId(ticketTypeId);
        existing.setFullName(ValidationUtil.validateGuestName(fullName, "Guest full name"));
        existing.setEmail(ValidationUtil.validateEmail(email, "Guest email", false));
        existing.setPhoneNumber(ValidationUtil.validateAndNormalizePhone(phoneNumber, "Phone number", false));
        existing.setOrganization(ValidationUtil.trimMax(organization, 150, "Organization"));
        existing.setPosition(ValidationUtil.trimMax(position, 100, "Guest position"));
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

    private void validateEventTicketMatch(long eventId, Long ticketTypeId) throws SQLException {
        if (ticketTypeId == null) {
            return;
        }
        if (ticketTypeId <= 0) {
            throw new IllegalArgumentException("Selected ticket type is invalid.");
        }
        TicketType ticket = ticketTypeDAO.getTicketTypeById(ticketTypeId);
        if (ticket == null) {
            throw new IllegalArgumentException("Selected ticket type was not found.");
        }
        if (ticket.getEventId() != eventId) {
            throw new IllegalArgumentException(
                    "Selected ticket type belongs to a different event and cannot be assigned here."
            );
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

    public Guest getGuestById(long guestId) throws SQLException {
        SessionManager.requireLoggedIn();
        if (guestId <= 0) {
            throw new IllegalArgumentException("Valid guest ID is required.");
        }
        Guest existing = guestDAO.getGuestById(guestId);
        if (existing == null) {
            if (!SessionManager.isAdmin()) {
                throw new SecurityException("Access denied.");
            }
            return null;
        }
        organizerService.requireEventAccess(existing.getEventId());
        return existing;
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
}
