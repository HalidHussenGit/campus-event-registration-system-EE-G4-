package com.sit.campusevents;

import com.sit.campusevents.dao.CampusLocationDAO;
import com.sit.campusevents.models.CampusLocation;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CampusLocationDAOIntegrationTest {

    private final CampusLocationDAO dao = new CampusLocationDAO();

    @Test
    void loadsHierarchicalLocationsAndAncestorsDescendants() throws Exception {
        List<CampusLocation> active = dao.getAllActiveLocations();
        assertFalse(active.isEmpty(), "Seeded campus locations should exist");

        for (CampusLocation loc : active) {
            assertNotNull(loc.getHierarchyPath());
            assertTrue(loc.isActive());
        }

        // Admin Building (id=1) has children (ids 2..6)
        List<Long> related = dao.getAncestorAndDescendantIds(1L);
        assertTrue(related.contains(1L));
        assertTrue(related.size() >= 2);
    }
}
