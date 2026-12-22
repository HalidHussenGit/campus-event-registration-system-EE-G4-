package com.sit.campusevents;

import com.sit.campusevents.config.DatabaseConnection;
import com.sit.campusevents.dao.UserDAO;
import com.sit.campusevents.models.CampusLocation;
import com.sit.campusevents.models.Event;
import com.sit.campusevents.models.EventStatus;
import com.sit.campusevents.models.Person;
import com.sit.campusevents.models.Student;
import com.sit.campusevents.services.EventManager;
import com.sit.campusevents.services.LocationManager;
import com.sit.campusevents.services.SessionManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LocationManagerTest {

    private final LocationManager locationManager = new LocationManager();
    private final EventManager eventManager = new EventManager();
    private final UserDAO userDAO = new UserDAO();

    private Long parentLocId;
    private Long childLocId;
    private Long eventId;

    @AfterEach
    void cleanup() throws Exception {
        SessionManager.clearSession();
        try (Connection conn = DatabaseConnection.getConnection()) {
            if (eventId != null) {
                exec(conn, "DELETE FROM event_locations WHERE event_id = ?", eventId);
                exec(conn, "DELETE FROM events WHERE event_id = ?", eventId);
            }
            if (childLocId != null) {
                exec(conn, "DELETE FROM campus_locations WHERE location_id = ?", childLocId);
            }
            if (parentLocId != null) {
                exec(conn, "DELETE FROM campus_locations WHERE location_id = ?", parentLocId);
            }
        }
        eventId = null;
        childLocId = null;
        parentLocId = null;
    }

    @Test
    void enforcesCyclesInactiveParentAndActiveEventDeactivationGuards() throws Exception {
        SessionManager.setCurrentUser(new Student());
        assertThrows(SecurityException.class, locationManager::getAllLocations);

        Person organizer = userDAO.findById(2L);
        SessionManager.setCurrentUser(organizer);

        String suffix = String.valueOf(System.currentTimeMillis());
        CampusLocation parent = locationManager.addLocation(null, "Loc Parent " + suffix, "BUILDING", "Test", true);
        parentLocId = parent.getLocationId();

        CampusLocation child = locationManager.addLocation(parentLocId, "Loc Child " + suffix, "ROOM", "Test", true);
        childLocId = child.getLocationId();

        // Cycle prevention: parent cannot have child as parent
        assertThrows(IllegalArgumentException.class, () -> locationManager.updateLocation(
                parentLocId, childLocId, parent.getLocationName(), "BUILDING", "Test", true));

        // Inactive parent blocks active child
        assertTrue(locationManager.setLocationActive(childLocId, false));
        assertTrue(locationManager.setLocationActive(parentLocId, false));
        assertThrows(IllegalStateException.class, () -> locationManager.updateLocation(
                childLocId, parentLocId, child.getLocationName(), "ROOM", "Test", true));

        // Re-activate and attach to upcoming PUBLISHED event -> deactivation blocked
        assertTrue(locationManager.setLocationActive(parentLocId, true));
        assertTrue(locationManager.setLocationActive(childLocId, true));

        LocalDateTime start = LocalDateTime.now().plusDays(7);
        Event ev = new Event(organizer.getUserId(), "Venue Guard Event", "Desc", "Academic",
                start, start.plusHours(2), start.minusHours(1), 20);
        ev.setLocationIds(List.of(childLocId));
        ev.setEventStatus(EventStatus.PUBLISHED);
        eventManager.createEvent(ev);
        eventId = ev.getEventId();

        assertThrows(IllegalStateException.class, () -> locationManager.setLocationActive(childLocId, false));
    }

    private void exec(Connection conn, String sql, long id) throws Exception {
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setLong(1, id);
            stmt.executeUpdate();
        }
    }
}
