package com.sit.campusevents.models;

public enum EventStatus {
    DRAFT, PUBLISHED, CANCELLED, COMPLETED;

    public boolean isPubliclyVisible() {
        return this == PUBLISHED;
    }

    public boolean canTransitionTo(EventStatus target) {
        if (target == null) {
            return false;
        }
        if (this == target) {
            return true;
        }
        if (this == COMPLETED || this == CANCELLED) {
            return false;
        }
        if (this == DRAFT && target == COMPLETED) {
            return false;
        }
        return true;
    }
}
