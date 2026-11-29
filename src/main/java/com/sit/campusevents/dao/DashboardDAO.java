
package com.sit.campusevents.dao;

import com.sit.campusevents.config.DatabaseConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public class DashboardDAO {

    public DashboardStats getDashboardStats() throws SQLException {

        String sql = """
                SELECT
                    (SELECT COUNT(*) FROM events) AS total_events,
                    (SELECT COUNT(*) FROM events
                        WHERE event_status = 'PUBLISHED') AS published_events,
                    (SELECT COUNT(*) FROM registrations
                        WHERE registration_status = 'CONFIRMED') AS confirmed_registrations,
                    (SELECT COUNT(*) FROM guests) AS total_guests
                """;

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {

            if (resultSet.next()) {
                return new DashboardStats(
                        resultSet.getInt("total_events"),
                        resultSet.getInt("published_events"),
                        resultSet.getInt("confirmed_registrations"),
                        resultSet.getInt("total_guests")
                );
            }

            throw new SQLException("Could not retrieve dashboard statistics.");
        }
    }

    public record DashboardStats(
            int totalEvents,
            int publishedEvents,
            int confirmedRegistrations,
            int totalGuests
    ) {}
}
