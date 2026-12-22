package com.sit.campusevents.models;

public enum RegistrationStatus {
    CONFIRMED, WAITLISTED, CANCELLED;

    public boolean consumesCapacity() {
        return this == CONFIRMED;
    }

    public boolean isActive() {
        return this != CANCELLED;
    }
}
