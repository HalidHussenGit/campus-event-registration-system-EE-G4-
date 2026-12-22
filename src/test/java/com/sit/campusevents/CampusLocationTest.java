package com.sit.campusevents;

import com.sit.campusevents.models.CampusLocation;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CampusLocationTest {

    @Test
    void equalityAndDisplayNameBehaveConsistently() {
        CampusLocation a = new CampusLocation(5L, 1L, "Room 101", "ROOM", "Admin Building");
        CampusLocation b = new CampusLocation(5L, 1L, "Room 101", "ROOM", "Admin Building");
        CampusLocation c = new CampusLocation(6L, 1L, "Room 102", "ROOM", "Admin Building");

        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
        assertNotEquals(a, c);
        assertEquals("Admin Building - Room 101", a.getDisplayName());

        a.setHierarchyPath("SIT > Admin Building > Room 101");
        assertTrue(a.getDisplayName().contains("SIT > Admin Building > Room 101"));
    }
}
