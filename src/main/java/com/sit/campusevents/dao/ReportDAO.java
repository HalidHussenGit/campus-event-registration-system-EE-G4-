package com.sit.campusevents.dao;

import com.sit.campusevents.config.DatabaseConnection;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class ReportDAO {

    public record EventSummaryMetrics(
            int totalEvents,
            int draftEvents,
            int publishedEvents,
            int cancelledEvents,
            int completedEvents,
            int upcomingPublishedEvents
    ) {}

    public record CategoryBreakdownRow(
            String category,
            int eventCount,
            int totalCapacity
    ) {}

    public record EventRegistrationReportRow(
            long eventId,
            String eventTitle,
            String status,
            int capacity,
            int confirmed,
            int waitlisted,
            int cancelled,
            int present,
            int absent,
            double attendanceRatePercent,
            int totalGuests,
            int confirmedGuests,
            int presentGuests
    ) {}

    public record TicketUtilizationRow(
            long eventId,
            String eventTitle,
            String ticketName,
            BigDecimal price,
            int ticketCapacity,
            int confirmedCount,
            double utilizationPercent,
            BigDecimal confirmedRevenue
    ) {}

    public EventSummaryMetrics getEventSummaryMetrics(long organizerId) throws SQLException {
        String sql = """
                SELECT
                    COUNT(*) AS total_events,
                    COALESCE(SUM(CASE WHEN event_status = 'DRAFT' THEN 1 ELSE 0 END), 0) AS draft_events,
                    COALESCE(SUM(CASE WHEN event_status = 'PUBLISHED' THEN 1 ELSE 0 END), 0) AS published_events,
                    COALESCE(SUM(CASE WHEN event_status = 'CANCELLED' THEN 1 ELSE 0 END), 0) AS cancelled_events,
                    COALESCE(SUM(CASE WHEN event_status = 'COMPLETED' THEN 1 ELSE 0 END), 0) AS completed_events,
                    COALESCE(SUM(CASE WHEN event_status = 'PUBLISHED' AND start_datetime >= NOW() THEN 1 ELSE 0 END), 0) AS upcoming_published
                FROM events
                WHERE organizer_id = ?
                """;
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setLong(1, organizerId);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return new EventSummaryMetrics(
                            rs.getInt("total_events"),
                            rs.getInt("draft_events"),
                            rs.getInt("published_events"),
                            rs.getInt("cancelled_events"),
                            rs.getInt("completed_events"),
                            rs.getInt("upcoming_published")
                    );
                }
            }
        }
        return new EventSummaryMetrics(0, 0, 0, 0, 0, 0);
    }

    public List<CategoryBreakdownRow> getCategoryBreakdown(long organizerId) throws SQLException {
        String sql = """
                SELECT COALESCE(NULLIF(TRIM(category), ''), 'Uncategorized') AS category_name,
                       COUNT(*) AS event_count,
                       COALESCE(SUM(capacity), 0) AS total_capacity
                FROM events
                WHERE organizer_id = ?
                GROUP BY category_name
                ORDER BY event_count DESC, category_name ASC
                """;
        List<CategoryBreakdownRow> rows = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setLong(1, organizerId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    rows.add(new CategoryBreakdownRow(
                            rs.getString("category_name"),
                            rs.getInt("event_count"),
                            rs.getInt("total_capacity")
                    ));
                }
            }
        }
        return rows;
    }

    public List<EventRegistrationReportRow> getEventRegistrationAndAttendanceReport(long organizerId)
            throws SQLException {
        String sql = """
                SELECT e.event_id, e.title, e.event_status, e.capacity,
                       COALESCE(reg.confirmed_cnt, 0) AS confirmed_cnt,
                       COALESCE(reg.waitlisted_cnt, 0) AS waitlisted_cnt,
                       COALESCE(reg.cancelled_cnt, 0) AS cancelled_cnt,
                       COALESCE(att.present_cnt, 0) AS present_cnt,
                       COALESCE(att.absent_cnt, 0) AS absent_cnt,
                       COALESCE(gst.total_guests, 0) AS total_guests,
                       COALESCE(gst.confirmed_guests, 0) AS confirmed_guests,
                       COALESCE(gst.present_guests, 0) AS present_guests
                FROM events e
                LEFT JOIN (
                    SELECT event_id,
                           SUM(CASE WHEN registration_status = 'CONFIRMED' THEN 1 ELSE 0 END) AS confirmed_cnt,
                           SUM(CASE WHEN registration_status = 'WAITLISTED' THEN 1 ELSE 0 END) AS waitlisted_cnt,
                           SUM(CASE WHEN registration_status = 'CANCELLED' THEN 1 ELSE 0 END) AS cancelled_cnt
                    FROM registrations
                    GROUP BY event_id
                ) reg ON reg.event_id = e.event_id
                LEFT JOIN (
                    SELECT r.event_id,
                           SUM(CASE WHEN a.attendance_status = 'PRESENT' THEN 1 ELSE 0 END) AS present_cnt,
                           SUM(CASE WHEN a.attendance_status = 'ABSENT' THEN 1 ELSE 0 END) AS absent_cnt
                    FROM attendance a
                    INNER JOIN registrations r ON r.registration_id = a.registration_id
                    GROUP BY r.event_id
                ) att ON att.event_id = e.event_id
                LEFT JOIN (
                    SELECT event_id,
                           COUNT(*) AS total_guests,
                           SUM(CASE WHEN invitation_status = 'CONFIRMED' THEN 1 ELSE 0 END) AS confirmed_guests,
                           SUM(CASE WHEN attendance_status = 'PRESENT' THEN 1 ELSE 0 END) AS present_guests
                    FROM guests
                    GROUP BY event_id
                ) gst ON gst.event_id = e.event_id
                WHERE e.organizer_id = ?
                ORDER BY e.start_datetime DESC, e.event_id DESC
                """;
        List<EventRegistrationReportRow> rows = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setLong(1, organizerId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    int confirmed = rs.getInt("confirmed_cnt");
                    int present = rs.getInt("present_cnt");
                    double rate = confirmed > 0 ? (present * 100.0) / confirmed : 0.0;
                    rows.add(new EventRegistrationReportRow(
                            rs.getLong("event_id"),
                            rs.getString("title"),
                            rs.getString("event_status"),
                            rs.getInt("capacity"),
                            confirmed,
                            rs.getInt("waitlisted_cnt"),
                            rs.getInt("cancelled_cnt"),
                            present,
                            rs.getInt("absent_cnt"),
                            Math.round(rate * 10.0) / 10.0,
                            rs.getInt("total_guests"),
                            rs.getInt("confirmed_guests"),
                            rs.getInt("present_guests")
                    ));
                }
            }
        }
        return rows;
    }

    public List<TicketUtilizationRow> getTicketUtilizationReport(long organizerId) throws SQLException {
        String sql = """
                SELECT e.event_id, e.title AS event_title, t.ticket_name, t.price, t.ticket_capacity,
                       COUNT(r.registration_id) AS confirmed_count
                FROM ticket_types t
                INNER JOIN events e ON e.event_id = t.event_id
                LEFT JOIN registrations r
                    ON r.ticket_type_id = t.ticket_type_id
                   AND r.event_id = t.event_id
                   AND r.registration_status = 'CONFIRMED'
                WHERE e.organizer_id = ?
                GROUP BY e.event_id, e.title, t.ticket_type_id, t.ticket_name, t.price, t.ticket_capacity
                ORDER BY e.start_datetime DESC, t.ticket_name ASC
                """;
        List<TicketUtilizationRow> rows = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setLong(1, organizerId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    int cap = rs.getInt("ticket_capacity");
                    int conf = rs.getInt("confirmed_count");
                    BigDecimal price = rs.getBigDecimal("price");
                    double util = cap > 0 ? (conf * 100.0) / cap : 0.0;
                    BigDecimal revenue = price.multiply(BigDecimal.valueOf(conf));
                    rows.add(new TicketUtilizationRow(
                            rs.getLong("event_id"),
                            rs.getString("event_title"),
                            rs.getString("ticket_name"),
                            price,
                            cap,
                            conf,
                            Math.round(util * 10.0) / 10.0,
                            revenue
                    ));
                }
            }
        }
        return rows;
    }

    public record OverallTotals(
            int totalRegistrations,
            int confirmedRegistrations,
            int waitlistedRegistrations,
            int totalGuests,
            int presentStudents
    ) {}

    public OverallTotals getOverallTotals(long organizerId) throws SQLException {
        String sql = """
                SELECT
                    (SELECT COUNT(*) FROM registrations r INNER JOIN events e ON e.event_id = r.event_id WHERE e.organizer_id = ?) AS total_regs,
                    (SELECT COUNT(*) FROM registrations r INNER JOIN events e ON e.event_id = r.event_id WHERE e.organizer_id = ? AND r.registration_status = 'CONFIRMED') AS confirmed_regs,
                    (SELECT COUNT(*) FROM registrations r INNER JOIN events e ON e.event_id = r.event_id WHERE e.organizer_id = ? AND r.registration_status = 'WAITLISTED') AS waitlisted_regs,
                    (SELECT COUNT(*) FROM guests g INNER JOIN events e ON e.event_id = g.event_id WHERE e.organizer_id = ?) AS total_guests,
                    (SELECT COUNT(*) FROM attendance a INNER JOIN registrations r ON r.registration_id = a.registration_id INNER JOIN events e ON e.event_id = r.event_id WHERE e.organizer_id = ? AND a.attendance_status = 'PRESENT') AS present_students
                """;
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement stmt = connection.prepareStatement(sql)) {
            for (int i = 1; i <= 5; i++) {
                stmt.setLong(i, organizerId);
            }
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return new OverallTotals(
                            rs.getInt("total_regs"),
                            rs.getInt("confirmed_regs"),
                            rs.getInt("waitlisted_regs"),
                            rs.getInt("total_guests"),
                            rs.getInt("present_students")
                    );
                }
            }
        }
        return new OverallTotals(0, 0, 0, 0, 0);
    }
}
