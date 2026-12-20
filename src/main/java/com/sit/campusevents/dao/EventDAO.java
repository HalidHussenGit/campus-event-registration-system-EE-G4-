
package com.sit.campusevents.dao;

import com.sit.campusevents.config.DatabaseConnection;
import com.sit.campusevents.models.Event;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;

public class EventDAO {

    public void saveEvent(Event event) throws SQLException {

        if (event.getLocationIds() == null ||
                event.getLocationIds().isEmpty()) {
            throw new IllegalArgumentException(
                    "An event must have at least one campus location."
            );
        }

        String eventSql = """
                INSERT INTO events (
                    organizer_id,
                    title,
                    description,
                    category,
                    start_datetime,
                    end_datetime,
                    registration_deadline,
                    capacity,
                    event_status
                )
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;

        String locationSql = """
                INSERT INTO event_locations (
                    event_id,
                    location_id
                )
                VALUES (?, ?)
                """;

        try (Connection connection =
                     DatabaseConnection.getConnection()) {

            connection.setAutoCommit(false);

            try {

                long generatedEventId;

                // Save the main event
                try (PreparedStatement statement =
                             connection.prepareStatement(
                                     eventSql,
                                     Statement.RETURN_GENERATED_KEYS
                             )) {

                    statement.setLong(1, event.getOrganizerId());
                    statement.setString(2, event.getTitle());
                    statement.setString(3, event.getDescription());
                    statement.setString(4, event.getCategory());

                    statement.setTimestamp(
                            5,
                            Timestamp.valueOf(event.getStartDateTime())
                    );

                    statement.setTimestamp(
                            6,
                            Timestamp.valueOf(event.getEndDateTime())
                    );

                    statement.setTimestamp(
                            7,
                            Timestamp.valueOf(
                                    event.getRegistrationDeadline()
                            )
                    );

                    statement.setInt(8, event.getCapacity());

                    statement.setString(
                            9,
                            event.getEventStatus().name()
                    );

                    statement.executeUpdate();

                    try (ResultSet keys = statement.getGeneratedKeys()) {

                        if (!keys.next()) {
                            throw new SQLException(
                                    "Failed to create the event."
                            );
                        }

                        generatedEventId = keys.getLong(1);
                    }
                }

                // Assign all selected SIT locations to the event
                try (PreparedStatement statement =
                             connection.prepareStatement(locationSql)) {

                    for (Long locationId : event.getLocationIds()) {

                        if (locationId == null) {
                            throw new SQLException(
                                    "Invalid campus location ID."
                            );
                        }

                        statement.setLong(1, generatedEventId);
                        statement.setLong(2, locationId);

                        statement.addBatch();
                    }

                    statement.executeBatch();
                }

                connection.commit();

                event.setEventId(generatedEventId);

            } catch (SQLException | RuntimeException exception) {

                connection.rollback();
                throw exception;
            }
        }
    }
}
