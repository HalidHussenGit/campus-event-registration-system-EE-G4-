package com.sit.campusevents;

import com.sit.campusevents.models.Event;
import com.sit.campusevents.models.EventStatus;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EventModelTest {

    @Test
    void defaultsToDraftAndHandlesNullLocationIds() {
        Event event = new Event();
        assertEquals(EventStatus.DRAFT, event.getEventStatus());
        event.setLocationIds(null);
        assertNotNull(event.getLocationIds());
        assertTrue(event.getLocationIds().isEmpty());

        event.setLocationIds(List.of(1L, 2L));
        assertEquals(2, event.getLocationIds().size());
    }

    @Test
    void eventStatusTransitionRulesAreEnforced() {
        assertTrue(EventStatus.DRAFT.canTransitionTo(EventStatus.PUBLISHED));
        assertTrue(EventStatus.DRAFT.canTransitionTo(EventStatus.CANCELLED));
        assertFalse(EventStatus.DRAFT.canTransitionTo(EventStatus.COMPLETED));

        assertTrue(EventStatus.PUBLISHED.canTransitionTo(EventStatus.COMPLETED));
        assertTrue(EventStatus.PUBLISHED.canTransitionTo(EventStatus.CANCELLED));
        assertTrue(EventStatus.PUBLISHED.isPubliclyVisible());
        assertFalse(EventStatus.DRAFT.isPubliclyVisible());

        assertFalse(EventStatus.COMPLETED.canTransitionTo(EventStatus.PUBLISHED));
        assertFalse(EventStatus.CANCELLED.canTransitionTo(EventStatus.PUBLISHED));
    }
}
