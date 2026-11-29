package com.sit.campusevents.services;

import java.util.List;

import com.sit.campusevents.models.Registration;
import com.sit.campusevents.models.RegistrationStatus;

public class WaitingListManager {

    private RegistrationManager registrationManager;

    public WaitingListManager(RegistrationManager registrationManager) {
        this.registrationManager = registrationManager;
    }

    // Cancels a registration and promotes the next student if necessary
    public boolean cancelRegistration(int registrationId) {

        Registration registration =
                registrationManager.getRegistrationById(registrationId);

        if (registration == null) {
            System.out.println("Registration not found.");
            return false;
        }

        boolean wasConfirmed =
                registration.getRegistrationStatus() == RegistrationStatus.CONFIRMED;

        boolean cancelled =
                registrationManager.cancelRegistration(registrationId);

        if (cancelled && wasConfirmed) {
            promoteNextWaitlisted(
                    registration.getEventId(),
                    registration.getTicketTypeId()
            );
        }

        return cancelled;
    }

    // Promotes the earliest student on the waiting list
    public boolean promoteNextWaitlisted(int eventId, int ticketTypeId) {

        List<Registration> registrations =
                registrationManager.getAllRegistrations();

        Registration firstWaitlisted = null;

        for (Registration registration : registrations) {

            if (registration.getEventId() == eventId
                    && registration.getTicketTypeId() == ticketTypeId
                    && registration.getRegistrationStatus()
                    == RegistrationStatus.WAITLISTED) {

                if (firstWaitlisted == null
                        || registration.getRegisteredAt().isBefore(
                                firstWaitlisted.getRegisteredAt())) {

                    firstWaitlisted = registration;
                }
            }
        }

        if (firstWaitlisted == null) {
            System.out.println("No students are waiting.");
            return false;
        }

        firstWaitlisted.setRegistrationStatus(RegistrationStatus.CONFIRMED);

        System.out.println("Student promoted from waiting list.");

        return true;
    }
}
