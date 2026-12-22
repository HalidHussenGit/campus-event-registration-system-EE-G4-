package com.sit.campusevents.dao;

import com.sit.campusevents.config.DatabaseConnection;
import com.sit.campusevents.models.CampusLocation;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class CampusLocationDAO {

    private static final String TREE_CTE = """
            WITH RECURSIVE loc_tree AS (
                SELECT location_id, parent_location_id, location_name, location_type,
                       description, is_active, created_at,
                       CAST(location_name AS CHAR(500)) AS hierarchy_path,
                       CAST(NULL AS CHAR(120)) AS parent_location_name
                FROM campus_locations
                WHERE parent_location_id IS NULL
                UNION ALL
                SELECT c.location_id, c.parent_location_id, c.location_name, c.location_type,
                       c.description, c.is_active, c.created_at,
                       CONCAT(t.hierarchy_path, ' > ', c.location_name) AS hierarchy_path,
                       t.location_name AS parent_location_name
                FROM campus_locations c
                INNER JOIN loc_tree t ON c.parent_location_id = t.location_id
            )
            """;

    // Retrieve all active SIT campus locations
    public List<CampusLocation> getAllActiveLocations() throws SQLException {
        return queryLocations(true);
    }

    // Retrieve all SIT campus locations (active and inactive)
    public List<CampusLocation> getAllLocations() throws SQLException {
        return queryLocations(false);
    }

    private List<CampusLocation> queryLocations(boolean activeOnly) throws SQLException {
        List<CampusLocation> locations = new ArrayList<>();
        String whereClause = activeOnly ? "WHERE is_active = TRUE " : "";
        String sql = TREE_CTE + "SELECT * FROM loc_tree " + whereClause + "ORDER BY hierarchy_path";

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet result = statement.executeQuery()) {
            while (result.next()) {
                locations.add(mapLocation(result));
            }
        }
        return locations;
    }

    public CampusLocation getLocationById(long locationId) throws SQLException {
        String sql = TREE_CTE + "SELECT * FROM loc_tree WHERE location_id = ?";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, locationId);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? mapLocation(result) : null;
            }
        }
    }

    public CampusLocation addLocation(CampusLocation location) throws SQLException {
        String sql = """
                INSERT INTO campus_locations
                (parent_location_id, location_name, location_type, description, is_active)
                VALUES (?, ?, ?, ?, ?)
                """;
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            if (location.getParentLocationId() == null) {
                statement.setNull(1, Types.BIGINT);
            } else {
                statement.setLong(1, location.getParentLocationId());
            }
            statement.setString(2, location.getLocationName());
            statement.setString(3, location.getLocationType());
            statement.setString(4, location.getDescription());
            statement.setBoolean(5, location.isActive());

            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (keys.next()) {
                    location.setLocationId(keys.getLong(1));
                }
            }
            return getLocationById(location.getLocationId());
        }
    }

    public CampusLocation updateLocation(CampusLocation location) throws SQLException {
        String sql = """
                UPDATE campus_locations
                SET parent_location_id = ?, location_name = ?, location_type = ?, description = ?, is_active = ?
                WHERE location_id = ?
                """;
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            if (location.getParentLocationId() == null) {
                statement.setNull(1, Types.BIGINT);
            } else {
                statement.setLong(1, location.getParentLocationId());
            }
            statement.setString(2, location.getLocationName());
            statement.setString(3, location.getLocationType());
            statement.setString(4, location.getDescription());
            statement.setBoolean(5, location.isActive());
            statement.setLong(6, location.getLocationId());

            int updated = statement.executeUpdate();
            if (updated == 0) {
                throw new IllegalArgumentException("Campus location not found.");
            }
            return getLocationById(location.getLocationId());
        }
    }

    public boolean setLocationActive(long locationId, boolean active) throws SQLException {
        String sql = "UPDATE campus_locations SET is_active = ? WHERE location_id = ?";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setBoolean(1, active);
            statement.setLong(2, locationId);
            return statement.executeUpdate() > 0;
        }
    }

    public boolean wouldCreateCycle(long locationId, Long candidateParentId) throws SQLException {
        if (candidateParentId == null) {
            return false;
        }
        if (candidateParentId == locationId) {
            return true;
        }
        String sql = "SELECT parent_location_id FROM campus_locations WHERE location_id = ?";
        Long current = candidateParentId;
        int guard = 0;
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            while (current != null && guard++ < 100) {
                if (current == locationId) {
                    return true;
                }
                statement.setLong(1, current);
                try (ResultSet rs = statement.executeQuery()) {
                    if (!rs.next()) {
                        break;
                    }
                    long nextParent = rs.getLong("parent_location_id");
                    current = rs.wasNull() ? null : nextParent;
                }
            }
        }
        return false;
    }

    public boolean allLocationsExistAndActive(List<Long> locationIds) throws SQLException {
        if (locationIds == null || locationIds.isEmpty()) {
            return false;
        }
        String placeholders = String.join(",", locationIds.stream().map(id -> "?").toList());
        String sql = "SELECT COUNT(*) FROM campus_locations WHERE is_active = TRUE AND location_id IN (" + placeholders + ")";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            for (int i = 0; i < locationIds.size(); i++) {
                statement.setLong(i + 1, locationIds.get(i));
            }
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next() && rs.getInt(1) == locationIds.size();
            }
        }
    }

    public boolean hasUpcomingPublishedEvents(long locationId) throws SQLException {
        String sql = """
                SELECT 1
                FROM event_locations el
                INNER JOIN events e ON e.event_id = el.event_id
                WHERE el.location_id = ?
                  AND e.event_status = 'PUBLISHED'
                  AND e.end_datetime >= NOW()
                LIMIT 1
                """;
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, locationId);
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next();
            }
        }
    }

    public List<Long> getAncestorAndDescendantIds(long locationId) throws SQLException {
        String sql = """
                WITH RECURSIVE
                ancestors AS (
                    SELECT location_id, parent_location_id FROM campus_locations WHERE location_id = ?
                    UNION ALL
                    SELECT p.location_id, p.parent_location_id
                    FROM campus_locations p
                    INNER JOIN ancestors a ON a.parent_location_id = p.location_id
                ),
                descendants AS (
                    SELECT location_id FROM campus_locations WHERE location_id = ?
                    UNION ALL
                    SELECT c.location_id
                    FROM campus_locations c
                    INNER JOIN descendants d ON c.parent_location_id = d.location_id
                )
                SELECT location_id FROM ancestors
                UNION
                SELECT location_id FROM descendants
                """;
        List<Long> ids = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, locationId);
            statement.setLong(2, locationId);
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    ids.add(rs.getLong("location_id"));
                }
            }
        }
        return ids;
    }

    public List<String> getAllowedLocationTypes() {
        List<String> defaults = List.of("BUILDING", "FLOOR", "ROOM", "ROOFTOP", "AREA");
        String sql = """
                SELECT COLUMN_TYPE
                FROM information_schema.COLUMNS
                WHERE TABLE_SCHEMA = DATABASE()
                  AND TABLE_NAME = 'campus_locations'
                  AND COLUMN_NAME = 'location_type'
                """;
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet rs = statement.executeQuery()) {
            if (rs.next()) {
                String colType = rs.getString("COLUMN_TYPE");
                List<String> parsed = new ArrayList<>();
                Matcher matcher = Pattern.compile("'([^']+)'").matcher(colType);
                while (matcher.find()) {
                    parsed.add(matcher.group(1));
                }
                if (!parsed.isEmpty()) {
                    return parsed;
                }
            }
        } catch (SQLException ignored) {
            // Fall back to baseline enum values if metadata query is unavailable
        }
        return defaults;
    }

    private CampusLocation mapLocation(ResultSet result) throws SQLException {
        long parentId = result.getLong("parent_location_id");
        Long parentLocationId = result.wasNull() ? null : parentId;
        Timestamp created = result.getTimestamp("created_at");

        return new CampusLocation(
                result.getLong("location_id"),
                parentLocationId,
                result.getString("location_name"),
                result.getString("location_type"),
                result.getString("parent_location_name"),
                result.getString("description"),
                result.getBoolean("is_active"),
                created == null ? null : created.toLocalDateTime(),
                result.getString("hierarchy_path")
        );
    }
}
