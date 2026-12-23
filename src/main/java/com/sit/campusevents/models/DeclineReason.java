package com.sit.campusevents.models;

public class DeclineReason {

    private long reasonId;
    private String reasonCode;
    private String reasonLabel;
    private boolean requiresCustomText;
    private boolean active;

    public DeclineReason() {
    }

    public DeclineReason(long reasonId, String reasonCode, String reasonLabel,
                         boolean requiresCustomText, boolean active) {
        this.reasonId = reasonId;
        this.reasonCode = reasonCode;
        this.reasonLabel = reasonLabel;
        this.requiresCustomText = requiresCustomText;
        this.active = active;
    }

    public long getReasonId() {
        return reasonId;
    }

    public void setReasonId(long reasonId) {
        this.reasonId = reasonId;
    }

    public String getReasonCode() {
        return reasonCode;
    }

    public void setReasonCode(String reasonCode) {
        this.reasonCode = reasonCode;
    }

    public String getReasonLabel() {
        return reasonLabel;
    }

    public void setReasonLabel(String reasonLabel) {
        this.reasonLabel = reasonLabel;
    }

    public boolean isRequiresCustomText() {
        return requiresCustomText;
    }

    public void setRequiresCustomText(boolean requiresCustomText) {
        this.requiresCustomText = requiresCustomText;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    @Override
    public String toString() {
        return reasonLabel != null ? reasonLabel : reasonCode;
    }
}
