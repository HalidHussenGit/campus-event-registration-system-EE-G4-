package com.sit.campusevents;

import com.sit.campusevents.config.DatabaseConnection;
import com.sit.campusevents.dao.UserDAO;
import com.sit.campusevents.models.Person;
import com.sit.campusevents.models.Student;
import com.sit.campusevents.services.AuthService;
import com.sit.campusevents.services.SessionManager;
import com.sit.campusevents.services.UserManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuthServiceTest {

    private final AuthService authService = new AuthService();
    private final UserManager userManager = new UserManager();
    private final UserDAO userDAO = new UserDAO();
    private final List<Long> createdUserIds = new ArrayList<>();

    @AfterEach
    void cleanup() throws Exception {
        SessionManager.clearSession();
        try (Connection conn = DatabaseConnection.getConnection()) {
            for (Long uid : createdUserIds) {
                try (PreparedStatement stmt = conn.prepareStatement("DELETE FROM users WHERE user_id = ?")) {
                    stmt.setLong(1, uid);
                    stmt.executeUpdate();
                }
            }
        }
        createdUserIds.clear();
    }

    @Test
    void rejectsInvalidInputsOnRegistration() {
        assertThrows(IllegalArgumentException.class, () -> authService.registerUser(" ", "a@sit.edu", "secret1"));
        assertThrows(IllegalArgumentException.class, () -> authService.registerUser("Abebe", "bad-email", "secret1"));
        assertThrows(IllegalArgumentException.class, () -> authService.registerUser("Abebe", "a@sit.edu", "123"));
        assertThrows(IllegalArgumentException.class, () -> authService.createAdmin("Admin", "bad-email", "secret1"));
    }

    @Test
    void registerLoginInactiveRejectionAndProfileUpdateFlow() throws Exception {
        String email = "auth_test_" + System.currentTimeMillis() + "@sit.edu";
        Student student = authService.registerUser("Auth Student", email, "pass1234");
        createdUserIds.add(student.getUserId());

        // Duplicate email blocked
        assertThrows(IllegalArgumentException.class,
                () -> authService.registerUser("Other", email, "pass1234"));

        // Wrong password returns null
        assertNull(authService.loginUser(email, "wrongpass"));

        // Valid login sets session
        Person logged = authService.loginUser(email, "pass1234");
        assertNotNull(logged);
        assertEquals(student.getUserId(), SessionManager.getCurrentUser().getUserId());

        // Student can update own profile
        assertTrue(userManager.updateProfile(student.getUserId(), "Auth Student Updated", "EE"));
        assertEquals("EE", userDAO.findById(student.getUserId()).getDepartment());

        // Organizer deactivates student -> login rejected with IllegalStateException
        Person organizer = userDAO.findById(2L);
        assertNotNull(organizer);
        SessionManager.setCurrentUser(organizer);
        assertTrue(userManager.setAccountStatus(student.getUserId(), "INACTIVE"));
        assertThrows(IllegalStateException.class, () -> authService.loginUser(email, "pass1234"));
    }
}
