package com.sit.campusevents;

import com.sit.campusevents.config.DatabaseConnection;
import com.sit.campusevents.dao.UserDAO;
import com.sit.campusevents.models.Event;
import com.sit.campusevents.models.EventStatus;
import com.sit.campusevents.models.Person;
import com.sit.campusevents.services.EventManager;
import com.sit.campusevents.services.SessionManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StudentBrowsingTest {

    private final EventManager eventManager = new EventManager();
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
    void browsingOnlyExposesPublishedEvents() throws Exception {
        Person organizer = userDAO.findById(2L);
        SessionManager.setCurrentUser(organizer);
        String tag = "BrowseTag_" + System.currentTimeMillis();

        LocalDateTime start = LocalDateTime.now().plusDays(9);
        Event draft = new Event(organizer.getUserId(), tag + "_Draft", "Hidden", "Tech",
                start, start.plusHours(2), start.minusHours(1), 20);
        draft.setLocationIds(List.of(8L));
        draft.setEventStatus(EventStatus.DRAFT);
        eventManager.createEvent(draft);
        createdEventIds.add(draft.getEventId());

        Event cancelled = new Event(organizer.getUserId(), tag + "_Cancelled", "Hidden", "Tech",
                start.plusDays(1), start.plusDays(1).plusHours(2), start, 20);
        cancelled.setLocationIds(List.of(8L));
        cancelled.setEventStatus(EventStatus.CANCELLED);
        eventManager.createEvent(cancelled);
        createdEventIds.add(cancelled.getEventId());

        Event published = new Event(organizer.getUserId(), tag + "_Pub", "Visible", "Tech",
                start.plusDays(2), start.plusDays(2).plusHours(2), start.plusDays(1), 20);
        published.setLocationIds(List.of(8L));
        published.setEventStatus(EventStatus.PUBLISHED);
        eventManager.createEvent(published);
        createdEventIds.add(published.getEventId());

        SessionManager.clearSession();
        List<Event> results = eventManager.getPublishedEvents(tag, "Tech");
        assertEquals(1, results.size());
        assertEquals(published.getEventId(), results.get(0).getEventId());

        assertNull(eventManager.getPublishedEventById(draft.getEventId()));
        assertNull(eventManager.getPublishedEventById(cancelled.getEventId()));
        assertNotNull(eventManager.getPublishedEventById(published.getEventId()));
        assertTrue(eventManager.isRegistrationOpen(published));
    }
}
