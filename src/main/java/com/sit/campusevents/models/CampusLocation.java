
package com.sit.campusevents.models;

public class CampusLocation {

    private long locationId;
    private Long parentLocationId;
    private String locationName;
    private String locationType;
    private String parentLocationName;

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

    public long getLocationId() {
        return locationId;
    }

    public Long getParentLocationId() {
        return parentLocationId;
    }

    public String getLocationName() {
        return locationName;
    }

    public String getLocationType() {
        return locationType;
    }

    public String getParentLocationName() {
        return parentLocationName;
    }

    public String getDisplayName() {

        if (parentLocationName == null) {
            return locationName + " (Entire building)";
        }

        return parentLocationName + " - " + locationName;
    }

    @Override
    public String toString() {
        return getDisplayName();
    }
}
