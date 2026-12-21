package com.sit.campusevents.services;

import com.sit.campusevents.models.Person;
import com.sit.campusevents.models.UserRole;

/**
 * Holds the authenticated user session and enforces role checks in the service layer.
 */
public final class SessionManager {

    private static Person currentUser;

    private SessionManager() {
    }

    public static void setCurrentUser(Person user) {
        currentUser = user;
    }

    public static Person getCurrentUser() {
        return currentUser;
    }

    public static boolean isLoggedIn() {
        return currentUser != null;
    }

    public static boolean isOrganizer() {
        if (currentUser == null || currentUser.getRole() == null) {
            return false;
        }
        UserRole role = currentUser.getRole();
        return role == UserRole.ADMIN || role == UserRole.ORGANIZER;
    }

    public static boolean isStudent() {
        if (currentUser == null || currentUser.getRole() == null) {
            return false;
        }
        UserRole role = currentUser.getRole();
        return role == UserRole.USER || role == UserRole.STUDENT;
    }

    public static Person requireLoggedIn() {
        if (currentUser == null) {
            throw new SecurityException("Authentication is required.");
        }
        if (!"ACTIVE".equalsIgnoreCase(currentUser.getAccountStatus())) {
            throw new SecurityException("This account is inactive.");
        }
        return currentUser;
    }

    public static Person requireOrganizer() {
        Person user = requireLoggedIn();
        if (!isOrganizer()) {
            throw new SecurityException("Access denied: organizer privileges are required.");
        }
        return user;
    }

    public static void clearSession() {
        currentUser = null;
    }
}
