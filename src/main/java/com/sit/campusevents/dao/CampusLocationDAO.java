<<<<<<< HEAD

=======
>>>>>>> d1a834f81d9dba9b23d0c0c847bf46d6813993ed
package com.sit.campusevents.dao;

import com.sit.campusevents.config.DatabaseConnection;
import com.sit.campusevents.models.CampusLocation;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class CampusLocationDAO {

    // Retrieve all active SIT campus locations
    public List<CampusLocation> getAllActiveLocations()
            throws SQLException {

        List<CampusLocation> locations = new ArrayList<>();

        String sql = """
                SELECT
                    c.location_id,
                    c.parent_location_id,
                    c.location_name,
                    c.location_type,
                    p.location_name AS parent_location_name
                FROM campus_locations c
                LEFT JOIN campus_locations p
                    ON c.parent_location_id = p.location_id
                WHERE c.is_active = TRUE
                ORDER BY
                    COALESCE(p.location_name, c.location_name),
                    CASE
                        WHEN c.parent_location_id IS NULL THEN 0
                        ELSE 1
                    END,
                    c.location_name
                """;

<<<<<<< HEAD
        try (Connection connection =
                     DatabaseConnection.getConnection();

             PreparedStatement statement =
                     connection.prepareStatement(sql);

=======
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
>>>>>>> d1a834f81d9dba9b23d0c0c847bf46d6813993ed
             ResultSet result = statement.executeQuery()) {

            while (result.next()) {

                long parentId = result.getLong("parent_location_id");

<<<<<<< HEAD
                Long parentLocationId = result.wasNull()
                        ? null
                        : parentId;
=======
                Long parentLocationId = result.wasNull() ? null : parentId;
>>>>>>> d1a834f81d9dba9b23d0c0c847bf46d6813993ed

                CampusLocation location = new CampusLocation(
                        result.getLong("location_id"),
                        parentLocationId,
                        result.getString("location_name"),
                        result.getString("location_type"),
                        result.getString("parent_location_name")
                );

                locations.add(location);
            }
        }

        return locations;
    }
}
