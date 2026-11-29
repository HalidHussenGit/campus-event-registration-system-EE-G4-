

package com.sit.campusevents.dao;

import com.sit.campusevents.config.DatabaseConnection;
import com.sit.campusevents.models.Registration;
import com.sit.campusevents.models.RegistrationStatus;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

public class RegistrationDAO {

    // Adds a new registration to the database
    public long addRegistration(Registration registration) throws SQLException {

        String sql = """
                INSERT INTO registrations
                (user_id, event_id, ticket_type_id, registration_status,
                 registered_at, attendee_name, attendee_email,
                 attendee_phone, booking_reference)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     sql, PreparedStatement.RETURN_GENERATED_KEYS)) {

            if (registration.getUserId() == null) {
                statement.setNull(1, Types.BIGINT);
            } else {
                statement.setLong(1, registration.getUserId());
            }

            statement.setLong(2, registration.getEventId());
            statement.setLong(3, registration.getTicketTypeId());
            statement.setString(4, registration.getRegistrationStatus().name());

            if (registration.getRegisteredAt() == null) {
                statement.setTimestamp(5, null);
            } else {
                statement.setTimestamp(5,
                        Timestamp.valueOf(registration.getRegisteredAt()));
            }

            statement.setString(6, registration.getAttendeeName());
            statement.setString(7, registration.getAttendeeEmail());
            statement.setString(8, registration.getAttendeePhone());
            statement.setString(9, registration.getBookingReference());

            statement.executeUpdate();

            try (ResultSet generatedKeys = statement.getGeneratedKeys()) {
                if (generatedKeys.next()) {
                    return generatedKeys.getLong(1);
                }
            }
        }

        throw new SQLException("Creating registration failed. No ID was returned.");
    }

    // Retrieves a registration using its ID
    public Registration getRegistrationById(long registrationId)
            throws SQLException {

        String sql = "SELECT * FROM registrations WHERE registration_id = ?";

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setLong(1, registrationId);

            try (ResultSet resultSet = statement.executeQuery()) {

                if (resultSet.next()) {
                    return mapRegistration(resultSet);
                }
            }
        }

        return null;
    }

    // Retrieves all registrations belonging to a user
    public List<Registration> getRegistrationsByUser(long userId)
            throws SQLException {

        List<Registration> registrations = new ArrayList<>();

        String sql = "SELECT * FROM registrations WHERE user_id = ?";

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setLong(1, userId);

            try (ResultSet resultSet = statement.executeQuery()) {

                while (resultSet.next()) {
                    registrations.add(mapRegistration(resultSet));
                }
            }
        }

        return registrations;
    }

    // Retrieves all registrations
    public List<Registration> getAllRegistrations() throws SQLException {

        List<Registration> registrations = new ArrayList<>();

        String sql = "SELECT * FROM registrations";

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {

            while (resultSet.next()) {
                registrations.add(mapRegistration(resultSet));
            }
        }

        return registrations;
    }

    // Updates the status of a registration
    public boolean updateRegistrationStatus(long registrationId,
                                            RegistrationStatus status)
            throws SQLException {

        String sql = """
                UPDATE registrations
                SET registration_status = ?
                WHERE registration_id = ?
                """;

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, status.name());
            statement.setLong(2, registrationId);

            return statement.executeUpdate() > 0;
        }
    }

    // Counts confirmed registrations for a particular ticket type
    public int getConfirmedCount(long eventId, long ticketTypeId)
            throws SQLException {

        String sql = """
                SELECT COUNT(*) FROM registrations
                WHERE event_id = ?
                AND ticket_type_id = ?
                AND registration_status = 'CONFIRMED'
                """;

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setLong(1, eventId);
            statement.setLong(2, ticketTypeId);

            try (ResultSet resultSet = statement.executeQuery()) {

                if (resultSet.next()) {
                    return resultSet.getInt(1);
                }
            }
        }

        return 0;
    }

    // Counts waitlisted registrations for a particular ticket type
    public int getWaitlistedCount(long eventId, long ticketTypeId)
            throws SQLException {

        String sql = """
                SELECT COUNT(*) FROM registrations
                WHERE event_id = ?
                AND ticket_type_id = ?
                AND registration_status = 'WAITLISTED'
                """;

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setLong(1, eventId);
            statement.setLong(2, ticketTypeId);

            try (ResultSet resultSet = statement.executeQuery()) {

                if (resultSet.next()) {
                    return resultSet.getInt(1);
                }
            }
        }

        return 0;
    }

    // Checks whether an email has already been used for an event
    public boolean hasRegistrationForEventAndEmail(String attendeeEmail,
                                                    long eventId)
            throws SQLException {

        String sql = """
                SELECT COUNT(*) FROM registrations
                WHERE attendee_email = ?
                AND event_id = ?
                """;

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, attendeeEmail);
            statement.setLong(2, eventId);

            try (ResultSet resultSet = statement.executeQuery()) {

                if (resultSet.next()) {
                    return resultSet.getInt(1) > 0;
                }
            }
        }

        return false;
    }

    // Converts a database record into a Registration object
    private Registration mapRegistration(ResultSet resultSet)
            throws SQLException {

        long userIdValue = resultSet.getLong("user_id");
        Long userId = resultSet.wasNull() ? null : userIdValue;

        Timestamp timestamp = resultSet.getTimestamp("registered_at");

        return new Registration(
                resultSet.getLong("registration_id"),
                userId,
                resultSet.getLong("event_id"),
                resultSet.getLong("ticket_type_id"),
                RegistrationStatus.valueOf(
                        resultSet.getString("registration_status")),
                timestamp == null ? null : timestamp.toLocalDateTime(),
                resultSet.getString("attendee_name"),
                resultSet.getString("attendee_email"),
                resultSet.getString("attendee_phone"),
                resultSet.getString("booking_reference")
        );
    }
}
