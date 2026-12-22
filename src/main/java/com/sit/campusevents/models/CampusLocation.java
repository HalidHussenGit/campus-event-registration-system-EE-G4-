package com.sit.campusevents.models;

import java.time.LocalDateTime;
import java.util.Objects;

public class CampusLocation {

    private long locationId;
    private Long parentLocationId;
    private String locationName;
    private String locationType;
    private String parentLocationName;
    private String description;
    private boolean active = true;
    private LocalDateTime createdAt;
    private String hierarchyPath;

    public CampusLocation(
            long locationId,
            Long parentLocationId,
            String locationName,
            String locationType,
            String parentLocationName
    ) {
        this.locationId = locationId;
        this.parentLocationId = parentLocationId;
        this.locationName = locationName;
        this.locationType = locationType;
        this.parentLocationName = parentLocationName;
    }

    public CampusLocation(
            long locationId,
            Long parentLocationId,
            String locationName,
            String locationType,
            String parentLocationName,
            String description,
            boolean active,
            LocalDateTime createdAt,
            String hierarchyPath
    ) {
        this(locationId, parentLocationId, locationName, locationType, parentLocationName);
        this.description = description;
        this.active = active;
        this.createdAt = createdAt;
        this.hierarchyPath = hierarchyPath;
    }

    public long getLocationId() {
        return locationId;
    }

    public void setLocationId(long locationId) {
        this.locationId = locationId;
    }

    public Long getParentLocationId() {
        return parentLocationId;
    }

    public void setParentLocationId(Long parentLocationId) {
        this.parentLocationId = parentLocationId;
    }

    public String getLocationName() {
        return locationName;
    }

    public void setLocationName(String locationName) {
        this.locationName = locationName;
    }

    public String getLocationType() {
        return locationType;
    }

    public void setLocationType(String locationType) {
        this.locationType = locationType;
    }

    public String getParentLocationName() {
        return parentLocationName;
    }

    public void setParentLocationName(String parentLocationName) {
        this.parentLocationName = parentLocationName;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public String getHierarchyPath() {
        return hierarchyPath;
    }

    public void setHierarchyPath(String hierarchyPath) {
        this.hierarchyPath = hierarchyPath;
    }

    public String getDisplayName() {
        String safeName = locationName != null ? locationName : "";
        if (hierarchyPath != null && !hierarchyPath.isBlank()) {
            return hierarchyPath + " [" + locationType + "]";
        }
        if (parentLocationName == null) {
            return safeName + " (Entire building)";
        }
        return parentLocationName + " - " + safeName;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof CampusLocation other)) return false;
        return locationId > 0 && locationId == other.locationId;
    }

    @Override
    public int hashCode() {
        return locationId > 0 ? Objects.hash(locationId) : System.identityHashCode(this);
    }

    @Override
    public String toString() {
        return getDisplayName();
    }
}
