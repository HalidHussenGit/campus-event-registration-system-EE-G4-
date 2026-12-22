
package com.sit.campusevents.models;

import java.time.LocalDateTime;

public class Registration {

    private long registrationId;
    private Long userId;
    private long eventId;
    private long ticketTypeId;
    private RegistrationStatus registrationStatus;
    private LocalDateTime registeredAt;
    private String attendeeName;
    private String attendeeEmail;
    private String attendeePhone;
    private String bookingReference;

    public Registration(long registrationId, Long userId, long eventId,
                        long ticketTypeId, RegistrationStatus registrationStatus,
                        LocalDateTime registeredAt, String attendeeName,
                        String attendeeEmail, String attendeePhone,
                        String bookingReference) {

        this.registrationId = registrationId;
        this.userId = userId;
        this.eventId = eventId;
        this.ticketTypeId = ticketTypeId;
        this.registrationStatus = registrationStatus;
        this.registeredAt = registeredAt;
        this.attendeeName = attendeeName;
        this.attendeeEmail = attendeeEmail;
        this.attendeePhone = attendeePhone;
        this.bookingReference = bookingReference;
    }

    public long getRegistrationId() {
        return registrationId;
    }

    public Long getUserId() {
        return userId;
    }

    public long getEventId() {
        return eventId;
    }

    public long getTicketTypeId() {
        return ticketTypeId;
    }

    public RegistrationStatus getRegistrationStatus() {
        return registrationStatus;
    }

    public LocalDateTime getRegisteredAt() {
        return registeredAt;
    }

    public String getAttendeeName() {
        return attendeeName;
    }

    public String getAttendeeEmail() {
        return attendeeEmail;
    }

    public String getAttendeePhone() {
        return attendeePhone;
    }

    public String getBookingReference() {
        return bookingReference;
    }

    public void setRegistrationStatus(RegistrationStatus registrationStatus) {
        if (registrationStatus == null) {
            throw new IllegalArgumentException("Registration status is required.");
        }
        this.registrationStatus = registrationStatus;
    }

    public boolean isActive() {
        return registrationStatus != null && registrationStatus.isActive();
    }

    public boolean isConfirmed() {
        return registrationStatus == RegistrationStatus.CONFIRMED;
    }

    public boolean isWaitlisted() {
        return registrationStatus == RegistrationStatus.WAITLISTED;
    }
}
