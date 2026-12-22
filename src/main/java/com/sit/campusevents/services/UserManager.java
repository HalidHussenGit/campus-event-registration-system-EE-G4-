package com.sit.campusevents.services;

import com.sit.campusevents.dao.UserDAO;
import com.sit.campusevents.models.Person;

import java.sql.SQLException;
import java.util.List;

/**
 * Provides user profile lookup, profile editing, and organizer-only account management.
 */
public class UserManager {

    private final UserDAO userDAO = new UserDAO();

    public Person getUserById(long userId) throws SQLException {
        if (userId <= 0) {
            throw new IllegalArgumentException("Invalid user ID.");
        }
        return userDAO.findById(userId);
    }

    public Person getCurrentUser() {
        return SessionManager.getCurrentUser();
    }

    public List<Person> listAllUsers() throws SQLException {
        SessionManager.requireOrganizer();
        return userDAO.listAllUsers();
    }

    public boolean updateProfile(long userId, String fullName, String department) throws SQLException {
        Person current = SessionManager.requireLoggedIn();
        if (current.getUserId() != userId && !SessionManager.isOrganizer()) {
            throw new SecurityException("Access denied: you can only update your own profile.");
        }
        if (fullName == null || fullName.isBlank()) {
            throw new IllegalArgumentException("Full name is required.");
        }
        String cleanName = fullName.trim();
        if (cleanName.length() > 100) {
            throw new IllegalArgumentException("Full name cannot exceed 100 characters.");
        }
        String cleanDept = (department == null || department.isBlank()) ? null : department.trim();
        if (cleanDept != null && cleanDept.length() > 100) {
            throw new IllegalArgumentException("Department cannot exceed 100 characters.");
        }
        return userDAO.updateProfile(userId, cleanName, cleanDept);
    }

    public boolean setAccountStatus(long userId, String status) throws SQLException {
        Person organizer = SessionManager.requireOrganizer();
        if (userId <= 0) {
            throw new IllegalArgumentException("Invalid user ID.");
        }
        if (!"ACTIVE".equalsIgnoreCase(status) && !"INACTIVE".equalsIgnoreCase(status)) {
            throw new IllegalArgumentException("Account status must be ACTIVE or INACTIVE.");
        }
        if (organizer.getUserId() == userId && "INACTIVE".equalsIgnoreCase(status)) {
            throw new IllegalStateException("You cannot deactivate your own active administrator session.");
        }
        return userDAO.updateAccountStatus(userId, status.toUpperCase());
    }
}
