package com.sit.campusevents.services;

import com.sit.campusevents.models.Person;
import com.sit.campusevents.models.UserRole;

/**
 * Holds the authenticated user session and enforces role checks in the service layer.
 */
public final class SessionManager {

    private static volatile Person currentUser;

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

    public static boolean isAdmin() {
        Person user = currentUser;
        return user != null && user.getRole() == UserRole.ADMIN;
    }

    public static boolean isOrganizer() {
        Person user = currentUser;
        return user != null && user.getRole() != null && user.getRole().isOrganizerRole();
    }

    public static boolean isStudent() {
        Person user = currentUser;
        return user != null && user.getRole() != null && user.getRole().isStudentRole();
    }

    public static Person requireLoggedIn() {
        Person user = currentUser;
        if (user == null) {
            throw new SecurityException("Authentication is required.");
        }
        if (!user.isActive()) {
            throw new SecurityException("This account is inactive.");
        }
        return user;
    }

    public static Person requireAdmin() {
        Person user = requireLoggedIn();
        if (user.getRole() != UserRole.ADMIN) {
            throw new SecurityException("Access denied: Super Admin privileges are required.");
        }
        return user;
    }

    public static Person requireOrganizer() {
        Person user = requireLoggedIn();
        if (user.getRole() == null || !user.getRole().isOrganizerRole()) {
            throw new SecurityException("Access denied: organizer privileges are required.");
        }
        return user;
    }

    public static Person requireActiveStudent() {
        Person user = requireLoggedIn();
        if (user.getRole() == null || !user.getRole().isStudentRole()) {
            throw new SecurityException("Access denied: student account is required.");
        }
        return user;
    }

    public static void clearSession() {
        currentUser = null;
    }
}
