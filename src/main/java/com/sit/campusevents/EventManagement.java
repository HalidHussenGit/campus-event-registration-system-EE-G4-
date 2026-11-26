package com.sit.campusevents;

public class EventManagement {
    private String eventName;
    private int eventId; // private final int eventId to make it super secure
    private String eventDate;
    private String eventTime;
    private String eventVenue;
    private int eventCapacity;

    // Constructors
    public EventManagement(String eventName, int eventId, String eventDate, String eventTime, String eventVenue, int eventCapacity) {
        this.eventName = eventName;
        this.eventId = eventId;
        this.eventDate = eventDate;
        this.eventTime = eventTime;
        this.eventVenue = eventVenue;
        // Event cannot have a capacity of lessthan 1
        if (eventCapacity < 1) {
            throw new IllegalArgumentException("Event capacity must be at least 1."); // Event Capacity cant be less than 1, or we can use if statement in the event manager to handle this.
        }
        this.eventCapacity = eventCapacity;
    }

    // Getters and Setters
    public String getEventName() {
        return eventName;
    }
    public void setEventName(String eventName) {
        this.eventName = eventName;
    }
    public int getEventId() {
        return eventId;
    }
    public String getEventDate() {
        return eventDate;
    }
    public void setEventDate(String eventDate) {
        this.eventDate = eventDate;
    }
    public String getEventTime() {
        return eventTime;
    }
    public void setEventTime(String eventTime) {
        this.eventTime = eventTime;
    }
    public String getEventVenue() {
        return eventVenue;
    }
    public void setEventVenue(String eventVenue) {
        this.eventVenue = eventVenue;
    }
    public int getEventCapacity() {
        return eventCapacity;
    }
    public void setEventCapacity(int eventCapacity) {
        if (eventCapacity < 1) {
            throw new IllegalArgumentException("Event Capacity cannt be less than 1.");
        }
        this.eventCapacity = eventCapacity;
    }

}
