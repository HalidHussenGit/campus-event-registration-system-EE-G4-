package com.sit.campusevents.dao;

import com.sit.campusevents.config.DatabaseConnection;
import com.sit.campusevents.models.Attendance;
import com.sit.campusevents.models.AttendanceStatus;
import com.sit.campusevents.models.EventStatus;
import com.sit.campusevents.models.RegistrationStatus;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class AttendanceDAO {

    public record AttendeeAttendanceRow(
            long registrationId,
            long eventId,
            String attendeeName,
            String attendeeEmail,
            String bookingReference,
            String ticketName,
            String attendanceStatus,
            String recordedByName,
            LocalDateTime markedAt
    ) {}

    public Attendance upsertAttendance(long registrationId, AttendanceStatus status, long recordedBy)
            throws SQLException {
        String lockRegSql = """
                SELECT r.registration_status, e.event_status
                FROM registrations r
                INNER JOIN events e ON e.event_id = r.event_id
                WHERE r.registration_id = ?
                FOR UPDATE OF r
                """;
        String upsertSql = """
                INSERT INTO attendance (registration_id, attendance_status, recorded_by)
                VALUES (?, ?, ?)
                ON DUPLICATE KEY UPDATE
                    attendance_status = VALUES(attendance_status),
                    recorded_by = VALUES(recorded_by),
                    marked_at = CURRENT_TIMESTAMP
                """;
        String fetchSql = "SELECT * FROM attendance WHERE registration_id = ?";

        try (Connection connection = DatabaseConnection.getConnection()) {
            connection.setAutoCommit(false);
            try {
                try (PreparedStatement lockStmt = connection.prepareStatement(lockRegSql)) {
                    lockStmt.setLong(1, registrationId);
                    try (ResultSet rs = lockStmt.executeQuery()) {
                        if (!rs.next()) {
                            throw new IllegalArgumentException("Registration not found.");
                        }
                        RegistrationStatus regStatus =
                                RegistrationStatus.valueOf(rs.getString("registration_status"));
                        EventStatus eventStatus =
                                EventStatus.valueOf(rs.getString("event_status"));
                        if (eventStatus == EventStatus.DRAFT || eventStatus == EventStatus.CANCELLED) {
                            throw new IllegalStateException(
                                    "Attendance cannot be marked for DRAFT or CANCELLED events."
                            );
                        }
                        if (regStatus != RegistrationStatus.CONFIRMED) {
                            throw new IllegalStateException(
                                    "Attendance can only be marked for CONFIRMED registrations."
                            );
                        }
                    }
                }

                try (PreparedStatement upsertStmt = connection.prepareStatement(upsertSql)) {
                    upsertStmt.setLong(1, registrationId);
                    upsertStmt.setString(2, status.name());
                    upsertStmt.setLong(3, recordedBy);
                    upsertStmt.executeUpdate();
                }

                Attendance saved;
                try (PreparedStatement fetchStmt = connection.prepareStatement(fetchSql)) {
                    fetchStmt.setLong(1, registrationId);
                    try (ResultSet rs = fetchStmt.executeQuery()) {
                        if (!rs.next()) {
                            throw new SQLException("Failed to retrieve saved attendance record.");
                        }
                        saved = mapAttendance(rs);
                    }
                }

                connection.commit();
                return saved;
            } catch (SQLException | RuntimeException ex) {
                connection.rollback();
                throw ex;
            }
        }
    }

    public List<Attendance> getEventAttendance(long eventId) throws SQLException {
        String sql = """
                SELECT a.*
                FROM attendance a
                INNER JOIN registrations r ON r.registration_id = a.registration_id
                WHERE r.event_id = ?
                ORDER BY a.marked_at DESC
                """;
        List<Attendance> list = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setLong(1, eventId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    list.add(mapAttendance(rs));
                }
            }
        }
        return list;
    }

    public List<AttendeeAttendanceRow> getConfirmedAttendeesForEvent(long eventId, String searchQuery)
            throws SQLException {
        StringBuilder sql = new StringBuilder("""
                SELECT r.registration_id, r.event_id, r.attendee_name, r.attendee_email,
                       r.booking_reference, t.ticket_name,
                       COALESCE(a.attendance_status, 'NOT_MARKED') AS attendance_status,
                       u.full_name AS recorded_by_name,
                       a.marked_at
                FROM registrations r
                INNER JOIN ticket_types t ON t.ticket_type_id = r.ticket_type_id
                LEFT JOIN attendance a ON a.registration_id = r.registration_id
                LEFT JOIN users u ON u.user_id = a.recorded_by
                WHERE r.event_id = ?
                  AND r.registration_status = 'CONFIRMED'
                """);
        List<Object> params = new ArrayList<>();
        params.add(eventId);
        if (searchQuery != null && !searchQuery.isBlank()) {
            sql.append(" AND (LOWER(r.attendee_name) LIKE ? OR LOWER(r.attendee_email) LIKE ? OR LOWER(r.booking_reference) LIKE ?)");
            String pattern = "%" + searchQuery.trim().toLowerCase() + "%";
            params.add(pattern);
            params.add(pattern);
            params.add(pattern);
        }
        sql.append(" ORDER BY r.attendee_name ASC");

        List<AttendeeAttendanceRow> rows = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement stmt = connection.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) {
                stmt.setObject(i + 1, params.get(i));
            }
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    Timestamp markedTs = rs.getTimestamp("marked_at");
                    rows.add(new AttendeeAttendanceRow(
                            rs.getLong("registration_id"),
                            rs.getLong("event_id"),
                            rs.getString("attendee_name"),
                            rs.getString("attendee_email"),
                            rs.getString("booking_reference"),
                            rs.getString("ticket_name"),
                            rs.getString("attendance_status"),
                            rs.getString("recorded_by_name"),
                            markedTs == null ? null : markedTs.toLocalDateTime()
                    ));
                }
            }
        }
        return rows;
    }

    public boolean hasEligibleRegistration(long studentId, long eventId) throws SQLException {
        String sql = """
                SELECT 1
                FROM registrations
                WHERE user_id = ? AND event_id = ? AND registration_status = 'CONFIRMED'
                LIMIT 1
                """;
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setLong(1, studentId);
            stmt.setLong(2, eventId);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next();
            }
        }
    }

    private Attendance mapAttendance(ResultSet rs) throws SQLException {
        Timestamp markedTs = rs.getTimestamp("marked_at");
        return new Attendance(
                rs.getLong("attendance_id"),
                rs.getLong("registration_id"),
                AttendanceStatus.valueOf(rs.getString("attendance_status")),
                rs.getLong("recorded_by"),
                markedTs == null ? null : markedTs.toLocalDateTime()
        );
    }
}
