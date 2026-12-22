package com.sit.campusevents.models;

public enum UserRole {
    USER,
    ADMIN,

    // Retained for compatibility with the original project
    STUDENT,
    ORGANIZER;

    public boolean isOrganizerRole() {
        return this == ADMIN || this == ORGANIZER;
    }

    public boolean isStudentRole() {
        return this == USER || this == STUDENT;
    }

    public static UserRole fromDbRole(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("User role is required.");
        }
        return UserRole.valueOf(raw.trim().toUpperCase());
    }
}