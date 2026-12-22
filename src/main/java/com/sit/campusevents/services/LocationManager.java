package com.sit.campusevents.services;

import com.sit.campusevents.dao.CampusLocationDAO;
import com.sit.campusevents.models.CampusLocation;

import java.sql.SQLException;
import java.util.List;

public class LocationManager {

    private final CampusLocationDAO locationDAO = new CampusLocationDAO();

    public List<CampusLocation> getActiveLocations() throws SQLException {
        return locationDAO.getAllActiveLocations();
    }

    public List<CampusLocation> getAllLocations() throws SQLException {
        SessionManager.requireOrganizer();
        return locationDAO.getAllLocations();
    }

    public List<String> getAllowedLocationTypes() {
        return locationDAO.getAllowedLocationTypes();
    }

    public CampusLocation addLocation(
            Long parentLocationId,
            String name,
            String type,
            String description,
            boolean active
    ) throws SQLException {
        SessionManager.requireOrganizer();
        validateLocationInputs(null, parentLocationId, name, type, description, active);

        CampusLocation location = new CampusLocation(0, parentLocationId, name.trim(), type.trim().toUpperCase(), null);
        location.setDescription(description == null ? null : description.trim());
        location.setActive(active);

        try {
            return locationDAO.addLocation(location);
        } catch (SQLException ex) {
            if ("23000".equals(ex.getSQLState())) {
                throw new IllegalArgumentException("A location with this name already exists under the selected parent.");
            }
            throw ex;
        }
    }

    public CampusLocation updateLocation(
            long locationId,
            Long parentLocationId,
            String name,
            String type,
            String description,
            boolean active
    ) throws SQLException {
        SessionManager.requireOrganizer();
        if (locationId <= 0) {
            throw new IllegalArgumentException("Invalid location ID.");
        }
        CampusLocation existing = locationDAO.getLocationById(locationId);
        if (existing == null) {
            throw new IllegalArgumentException("Location not found.");
        }
        validateLocationInputs(locationId, parentLocationId, name, type, description, active);
        if (!active && existing.isActive() && locationDAO.hasUpcomingPublishedEvents(locationId)) {
            throw new IllegalStateException(
                    "Cannot deactivate a campus location assigned to an upcoming published event."
            );
        }

        existing.setParentLocationId(parentLocationId);
        existing.setLocationName(name.trim());
        existing.setLocationType(type.trim().toUpperCase());
        existing.setDescription(description == null ? null : description.trim());
        existing.setActive(active);

        try {
            return locationDAO.updateLocation(existing);
        } catch (SQLException ex) {
            if ("23000".equals(ex.getSQLState())) {
                throw new IllegalArgumentException("A location with this name already exists under the selected parent.");
            }
            throw ex;
        }
    }

    public boolean setLocationActive(long locationId, boolean active) throws SQLException {
        SessionManager.requireOrganizer();
        if (locationId <= 0) {
            throw new IllegalArgumentException("Invalid location ID.");
        }
        if (!active && locationDAO.hasUpcomingPublishedEvents(locationId)) {
            throw new IllegalStateException(
                    "Cannot deactivate a campus location assigned to an upcoming published event."
            );
        }
        return locationDAO.setLocationActive(locationId, active);
    }

    private void validateLocationInputs(
            Long editingLocationId,
            Long parentLocationId,
            String name,
            String type,
            String description,
            boolean active
    ) throws SQLException {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Location name is required.");
        }
        if (name.trim().length() > 120) {
            throw new IllegalArgumentException("Location name cannot exceed 120 characters.");
        }
        if (type == null || type.isBlank()) {
            throw new IllegalArgumentException("Location type is required.");
        }
        List<String> allowedTypes = getAllowedLocationTypes();
        if (!allowedTypes.contains(type.trim().toUpperCase())) {
            throw new IllegalArgumentException("Unsupported location type '" + type + "'. Allowed: " + allowedTypes);
        }
        if (description != null && description.trim().length() > 255) {
            throw new IllegalArgumentException("Description cannot exceed 255 characters.");
        }
        if (parentLocationId != null) {
            if (parentLocationId <= 0) {
                throw new IllegalArgumentException("Invalid parent location.");
            }
            CampusLocation parent = locationDAO.getLocationById(parentLocationId);
            if (parent == null) {
                throw new IllegalArgumentException("Selected parent location does not exist.");
            }
            if (active && !parent.isActive()) {
                throw new IllegalStateException(
                        "Cannot assign an inactive parent location to an active location."
                );
            }
            if (editingLocationId != null && locationDAO.wouldCreateCycle(editingLocationId, parentLocationId)) {
                throw new IllegalArgumentException("Invalid parent selection: circular hierarchy is not allowed.");
            }
        }
    }
}
