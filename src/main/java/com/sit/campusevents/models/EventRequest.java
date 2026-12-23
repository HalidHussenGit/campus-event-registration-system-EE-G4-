package com.sit.campusevents.models;

import java.time.LocalDateTime;

public class EventRequest {

    private long requestId;
    private long requesterId;
    private String requesterName;
    private String requesterEmail;
    private String requesterContact;

    private String title;
    private String category;
    private String description;
    private String objectives;
    private String eventType;
    private String targetAudience;
    private int expectedParticipants;
    private LocalDateTime startDateTime;
    private LocalDateTime endDateTime;
    private long locationId;
    private String locationName;

    private String venueType;
    private String alternativeVenue;
    private String venueNeeds;
    private String organizingClub;
    private String extraContact;
    private String equipmentNeeds;
    private String technicalNeeds;
    private String specialArrangements;
    private boolean requiresTickets;
    private boolean registrationNeeded = true;
    private Integer requestedCapacity;
    private String notes;

    private RequestStatus requestStatus = RequestStatus.PENDING;
    private LocalDateTime submittedAt;
    private LocalDateTime reviewedAt;
    private Long reviewedBy;
    private String reviewerName;
    private Long declineReasonId;
    private String declineReasonLabel;
    private String customDeclineReason;
    private String reviewComments;
    private Long resultingEventId;

    public long getRequestId() { return requestId; }
    public void setRequestId(long requestId) { this.requestId = requestId; }

    public long getRequesterId() { return requesterId; }
    public void setRequesterId(long requesterId) { this.requesterId = requesterId; }

    public String getRequesterName() { return requesterName; }
    public void setRequesterName(String requesterName) { this.requesterName = requesterName; }

    public String getRequesterEmail() { return requesterEmail; }
    public void setRequesterEmail(String requesterEmail) { this.requesterEmail = requesterEmail; }

    public String getRequesterContact() { return requesterContact; }
    public void setRequesterContact(String requesterContact) { this.requesterContact = requesterContact; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getObjectives() { return objectives; }
    public void setObjectives(String objectives) { this.objectives = objectives; }

    public String getEventType() { return eventType; }
    public void setEventType(String eventType) { this.eventType = eventType; }

    public String getTargetAudience() { return targetAudience; }
    public void setTargetAudience(String targetAudience) { this.targetAudience = targetAudience; }

    public int getExpectedParticipants() { return expectedParticipants; }
    public void setExpectedParticipants(int expectedParticipants) { this.expectedParticipants = expectedParticipants; }

    public LocalDateTime getStartDateTime() { return startDateTime; }
    public void setStartDateTime(LocalDateTime startDateTime) { this.startDateTime = startDateTime; }

    public LocalDateTime getEndDateTime() { return endDateTime; }
    public void setEndDateTime(LocalDateTime endDateTime) { this.endDateTime = endDateTime; }

    public long getLocationId() { return locationId; }
    public void setLocationId(long locationId) { this.locationId = locationId; }

    public String getLocationName() { return locationName; }
    public void setLocationName(String locationName) { this.locationName = locationName; }

    public String getVenueType() { return venueType; }
    public void setVenueType(String venueType) { this.venueType = venueType; }

    public String getAlternativeVenue() { return alternativeVenue; }
    public void setAlternativeVenue(String alternativeVenue) { this.alternativeVenue = alternativeVenue; }

    public String getVenueNeeds() { return venueNeeds; }
    public void setVenueNeeds(String venueNeeds) { this.venueNeeds = venueNeeds; }

    public String getOrganizingClub() { return organizingClub; }
    public void setOrganizingClub(String organizingClub) { this.organizingClub = organizingClub; }

    public String getExtraContact() { return extraContact; }
    public void setExtraContact(String extraContact) { this.extraContact = extraContact; }

    public String getEquipmentNeeds() { return equipmentNeeds; }
    public void setEquipmentNeeds(String equipmentNeeds) { this.equipmentNeeds = equipmentNeeds; }

    public String getTechnicalNeeds() { return technicalNeeds; }
    public void setTechnicalNeeds(String technicalNeeds) { this.technicalNeeds = technicalNeeds; }

    public String getSpecialArrangements() { return specialArrangements; }
    public void setSpecialArrangements(String specialArrangements) { this.specialArrangements = specialArrangements; }

    public boolean isRequiresTickets() { return requiresTickets; }
    public void setRequiresTickets(boolean requiresTickets) { this.requiresTickets = requiresTickets; }

    public boolean isRegistrationNeeded() { return registrationNeeded; }
    public void setRegistrationNeeded(boolean registrationNeeded) { this.registrationNeeded = registrationNeeded; }

    public Integer getRequestedCapacity() { return requestedCapacity; }
    public void setRequestedCapacity(Integer requestedCapacity) { this.requestedCapacity = requestedCapacity; }

    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }

    public RequestStatus getRequestStatus() { return requestStatus; }
    public void setRequestStatus(RequestStatus requestStatus) { this.requestStatus = requestStatus; }

    public LocalDateTime getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(LocalDateTime submittedAt) { this.submittedAt = submittedAt; }

    public LocalDateTime getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(LocalDateTime reviewedAt) { this.reviewedAt = reviewedAt; }

    public Long getReviewedBy() { return reviewedBy; }
    public void setReviewedBy(Long reviewedBy) { this.reviewedBy = reviewedBy; }

    public String getReviewerName() { return reviewerName; }
    public void setReviewerName(String reviewerName) { this.reviewerName = reviewerName; }

    public Long getDeclineReasonId() { return declineReasonId; }
    public void setDeclineReasonId(Long declineReasonId) { this.declineReasonId = declineReasonId; }

    public String getDeclineReasonLabel() { return declineReasonLabel; }
    public void setDeclineReasonLabel(String declineReasonLabel) { this.declineReasonLabel = declineReasonLabel; }

    public String getCustomDeclineReason() { return customDeclineReason; }
    public void setCustomDeclineReason(String customDeclineReason) { this.customDeclineReason = customDeclineReason; }

    public String getReviewComments() { return reviewComments; }
    public void setReviewComments(String reviewComments) { this.reviewComments = reviewComments; }

    public Long getResultingEventId() { return resultingEventId; }
    public void setResultingEventId(Long resultingEventId) { this.resultingEventId = resultingEventId; }

    public String getFormattedDeclineReason() {
        if (declineReasonLabel == null && customDeclineReason == null) {
            return "";
        }
        if (customDeclineReason != null && !customDeclineReason.isBlank()) {
            return declineReasonLabel != null
                    ? declineReasonLabel + ": " + customDeclineReason
                    : customDeclineReason;
        }
        return declineReasonLabel != null ? declineReasonLabel : "";
    }
}
