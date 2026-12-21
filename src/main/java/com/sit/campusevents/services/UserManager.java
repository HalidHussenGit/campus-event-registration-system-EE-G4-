package com.sit.campusevents.services;

import com.sit.campusevents.dao.UserDAO;
import com.sit.campusevents.models.Person;

import java.sql.SQLException;

/**
 * Provides user profile lookup operations.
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
}
