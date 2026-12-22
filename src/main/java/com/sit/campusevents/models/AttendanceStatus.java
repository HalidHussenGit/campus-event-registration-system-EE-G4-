package com.sit.campusevents.models;

public enum AttendanceStatus {
    PRESENT, ABSENT;

    public boolean isPresent() {
        return this == PRESENT;
    }

    public static AttendanceStatus fromString(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Attendance status is required.");
        }
        return AttendanceStatus.valueOf(value.trim().toUpperCase());
    }
}
