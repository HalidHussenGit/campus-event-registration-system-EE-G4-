package com.sit.campusevents;

import com.sit.campusevents.config.DatabaseConnection;
import com.sit.campusevents.dao.EventDAO;
import com.sit.campusevents.dao.UserDAO;
import com.sit.campusevents.models.Event;
import com.sit.campusevents.models.EventStatus;
import com.sit.campusevents.models.Person;
import com.sit.campusevents.models.Student;
import com.sit.campusevents.services.EventManager;
import com.sit.campusevents.services.SessionManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EventManagerTest {

    private final EventManager eventManager = new EventManager();
    private final EventDAO eventDAO = new EventDAO();
    private final UserDAO userDAO = new UserDAO();
    private final List<Long> createdEventIds = new ArrayList<>();

    @AfterEach
    void cleanup() throws Exception {
        SessionManager.clearSession();
        try (Connection conn = DatabaseConnection.getConnection()) {
            for (Long eid : createdEventIds) {
                try (PreparedStatement s1 = conn.prepareStatement("DELETE FROM event_locations WHERE event_id = ?");
                     PreparedStatement s2 = conn.prepareStatement("DELETE FROM events WHERE event_id = ?")) {
                    s1.setLong(1, eid);
                    s1.executeUpdate();
                    s2.setLong(1, eid);
                    s2.executeUpdate();
                }
            }
        }
        createdEventIds.clear();
    }

    @Test
    void enforcesDateBoundsLifecycleAndHierarchicalVenueOverlap() throws Exception {
        // Students blocked
        SessionManager.setCurrentUser(new Student());
        assertThrows(SecurityException.class, eventManager::getAllEvents);

        Person organizer = userDAO.findById(2L);
        SessionManager.setCurrentUser(organizer);

        LocalDateTime start = LocalDateTime.now().plusDays(10);
        LocalDateTime end = start.plusHours(2);
        LocalDateTime deadline = start.minusHours(1);

        // End before start rejected
        Event badDates = new Event(organizer.getUserId(), "Bad Dates", "Desc", "Tech", end, start, deadline, 10);
        badDates.setLocationIds(List.of(2L));
        assertThrows(IllegalArgumentException.class, () -> eventManager.createEvent(badDates));

        // Valid draft event in Floor 1 (id=2, child of Admin Building id=1)
        Event ev = new Event(organizer.getUserId(), "Floor 1 Seminar", "Desc", "Tech", start, end, deadline, 20);
        ev.setLocationIds(List.of(2L));
        eventManager.createEvent(ev);
        createdEventIds.add(ev.getEventId());

        // Overlapping booking on parent Admin Building (id=1) must be rejected
        Event parentConflict = new Event(organizer.getUserId(), "Building Wide", "Desc", "Tech",
                start.plusMinutes(15), end.plusMinutes(15), deadline, 50);
        parentConflict.setLocationIds(List.of(1L));
        assertThrows(IllegalArgumentException.class, () -> eventManager.createEvent(parentConflict));

        // Lifecycle transitions: DRAFT -> COMPLETED blocked; DRAFT -> PUBLISHED -> COMPLETED allowed
        assertThrows(IllegalStateException.class,
                () -> eventManager.changeEventStatus(ev.getEventId(), EventStatus.COMPLETED));
        assertTrue(eventManager.changeEventStatus(ev.getEventId(), EventStatus.PUBLISHED));
        assertTrue(eventManager.isRegistrationOpen(eventManager.getPublishedEventById(ev.getEventId())));
        assertTrue(eventManager.changeEventStatus(ev.getEventId(), EventStatus.COMPLETED));
        assertFalse(eventManager.isRegistrationOpen(eventManager.getEventByIdForOrganizer(ev.getEventId())));
        assertThrows(IllegalStateException.class,
                () -> eventManager.changeEventStatus(ev.getEventId(), EventStatus.PUBLISHED));
    }

    @Test
    void deleteDraftEventRemovesUnregisteredDraft() throws Exception {
        Person organizer = userDAO.findById(2L);
        SessionManager.setCurrentUser(organizer);

        LocalDateTime start = LocalDateTime.now().plusDays(12);
        Event draft = new Event(organizer.getUserId(), "Temp Draft", "Desc", "Workshop",
                start, start.plusHours(2), start.minusHours(2), 15);
        draft.setLocationIds(List.of(8L));
        eventManager.createEvent(draft);
        createdEventIds.add(draft.getEventId());

        assertTrue(eventDAO.deleteDraftEvent(draft.getEventId()));
        createdEventIds.remove(draft.getEventId());
    }
}
