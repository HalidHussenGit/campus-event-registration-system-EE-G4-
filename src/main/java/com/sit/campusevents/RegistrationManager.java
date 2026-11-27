package com.sit.campusevents;


import java.util.ArrayList;
import java.util.List;
import java.time.LocalDateTime;

public class RegistrationManager {

    private List<Registration> registrations;
    private int nextRegistrationId;

    // Constructor
    public RegistrationManager() {
        registrations = new ArrayList<>();
        nextRegistrationId = 1;
    }

    // Registers a student for an event
    public Registration registerStudent(int studentId, int eventId,
            int ticketTypeId, int ticketCapacity, boolean registrationOpen) {

        if (studentId <= 0 || eventId <= 0 || ticketTypeId <= 0) {
            System.out.println("Invalid student, event, or ticket ID.");
            return null;
        }

        if (ticketCapacity < 0) {
            System.out.println("Invalid ticket capacity.");
            return null;
        }

        if (!registrationOpen) {
            System.out.println("Registration is currently closed.");
            return null;
        }

        if (hasActiveRegistration(studentId, eventId)) {
            System.out.println("Student is already registered for this event.");
            return null;
        }

        Registration.RegistrationStatus status;

        if (getConfirmedCount(eventId, ticketTypeId) < ticketCapacity) {
            status = Registration.RegistrationStatus.CONFIRMED;
        } else {
            status = Registration.RegistrationStatus.WAITLISTED;
        }

        Registration registration = new Registration(
                nextRegistrationId,
                studentId,
                eventId,
                ticketTypeId,
                status,
                LocalDateTime.now()
        );

        registrations.add(registration);
        nextRegistrationId++;

        System.out.println("Registration successful: " + status);

        return registration;
    }

    // Cancels a registration
    public boolean cancelRegistration(int registrationId) {

        Registration registration = getRegistrationById(registrationId);

        if (registration == null) {
            System.out.println("Registration not found.");
            return false;
        }

        if (registration.getRegistrationStatus()
                == Registration.RegistrationStatus.CANCELLED) {
            System.out.println("Registration is already cancelled.");
            return false;
        }

        registration.setRegistrationStatus(
                Registration.RegistrationStatus.CANCELLED);

        System.out.println("Registration cancelled successfully.");
        return true;
    }

    // Finds a registration using its ID
    public Registration getRegistrationById(int registrationId) {

        for (Registration registration : registrations) {

            if (registration.getRegistrationId() == registrationId) {
                return registration;
            }
        }

        return null;
    }

    // Gets all registrations belonging to a student
    public List<Registration> getRegistrationsByStudent(int studentId) {

        List<Registration> studentRegistrations = new ArrayList<>();

        for (Registration registration : registrations) {

            if (registration.getStudentId() == studentId) {
                studentRegistrations.add(registration);
            }
        }

        return studentRegistrations;
    }

    // Checks whether a student already has an active registration
    public boolean hasActiveRegistration(int studentId, int eventId) {

        for (Registration registration : registrations) {

            if (registration.getStudentId() == studentId
                    && registration.getEventId() == eventId
                    && registration.getRegistrationStatus()
                    != Registration.RegistrationStatus.CANCELLED) {

                return true;
            }
        }

        return false;
    }

    // Counts confirmed registrations for a ticket type
    public int getConfirmedCount(int eventId, int ticketTypeId) {

        int count = 0;

        for (Registration registration : registrations) {

            if (registration.getEventId() == eventId
                    && registration.getTicketTypeId() == ticketTypeId
                    && registration.getRegistrationStatus()
                    == Registration.RegistrationStatus.CONFIRMED) {

                count++;
            }
        }

        return count;
    }

    // Counts waitlisted registrations for a ticket type
    public int getWaitlistedCount(int eventId, int ticketTypeId) {

        int count = 0;

        for (Registration registration : registrations) {

            if (registration.getEventId() == eventId
                    && registration.getTicketTypeId() == ticketTypeId
                    && registration.getRegistrationStatus()
                    == Registration.RegistrationStatus.WAITLISTED) {

                count++;
            }
        }

        return count;
    }

    // Gets all registrations
    public List<Registration> getAllRegistrations() {
        return new ArrayList<>(registrations);
    }
}
