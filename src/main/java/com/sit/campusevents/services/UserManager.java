package com.sit.campusevents.services;

import com.sit.campusevents.dao.UserDAO;
import com.sit.campusevents.models.Person;
import com.sit.campusevents.utils.ValidationUtil;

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
        SessionManager.requireAdmin();
        return userDAO.listAllUsers();
    }

    public boolean updateProfile(long userId, String firstName, String lastName, String department)
            throws SQLException {
        Person current = SessionManager.requireLoggedIn();
        if (current.getUserId() != userId && !SessionManager.isAdmin()) {
            throw new SecurityException("Access denied: you can only update your own profile.");
        }
        String cleanFirst = ValidationUtil.validatePersonName(firstName, "First name");
        String cleanLast = ValidationUtil.validatePersonName(lastName, "Last name");
        String cleanDept = ValidationUtil.trimMax(department, 100, "Department");
        return userDAO.updateProfile(userId, cleanFirst, cleanLast, cleanDept);
    }

    public boolean updateProfile(long userId, String fullName, String department) throws SQLException {
        Person current = SessionManager.requireLoggedIn();
        if (current.getUserId() != userId && !SessionManager.isAdmin()) {
            throw new SecurityException("Access denied: you can only update your own profile.");
        }
        String cleanName = ValidationUtil.validatePersonName(fullName, "Full name");
        String cleanDept = ValidationUtil.trimMax(department, 100, "Department");
        return userDAO.updateProfile(userId, cleanName, cleanDept);
    }

    public boolean setAccountStatus(long userId, String status) throws SQLException {
        Person organizer = SessionManager.requireAdmin();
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
