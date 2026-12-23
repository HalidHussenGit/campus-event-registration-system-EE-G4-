package com.sit.campusevents.models;

import java.time.LocalDateTime;

public class EventOrganizer {

    private long assignmentId;
    private long eventId;
    private String eventTitle;
    private long userId;
    private String userName;
    private String userEmail;
    private long assignedBy;
    private String assignedByName;
    private LocalDateTime assignedAt;
    private LocalDateTime revokedAt;
    private boolean active;

    public EventOrganizer() {
    }

    public EventOrganizer(long assignmentId, long eventId, String eventTitle, long userId,
                          String userName, String userEmail, long assignedBy, String assignedByName,
                          LocalDateTime assignedAt, LocalDateTime revokedAt, boolean active) {
        this.assignmentId = assignmentId;
        this.eventId = eventId;
        this.eventTitle = eventTitle;
        this.userId = userId;
        this.userName = userName;
        this.userEmail = userEmail;
        this.assignedBy = assignedBy;
        this.assignedByName = assignedByName;
        this.assignedAt = assignedAt;
        this.revokedAt = revokedAt;
        this.active = active;
    }

    public long getAssignmentId() { return assignmentId; }
    public void setAssignmentId(long assignmentId) { this.assignmentId = assignmentId; }

    public long getEventId() { return eventId; }
    public void setEventId(long eventId) { this.eventId = eventId; }

    public String getEventTitle() { return eventTitle; }
    public void setEventTitle(String eventTitle) { this.eventTitle = eventTitle; }

    public long getUserId() { return userId; }
    public void setUserId(long userId) { this.userId = userId; }

    public String getUserName() { return userName; }
    public void setUserName(String userName) { this.userName = userName; }

    public String getUserEmail() { return userEmail; }
    public void setUserEmail(String userEmail) { this.userEmail = userEmail; }

    public long getAssignedBy() { return assignedBy; }
    public void setAssignedBy(long assignedBy) { this.assignedBy = assignedBy; }

    public String getAssignedByName() { return assignedByName; }
    public void setAssignedByName(String assignedByName) { this.assignedByName = assignedByName; }

    public LocalDateTime getAssignedAt() { return assignedAt; }
    public void setAssignedAt(LocalDateTime assignedAt) { this.assignedAt = assignedAt; }

    public LocalDateTime getRevokedAt() { return revokedAt; }
    public void setRevokedAt(LocalDateTime revokedAt) { this.revokedAt = revokedAt; }

    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
