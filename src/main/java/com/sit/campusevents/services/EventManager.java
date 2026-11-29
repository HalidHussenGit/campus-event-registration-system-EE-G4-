
package com.sit.campusevents.services;

import com.sit.campusevents.dao.EventDAO;
import com.sit.campusevents.models.Event;
import com.sit.campusevents.models.EventStatus;

import java.sql.SQLException;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class EventManager {

    private final EventDAO eventDAO = new EventDAO();

    // Create and save a new event
    public void createEvent(Event event) throws SQLException {

        validateEvent(event);

        eventDAO.saveEvent(event);
    }

    // Validate event information before saving
    private void validateEvent(Event event) {

        if (event == null) {
            throw new IllegalArgumentException(
                    "Event information is required."
            );
        }

        if (event.getOrganizerId() <= 0) {
            throw new IllegalArgumentException(
                    "A valid administrator is required."
            );
        }

        if (event.getTitle() == null ||
                event.getTitle().trim().isEmpty()) {
            throw new IllegalArgumentException(
                    "Event title is required."
            );
        }

        if (event.getTitle().length() > 150) {
            throw new IllegalArgumentException(
                    "Event title cannot exceed 150 characters."
            );
        }

        if (event.getStartDateTime() == null ||
                event.getEndDateTime() == null ||
                event.getRegistrationDeadline() == null) {
            throw new IllegalArgumentException(
                    "All event dates are required."
            );
        }

        if (!event.getEndDateTime().isAfter(
                event.getStartDateTime())) {
            throw new IllegalArgumentException(
                    "Event end time must be after its start time."
            );
        }

        if (event.getRegistrationDeadline().isAfter(
                event.getStartDateTime())) {
            throw new IllegalArgumentException(
                    "Registration deadline cannot be after the event starts."
            );
        }

        if (event.getCapacity() < 1) {
            throw new IllegalArgumentException(
                    "Event capacity must be at least 1."
            );
        }

        if (event.getCategory() != null &&
                event.getCategory().length() > 80) {
            throw new IllegalArgumentException(
                    "Event category cannot exceed 80 characters."
            );
        }

        List<Long> locationIds = event.getLocationIds();

        if (locationIds == null || locationIds.isEmpty()) {
            throw new IllegalArgumentException(
                    "Select at least one SIT campus location."
            );
        }

        Set<Long> uniqueLocations = new HashSet<>();

        for (Long locationId : locationIds) {

            if (locationId == null || locationId <= 0) {
                throw new IllegalArgumentException(
                        "Invalid campus location selected."
                );
            }

            if (!uniqueLocations.add(locationId)) {
                throw new IllegalArgumentException(
                        "The same campus location cannot be selected twice."
                );
            }
        }

        if (event.getEventStatus() == null) {
            event.setEventStatus(EventStatus.DRAFT);
        }

        event.setTitle(event.getTitle().trim());
    }
}
