package com.sit.campusevents;

import java.time.LocalDateTime;

public class Registration {

    public enum RegistrationStatus {
        CONFIRMED,
        WAITLISTED,
        CANCELLED
    }

    private int registrationId;
    private int studentId;
    private int eventId;
    private int ticketTypeId;
    private RegistrationStatus registrationStatus;
    private LocalDateTime registeredAt;

    public Registration(int registrationId, int studentId, int eventId,
                        int ticketTypeId, RegistrationStatus registrationStatus,
                        LocalDateTime registeredAt) {

        this.registrationId = registrationId;
        this.studentId = studentId;
        this.eventId = eventId;
        this.ticketTypeId = ticketTypeId;
        this.registrationStatus = registrationStatus;
        this.registeredAt = registeredAt;
    }

    public int getRegistrationId() {
        return registrationId;
    }

    public int getStudentId() {
        return studentId;
    }

    public int getEventId() {
        return eventId;
    }

    public int getTicketTypeId() {
        return ticketTypeId;
    }

    public RegistrationStatus getRegistrationStatus() {
        return registrationStatus;
    }

    public LocalDateTime getRegisteredAt() {
        return registeredAt;
    }

    public void setRegistrationStatus(RegistrationStatus registrationStatus) {
        this.registrationStatus = registrationStatus;
    }
}
