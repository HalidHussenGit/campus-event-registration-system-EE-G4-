package com.sit.campusevents.models;

public enum RequestStatus {
    PENDING,
    APPROVED,
    DECLINED,
    REVISION_REQUESTED;

    public boolean canUserRevise() {
        return this == REVISION_REQUESTED;
    }

    public boolean canAdminReview() {
        return this == PENDING;
    }
}
