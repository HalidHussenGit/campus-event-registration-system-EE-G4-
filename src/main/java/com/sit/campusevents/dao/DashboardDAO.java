package com.sit.campusevents.dao;

import com.sit.campusevents.config.DatabaseConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class DashboardDAO {

    public DashboardStats getDashboardStats() throws SQLException {
        String sql = """
                SELECT
                    (SELECT COUNT(*) FROM events) AS total_events,
                    (SELECT COUNT(*) FROM events
                        WHERE event_status = 'PUBLISHED') AS published_events,
                    (SELECT COUNT(*) FROM events
                        WHERE event_status = 'PUBLISHED' AND start_datetime >= NOW()) AS upcoming_events,
                    (SELECT COUNT(*) FROM registrations
                        WHERE registration_status = 'CONFIRMED') AS confirmed_registrations,
                    (SELECT COUNT(*) FROM registrations
                        WHERE registration_status = 'WAITLISTED') AS waitlisted_registrations,
                    (SELECT COUNT(*) FROM guests) AS total_guests
                """;

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {

            if (resultSet.next()) {
                return new DashboardStats(
                        resultSet.getInt("total_events"),
                        resultSet.getInt("published_events"),
                        resultSet.getInt("upcoming_events"),
                        resultSet.getInt("confirmed_registrations"),
                        resultSet.getInt("waitlisted_registrations"),
                        resultSet.getInt("total_guests")
                );
            }
            throw new SQLException("Could not retrieve dashboard statistics.");
        }
    }

    public DashboardStats getOrganizerDashboardStats(long organizerId) throws SQLException {
        String sql = """
                SELECT
                    (SELECT COUNT(*) FROM events WHERE organizer_id = ?) AS total_events,
                    (SELECT COUNT(*) FROM events
                        WHERE organizer_id = ? AND event_status = 'PUBLISHED') AS published_events,
                    (SELECT COUNT(*) FROM events
                        WHERE organizer_id = ? AND event_status = 'PUBLISHED' AND start_datetime >= NOW()) AS upcoming_events,
                    (SELECT COUNT(*) FROM registrations r
                        INNER JOIN events e ON e.event_id = r.event_id
                        WHERE e.organizer_id = ? AND r.registration_status = 'CONFIRMED') AS confirmed_registrations,
                    (SELECT COUNT(*) FROM registrations r
                        INNER JOIN events e ON e.event_id = r.event_id
                        WHERE e.organizer_id = ? AND r.registration_status = 'WAITLISTED') AS waitlisted_registrations,
                    (SELECT COUNT(*) FROM guests g
                        INNER JOIN events e ON e.event_id = g.event_id
                        WHERE e.organizer_id = ?) AS total_guests
                """;

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            for (int i = 1; i <= 6; i++) {
                statement.setLong(i, organizerId);
            }
            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return new DashboardStats(
                            resultSet.getInt("total_events"),
                            resultSet.getInt("published_events"),
                            resultSet.getInt("upcoming_events"),
                            resultSet.getInt("confirmed_registrations"),
                            resultSet.getInt("waitlisted_registrations"),
                            resultSet.getInt("total_guests")
                    );
                }
            }
            throw new SQLException("Could not retrieve organizer dashboard statistics.");
        }
    }

    public List<DashboardEventRow> getOrganizerEventsOverview(long organizerId) throws SQLException {
        String sql = """
                SELECT e.event_id, e.title, e.category, e.event_status, e.start_datetime, e.capacity,
                       (SELECT COUNT(*) FROM registrations r
                        WHERE r.event_id = e.event_id AND r.registration_status = 'CONFIRMED') AS confirmed_count,
                       (SELECT COUNT(*) FROM registrations r
                        WHERE r.event_id = e.event_id AND r.registration_status = 'WAITLISTED') AS waitlisted_count
                FROM events e
                WHERE e.organizer_id = ?
                ORDER BY CASE
                    WHEN e.event_status = 'PUBLISHED' AND e.start_datetime >= NOW() THEN 0
                    WHEN e.event_status = 'DRAFT' THEN 1
                    ELSE 2
                END, e.start_datetime ASC
                LIMIT 10
                """;
        List<DashboardEventRow> rows = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setLong(1, organizerId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    rows.add(new DashboardEventRow(
                            rs.getLong("event_id"),
                            rs.getString("title"),
                            rs.getString("category"),
                            rs.getString("event_status"),
                            rs.getTimestamp("start_datetime").toLocalDateTime(),
                            rs.getInt("capacity"),
                            rs.getInt("confirmed_count"),
                            rs.getInt("waitlisted_count")
                    ));
                }
            }
        }
        return rows;
    }

    public record DashboardStats(
            int totalEvents,
            int publishedEvents,
            int upcomingEvents,
            int confirmedRegistrations,
            int waitlistedRegistrations,
            int totalGuests
    ) {}

    public record DashboardEventRow(
            long eventId,
            String title,
            String category,
            String status,
            LocalDateTime startDateTime,
            int capacity,
            int confirmedCount,
            int waitlistedCount
    ) {}
}
