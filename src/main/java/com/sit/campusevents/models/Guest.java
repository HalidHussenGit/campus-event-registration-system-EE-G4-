package com.sit.campusevents.models;

import java.time.LocalDateTime;

public class Guest {

    public enum GuestType {
        SPEAKER,
        VIP,
        SPONSOR,
        OFFICIAL,
        OTHER
    }

    public enum InvitationStatus {
        INVITED,
        CONFIRMED,
        DECLINED
    }

    public enum GuestAttendanceStatus {
        NOT_MARKED,
        PRESENT,
        ABSENT
    }

    private long guestId;
    private long eventId;
    private Long ticketTypeId;
    private String ticketTypeName;
    private String eventTitle;
    private String fullName;
    private String email;
    private String phoneNumber;
    private String organization;
    private String position;
    private GuestType guestType;
    private InvitationStatus invitationStatus;
    private GuestAttendanceStatus attendanceStatus;
    private long invitedBy;
    private String invitedByName;
    private LocalDateTime invitedAt;

    public Guest(long eventId, String fullName, String email,
                 String phoneNumber, String organization,
                 GuestType guestType) {

        if (eventId <= 0) {
            throw new IllegalArgumentException("Invalid event ID");
        }

        if (fullName == null || fullName.isBlank()) {
            throw new IllegalArgumentException("Guest name is required");
        }
        if (fullName.trim().length() > 100) {
            throw new IllegalArgumentException("Guest name cannot exceed 100 characters");
        }
        if (email != null && email.trim().length() > 150) {
            throw new IllegalArgumentException("Guest email cannot exceed 150 characters");
        }
        if (phoneNumber != null && phoneNumber.trim().length() > 30) {
            throw new IllegalArgumentException("Phone number cannot exceed 30 characters");
        }
        if (organization != null && organization.trim().length() > 150) {
            throw new IllegalArgumentException("Organization cannot exceed 150 characters");
        }

        this.eventId = eventId;
        this.fullName = fullName.trim();
        this.email = email;
        this.phoneNumber = phoneNumber;
        this.organization = organization;
        this.guestType = guestType != null ? guestType : GuestType.OTHER;
        this.invitationStatus = InvitationStatus.INVITED;
        this.attendanceStatus = GuestAttendanceStatus.NOT_MARKED;
        this.invitedAt = LocalDateTime.now();
    }

    public Guest(
            long guestId,
            long eventId,
            String eventTitle,
            String fullName,
            String email,
            String phoneNumber,
            String organization,
            GuestType guestType,
            InvitationStatus invitationStatus,
            GuestAttendanceStatus attendanceStatus,
            long invitedBy,
            String invitedByName,
            LocalDateTime invitedAt
    ) {
        this(guestId, eventId, null, null, eventTitle, fullName, email, phoneNumber,
                organization, null, guestType, invitationStatus, attendanceStatus,
                invitedBy, invitedByName, invitedAt);
    }

    public Guest(
            long guestId,
            long eventId,
            Long ticketTypeId,
            String ticketTypeName,
            String eventTitle,
            String fullName,
            String email,
            String phoneNumber,
            String organization,
            String position,
            GuestType guestType,
            InvitationStatus invitationStatus,
            GuestAttendanceStatus attendanceStatus,
            long invitedBy,
            String invitedByName,
            LocalDateTime invitedAt
    ) {
        this.guestId = guestId;
        this.eventId = eventId;
        this.ticketTypeId = ticketTypeId;
        this.ticketTypeName = ticketTypeName;
        this.eventTitle = eventTitle;
        this.fullName = fullName;
        this.email = email;
        this.phoneNumber = phoneNumber;
        this.organization = organization;
        this.position = position;
        this.guestType = guestType;
        this.invitationStatus = invitationStatus;
        this.attendanceStatus = attendanceStatus;
        this.invitedBy = invitedBy;
        this.invitedByName = invitedByName;
        this.invitedAt = invitedAt;
    }

    public void confirmInvitation() {
        if (invitationStatus == InvitationStatus.DECLINED) {
            throw new IllegalStateException(
                    "A declined invitation cannot be confirmed"
            );
        }
        invitationStatus = InvitationStatus.CONFIRMED;
    }

    public void declineInvitation() {
        if (attendanceStatus == GuestAttendanceStatus.PRESENT) {
            throw new IllegalStateException(
                    "An attending guest cannot decline the invitation"
            );
        }
        invitationStatus = InvitationStatus.DECLINED;
    }

    public void markAttendance() {
        if (invitationStatus != InvitationStatus.CONFIRMED) {
            throw new IllegalStateException(
                    "Only confirmed guests can be marked present"
            );
        }
        attendanceStatus = GuestAttendanceStatus.PRESENT;
    }

    public boolean isConfirmed() {
        return invitationStatus == InvitationStatus.CONFIRMED;
    }

    public boolean canMarkPresent() {
        return invitationStatus == InvitationStatus.CONFIRMED;
    }

    public boolean hasAttended() {
        return attendanceStatus == GuestAttendanceStatus.PRESENT;
    }

    public long getGuestId() {
        return guestId;
    }

    public void setGuestId(long guestId) {
        this.guestId = guestId;
    }

    public long getEventId() {
        return eventId;
    }

    public void setEventId(long eventId) {
        this.eventId = eventId;
    }

    public Long getTicketTypeId() {
        return ticketTypeId;
    }

    public void setTicketTypeId(Long ticketTypeId) {
        this.ticketTypeId = ticketTypeId;
    }

    public String getTicketTypeName() {
        return ticketTypeName;
    }

    public void setTicketTypeName(String ticketTypeName) {
        this.ticketTypeName = ticketTypeName;
    }

    public String getEventTitle() {
        return eventTitle;
    }

    public void setEventTitle(String eventTitle) {
        this.eventTitle = eventTitle;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPhoneNumber() {
        return phoneNumber;
    }

    public void setPhoneNumber(String phoneNumber) {
        this.phoneNumber = phoneNumber;
    }

    public String getOrganization() {
        return organization;
    }

    public void setOrganization(String organization) {
        this.organization = organization;
    }

    public String getPosition() {
        return position;
    }

    public void setPosition(String position) {
        this.position = position;
    }

    public GuestType getGuestType() {
        return guestType;
    }

    public void setGuestType(GuestType guestType) {
        this.guestType = guestType;
    }

    public InvitationStatus getInvitationStatus() {
        return invitationStatus;
    }

    public void setInvitationStatus(InvitationStatus invitationStatus) {
        this.invitationStatus = invitationStatus;
    }

    public GuestAttendanceStatus getAttendanceStatus() {
        return attendanceStatus;
    }

    public void setAttendanceStatus(GuestAttendanceStatus attendanceStatus) {
        this.attendanceStatus = attendanceStatus;
    }

    public long getInvitedBy() {
        return invitedBy;
    }

    public void setInvitedBy(long invitedBy) {
        this.invitedBy = invitedBy;
    }

    public String getInvitedByName() {
        return invitedByName;
    }

    public void setInvitedByName(String invitedByName) {
        this.invitedByName = invitedByName;
    }

    public LocalDateTime getInvitedAt() {
        return invitedAt;
    }

    public void setInvitedAt(LocalDateTime invitedAt) {
        this.invitedAt = invitedAt;
    }
}
