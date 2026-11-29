

package com.sit.campusevents.services;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import com.sit.campusevents.models.Registration;
import com.sit.campusevents.models.RegistrationStatus;

public class RegistrationManager {

    private List<Registration> registrations;
    private long nextRegistrationId;

    public RegistrationManager() {
        registrations = new ArrayList<>();
        nextRegistrationId = 1;
    }

    // Registers a student or guest for an event
    public Registration registerAttendee(Long userId, long eventId,
            long ticketTypeId, int ticketCapacity, boolean registrationOpen,
            String attendeeName, String attendeeEmail, String attendeePhone,
            String bookingReference) {

        if (eventId <= 0 || ticketTypeId <= 0) {
            throw new IllegalArgumentException("Invalid event or ticket ID.");
        }

        if (ticketCapacity <= 0) {
            throw new IllegalArgumentException("Invalid ticket capacity.");
        }

        if (!registrationOpen) {
            throw new IllegalStateException("Registration is closed.");
        }

        if (attendeeName == null || attendeeName.isBlank()
                || attendeeEmail == null || attendeeEmail.isBlank()
                || bookingReference == null || bookingReference.isBlank()) {
            throw new IllegalArgumentException("Required attendee information is missing.");
        }

        if (hasActiveRegistration(attendeeEmail, eventId)) {
            throw new IllegalStateException(
                    "This attendee already has an active registration.");
        }

        if (hasBookingReference(bookingReference)) {
            throw new IllegalArgumentException("Booking reference already exists.");
        }

        RegistrationStatus status;

        if (getConfirmedCount(eventId, ticketTypeId) < ticketCapacity) {
            status = RegistrationStatus.CONFIRMED;
        } else {
            status = RegistrationStatus.WAITLISTED;
        }

        Registration registration = new Registration(
                nextRegistrationId,
                userId,
                eventId,
                ticketTypeId,
                status,
                LocalDateTime.now(),
                attendeeName,
                attendeeEmail,
                attendeePhone,
                bookingReference
        );

        registrations.add(registration);
        nextRegistrationId++;

        return registration;
    }

    // Cancels a registration
    public boolean cancelRegistration(long registrationId) {

        Registration registration = getRegistrationById(registrationId);

        if (registration == null
                || registration.getRegistrationStatus() == RegistrationStatus.CANCELLED) {
            return false;
        }

        registration.setRegistrationStatus(RegistrationStatus.CANCELLED);
        return true;
    }

    // Finds a registration using its ID
    public Registration getRegistrationById(long registrationId) {

        for (Registration registration : registrations) {
            if (registration.getRegistrationId() == registrationId) {
                return registration;
            }
        }

        return null;
    }

    // Gets all registrations belonging to a user
    public List<Registration> getRegistrationsByUser(long userId) {

        List<Registration> userRegistrations = new ArrayList<>();

        for (Registration registration : registrations) {
            if (registration.getUserId() != null
                    && registration.getUserId() == userId) {
                userRegistrations.add(registration);
            }
        }

        return userRegistrations;
    }

    // Checks whether an attendee has an active registration
    public boolean hasActiveRegistration(String attendeeEmail, long eventId) {

        for (Registration registration : registrations) {
            if (registration.getEventId() == eventId
                    && registration.getAttendeeEmail().equalsIgnoreCase(attendeeEmail)
                    && registration.getRegistrationStatus() != RegistrationStatus.CANCELLED) {
                return true;
            }
        }

        return false;
    }

    // Checks whether a booking reference already exists
    public boolean hasBookingReference(String bookingReference) {

        for (Registration registration : registrations) {
            if (registration.getBookingReference().equals(bookingReference)) {
                return true;
            }
        }

        return false;
    }

    // Counts confirmed registrations for a particular ticket type
    public int getConfirmedCount(long eventId, long ticketTypeId) {

        int count = 0;

        for (Registration registration : registrations) {
            if (registration.getEventId() == eventId
                    && registration.getTicketTypeId() == ticketTypeId
                    && registration.getRegistrationStatus() == RegistrationStatus.CONFIRMED) {
                count++;
            }
        }

        return count;
    }

    // Counts waitlisted registrations for a particular ticket type
    public int getWaitlistedCount(long eventId, long ticketTypeId) {

        int count = 0;

        for (Registration registration : registrations) {
            if (registration.getEventId() == eventId
                    && registration.getTicketTypeId() == ticketTypeId
                    && registration.getRegistrationStatus() == RegistrationStatus.WAITLISTED) {
                count++;
            }
        }

        return count;
    }

    // Returns all registrations
    public List<Registration> getAllRegistrations() {
        return new ArrayList<>(registrations);
    }
}
