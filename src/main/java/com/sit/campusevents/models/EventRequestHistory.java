package com.sit.campusevents.models;

import java.time.LocalDateTime;

public class EventRequestHistory {

    private long historyId;
    private long requestId;
    private long actorId;
    private String actorName;
    private HistoryActionType actionType;
    private String comments;
    private LocalDateTime createdAt;

    public EventRequestHistory() {
    }

    public EventRequestHistory(long historyId, long requestId, long actorId, String actorName,
                               HistoryActionType actionType, String comments, LocalDateTime createdAt) {
        this.historyId = historyId;
        this.requestId = requestId;
        this.actorId = actorId;
        this.actorName = actorName;
        this.actionType = actionType;
        this.comments = comments;
        this.createdAt = createdAt;
    }

    public long getHistoryId() { return historyId; }
    public void setHistoryId(long historyId) { this.historyId = historyId; }

    public long getRequestId() { return requestId; }
    public void setRequestId(long requestId) { this.requestId = requestId; }

    public long getActorId() { return actorId; }
    public void setActorId(long actorId) { this.actorId = actorId; }

    public String getActorName() { return actorName; }
    public void setActorName(String actorName) { this.actorName = actorName; }

    public HistoryActionType getActionType() { return actionType; }
    public void setActionType(HistoryActionType actionType) { this.actionType = actionType; }

    public String getComments() { return comments; }
    public void setComments(String comments) { this.comments = comments; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
