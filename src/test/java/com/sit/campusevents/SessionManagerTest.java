package com.sit.campusevents;

import com.sit.campusevents.models.Organizer;
import com.sit.campusevents.models.Student;
import com.sit.campusevents.models.UserRole;
import com.sit.campusevents.services.SessionManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SessionManagerTest {

    @AfterEach
    void cleanup() {
        SessionManager.clearSession();
    }

    @Test
    void unauthenticatedRequestsAreRejected() {
        SessionManager.clearSession();
        assertFalse(SessionManager.isLoggedIn());
        assertThrows(SecurityException.class, SessionManager::requireLoggedIn);
        assertThrows(SecurityException.class, SessionManager::requireOrganizer);
    }

    @Test
    void studentCannotAccessOrganizerActions() {
        Student student = new Student();
        student.setUserId(10L);
        student.setFullName("Student");
        student.setEmail("s@sit.edu");
        SessionManager.setCurrentUser(student);

        assertTrue(SessionManager.isStudent());
        assertFalse(SessionManager.isOrganizer());
        assertEquals(student, SessionManager.requireActiveStudent());
        assertThrows(SecurityException.class, SessionManager::requireOrganizer);
    }

    @Test
    void inactiveUserIsBlockedEvenIfSessionSet() {
        Organizer organizer = new Organizer();
        organizer.setUserId(20L);
        organizer.setRole(UserRole.ADMIN);
        organizer.setAccountStatus("INACTIVE");
        SessionManager.setCurrentUser(organizer);

        assertThrows(SecurityException.class, SessionManager::requireOrganizer);
    }

    @Test
    void activeOrganizerPassesRoleChecks() {
        Organizer organizer = new Organizer();
        organizer.setUserId(21L);
        organizer.setRole(UserRole.ADMIN);
        organizer.setAccountStatus("ACTIVE");
        SessionManager.setCurrentUser(organizer);

        assertTrue(SessionManager.isOrganizer());
        assertEquals(organizer, SessionManager.requireOrganizer());
        assertThrows(SecurityException.class, SessionManager::requireActiveStudent);
    }
}
