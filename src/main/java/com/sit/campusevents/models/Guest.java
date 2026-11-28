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

    private long guestId;
    private long eventId;
    private String fullName;
    private String email;
    private String phoneNumber;
    private String organization;
    private GuestType guestType;
    private InvitationStatus invitationStatus;
    private LocalDateTime invitedAt;
    private boolean attended;

    public Guest(long eventId, String fullName, String email,
                 String phoneNumber, String organization,
                 GuestType guestType) {

        if (eventId <= 0) {
            throw new IllegalArgumentException("Invalid event ID");
        }

        if (fullName == null || fullName.isBlank()) {
            throw new IllegalArgumentException("Guest name is required");
        }

        this.eventId = eventId;
        this.fullName = fullName;
        this.email = email;
        this.phoneNumber = phoneNumber;
        this.organization = organization;
        this.guestType = guestType;
        this.invitationStatus = InvitationStatus.INVITED;
        this.invitedAt = LocalDateTime.now();
        this.attended = false;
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
        if (attended) {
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

        attended = true;
    }

    public boolean isConfirmed() {
        return invitationStatus == InvitationStatus.CONFIRMED;
    }

    public boolean hasAttended() {
        return attended;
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

    public String getFullName() {
        return fullName;
    }

    public String getEmail() {
        return email;
    }

    public String getPhoneNumber() {
        return phoneNumber;
    }

    public String getOrganization() {
        return organization;
    }

    public GuestType getGuestType() {
        return guestType;
    }

    public InvitationStatus getInvitationStatus() {
        return invitationStatus;
    }

    public LocalDateTime getInvitedAt() {
        return invitedAt;
    }
}