package com.sit.campusevents;

import com.sit.campusevents.models.EventStatus;
import com.sit.campusevents.utils.UiHelper;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies user-facing event status terminology displays "Announced" for PUBLISHED
 * while preserving the internal EventStatus.PUBLISHED enum and DB mapping.
 */
class UiTerminologyTest {

    @Test
    void formatEventStatusDisplaysAnnouncedAndDraftCleanly() {
        assertEquals("Announced", UiHelper.formatEventStatus(EventStatus.PUBLISHED));
        assertEquals("Announced", UiHelper.formatEventStatus("PUBLISHED"));
        assertEquals("Announced", UiHelper.formatEventStatus("published"));
        assertEquals("Draft", UiHelper.formatEventStatus(EventStatus.DRAFT));
        assertEquals("Cancelled", UiHelper.formatEventStatus(EventStatus.CANCELLED));
        assertEquals("Completed", UiHelper.formatEventStatus(EventStatus.COMPLETED));
        assertEquals("-", UiHelper.formatEventStatus((EventStatus) null));
    }

    @Test
    void parseEventStatusFilterMapsAnnouncedBackToInternalPublishedEnum() {
        assertNull(UiHelper.parseEventStatusFilter("All"));
        assertNull(UiHelper.parseEventStatusFilter("ALL"));
        assertEquals(EventStatus.PUBLISHED, UiHelper.parseEventStatusFilter("Announced"));
        assertEquals(EventStatus.PUBLISHED, UiHelper.parseEventStatusFilter("PUBLISHED"));
        assertEquals(EventStatus.DRAFT, UiHelper.parseEventStatusFilter("Draft"));
        assertEquals(EventStatus.CANCELLED, UiHelper.parseEventStatusFilter("Cancelled"));
        assertEquals(EventStatus.COMPLETED, UiHelper.parseEventStatusFilter("Completed"));

        // Internal enum name must remain PUBLISHED
        assertEquals("PUBLISHED", EventStatus.PUBLISHED.name());
        assertTrue(EventStatus.PUBLISHED.isPubliclyVisible());
    }
}
