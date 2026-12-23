package com.sit.campusevents.dao;

import com.sit.campusevents.config.DatabaseConnection;
import com.sit.campusevents.models.Event;
import com.sit.campusevents.models.EventOrganizer;
import com.sit.campusevents.models.EventStatus;
import com.sit.campusevents.models.HistoryActionType;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class EventOrganizerDAO {

    public record OrganizedEventSummary(
            long eventId,
            String title,
            String category,
            LocalDateTime startDateTime,
            LocalDateTime endDateTime,
            String venue,
            EventStatus eventStatus,
            int confirmedRegistrations,
            int capacity,
            boolean organizerActive,
            LocalDateTime assignedAt
    ) {}

    public boolean isActiveOrganizer(long eventId, long userId) throws SQLException {
        String sql = """
                SELECT 1
                FROM event_organizers
                WHERE event_id = ? AND user_id = ? AND is_active = 1
                LIMIT 1
                """;
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setLong(1, eventId);
            stmt.setLong(2, userId);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException ex) {
            if (isMissingTable(ex)) {
                return false;
            }
            throw ex;
        }
    }

    public boolean hasAnyActiveOrganizedEvent(long userId) throws SQLException {
        String sql = "SELECT 1 FROM event_organizers WHERE user_id = ? AND is_active = 1 LIMIT 1";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setLong(1, userId);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException ex) {
            if (isMissingTable(ex)) {
                return false;
            }
            throw ex;
        }
    }

    public void assignOrganizer(long eventId, long userId, long assignedBy) throws SQLException {
        try (Connection connection = DatabaseConnection.getConnection()) {
            connection.setAutoCommit(false);
            try {
                assignOrganizerInTransaction(connection, eventId, userId, assignedBy, true);
                connection.commit();
            } catch (SQLException | RuntimeException ex) {
                connection.rollback();
                throw ex;
            }
        }
    }

    public void assignOrganizerInTransaction(
            Connection connection,
            long eventId,
            long userId,
            long assignedBy,
            boolean recordHistoryIfLinked
    ) throws SQLException {
        String checkSql = """
                SELECT assignment_id
                FROM event_organizers
                WHERE event_id = ? AND user_id = ? AND is_active = 1
                FOR UPDATE
                """;
        try (PreparedStatement checkStmt = connection.prepareStatement(checkSql)) {
            checkStmt.setLong(1, eventId);
            checkStmt.setLong(2, userId);
            try (ResultSet rs = checkStmt.executeQuery()) {
                if (rs.next()) {
                    throw new IllegalStateException("This user is already an active organizer for this event.");
                }
            }
        }

        String insertSql = """
                INSERT INTO event_organizers (event_id, user_id, assigned_by, is_active)
                VALUES (?, ?, ?, 1)
                """;
        try (PreparedStatement insertStmt = connection.prepareStatement(insertSql, Statement.RETURN_GENERATED_KEYS)) {
            insertStmt.setLong(1, eventId);
            insertStmt.setLong(2, userId);
            insertStmt.setLong(3, assignedBy);
            insertStmt.executeUpdate();
        }

        if (recordHistoryIfLinked) {
            recordLinkedRequestHistory(
                    connection,
                    eventId,
                    assignedBy,
                    HistoryActionType.ORGANIZER_ASSIGNED,
                    "Assigned user #" + userId + " as event organizer."
            );
        }
    }

    public boolean revokeOrganizer(long eventId, long userId, long actorId) throws SQLException {
        try (Connection connection = DatabaseConnection.getConnection()) {
            connection.setAutoCommit(false);
            try {
                boolean revoked = revokeOrganizerInTransaction(connection, eventId, userId, actorId);
                connection.commit();
                return revoked;
            } catch (SQLException | RuntimeException ex) {
                connection.rollback();
                throw ex;
            }
        }
    }

    public boolean revokeOrganizerInTransaction(
            Connection connection,
            long eventId,
            long userId,
            long actorId
    ) throws SQLException {
        String lockSql = """
                SELECT assignment_id
                FROM event_organizers
                WHERE event_id = ? AND user_id = ? AND is_active = 1
                FOR UPDATE
                """;
        long assignmentId;
        try (PreparedStatement lockStmt = connection.prepareStatement(lockSql)) {
            lockStmt.setLong(1, eventId);
            lockStmt.setLong(2, userId);
            try (ResultSet rs = lockStmt.executeQuery()) {
                if (!rs.next()) {
                    return false;
                }
                assignmentId = rs.getLong("assignment_id");
            }
        }

        String updateSql = """
                UPDATE event_organizers
                SET is_active = 0, revoked_at = CURRENT_TIMESTAMP
                WHERE assignment_id = ?
                """;
        try (PreparedStatement updStmt = connection.prepareStatement(updateSql)) {
            updStmt.setLong(1, assignmentId);
            updStmt.executeUpdate();
        }

        recordLinkedRequestHistory(
                connection,
                eventId,
                actorId,
                HistoryActionType.ORGANIZER_REVOKED,
                "Revoked organizer access for user #" + userId + "."
        );
        return true;
    }

    public void reassignOrganizer(long eventId, long oldUserId, long newUserId, long actorId) throws SQLException {
        try (Connection connection = DatabaseConnection.getConnection()) {
            connection.setAutoCommit(false);
            try {
                boolean revoked = revokeOrganizerInTransaction(connection, eventId, oldUserId, actorId);
                if (!revoked) {
                    throw new IllegalArgumentException("Previous user is not an active organizer for this event.");
                }
                assignOrganizerInTransaction(connection, eventId, newUserId, actorId, true);
                connection.commit();
            } catch (SQLException | RuntimeException ex) {
                connection.rollback();
                throw ex;
            }
        }
    }

    public List<EventOrganizer> getOrganizersForEvent(long eventId) throws SQLException {
        String sql = """
                SELECT eo.*, e.title AS event_title,
                       u.full_name AS user_name, u.email AS user_email,
                       ab.full_name AS assigned_by_name
                FROM event_organizers eo
                INNER JOIN events e ON e.event_id = eo.event_id
                INNER JOIN users u ON u.user_id = eo.user_id
                INNER JOIN users ab ON ab.user_id = eo.assigned_by
                WHERE eo.event_id = ?
                ORDER BY eo.is_active DESC, eo.assigned_at DESC
                """;
        List<EventOrganizer> list = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setLong(1, eventId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    Timestamp assignedTs = rs.getTimestamp("assigned_at");
                    Timestamp revokedTs = rs.getTimestamp("revoked_at");
                    list.add(new EventOrganizer(
                            rs.getLong("assignment_id"),
                            rs.getLong("event_id"),
                            rs.getString("event_title"),
                            rs.getLong("user_id"),
                            rs.getString("user_name"),
                            rs.getString("user_email"),
                            rs.getLong("assigned_by"),
                            rs.getString("assigned_by_name"),
                            assignedTs == null ? null : assignedTs.toLocalDateTime(),
                            revokedTs == null ? null : revokedTs.toLocalDateTime(),
                            rs.getBoolean("is_active")
                    ));
                }
            }
        } catch (SQLException ex) {
            if (isMissingTable(ex)) {
                return List.of();
            }
            throw ex;
        }
        return list;
    }

    public List<OrganizedEventSummary> getOrganizedEventsForUser(long userId) throws SQLException {
        String sql = """
                SELECT e.event_id, e.title, e.category, e.start_datetime, e.end_datetime,
                       COALESCE(NULLIF(e.venue, ''),
                           (SELECT GROUP_CONCAT(COALESCE(CONCAT(p.location_name, ' - ', c.location_name), c.location_name)
                                                ORDER BY c.location_name SEPARATOR ', ')
                            FROM event_locations el
                            INNER JOIN campus_locations c ON el.location_id = c.location_id
                            LEFT JOIN campus_locations p ON c.parent_location_id = p.location_id
                            WHERE el.event_id = e.event_id)
                       ) AS venue_display,
                       e.event_status, e.capacity,
                       (SELECT COUNT(*) FROM registrations r
                        WHERE r.event_id = e.event_id AND r.registration_status = 'CONFIRMED') AS confirmed_cnt,
                       eo.is_active, eo.assigned_at
                FROM event_organizers eo
                INNER JOIN events e ON e.event_id = eo.event_id
                WHERE eo.user_id = ?
                ORDER BY eo.is_active DESC, e.start_datetime ASC
                """;
        List<OrganizedEventSummary> list = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setLong(1, userId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    Timestamp assignedTs = rs.getTimestamp("assigned_at");
                    list.add(new OrganizedEventSummary(
                            rs.getLong("event_id"),
                            rs.getString("title"),
                            rs.getString("category"),
                            rs.getTimestamp("start_datetime").toLocalDateTime(),
                            rs.getTimestamp("end_datetime").toLocalDateTime(),
                            rs.getString("venue_display"),
                            EventStatus.valueOf(rs.getString("event_status")),
                            rs.getInt("confirmed_cnt"),
                            rs.getInt("capacity"),
                            rs.getBoolean("is_active"),
                            assignedTs == null ? null : assignedTs.toLocalDateTime()
                    ));
                }
            }
        } catch (SQLException ex) {
            if (isMissingTable(ex)) {
                return List.of();
            }
            throw ex;
        }
        return list;
    }

    public List<Event> getManagedEventsAsEvents(long userId, String searchQuery, EventStatus statusFilter)
            throws SQLException {
        StringBuilder sql = new StringBuilder("""
                SELECT e.*,
                       (SELECT GROUP_CONCAT(COALESCE(CONCAT(p.location_name, ' - ', c.location_name), c.location_name)
                                            ORDER BY c.location_name SEPARATOR ', ')
                        FROM event_locations el
                        INNER JOIN campus_locations c ON el.location_id = c.location_id
                        LEFT JOIN campus_locations p ON c.parent_location_id = p.location_id
                        WHERE el.event_id = e.event_id) AS venue_summary
                FROM events e
                INNER JOIN event_organizers eo ON eo.event_id = e.event_id
                WHERE eo.user_id = ? AND eo.is_active = 1
                """);
        List<Object> params = new ArrayList<>();
        params.add(userId);
        if (statusFilter != null) {
            sql.append(" AND e.event_status = ?");
            params.add(statusFilter.name());
        }
        if (searchQuery != null && !searchQuery.isBlank()) {
            sql.append(" AND (LOWER(e.title) LIKE ? OR LOWER(COALESCE(e.description, '')) LIKE ?)");
            String p = "%" + searchQuery.trim().toLowerCase() + "%";
            params.add(p);
            params.add(p);
        }
        sql.append(" ORDER BY e.start_datetime ASC, e.event_id DESC");

        List<Event> list = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement stmt = connection.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) {
                stmt.setObject(i + 1, params.get(i));
            }
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    Event ev = new Event();
                    ev.setEventId(rs.getLong("event_id"));
                    ev.setOrganizerId(rs.getLong("organizer_id"));
                    ev.setTitle(rs.getString("title"));
                    ev.setDescription(rs.getString("description"));
                    ev.setCategory(rs.getString("category"));
                    ev.setStartDateTime(rs.getTimestamp("start_datetime").toLocalDateTime());
                    ev.setEndDateTime(rs.getTimestamp("end_datetime").toLocalDateTime());
                    ev.setRegistrationDeadline(rs.getTimestamp("registration_deadline").toLocalDateTime());
                    ev.setCapacity(rs.getInt("capacity"));
                    ev.setEventStatus(EventStatus.valueOf(rs.getString("event_status")));
                    String vs = rs.getString("venue_summary");
                    ev.setVenueSummary((vs != null && !vs.isBlank()) ? vs : rs.getString("venue"));
                    ev.setLocationIds(loadEventLocationIds(connection, ev.getEventId()));
                    list.add(ev);
                }
            }
        } catch (SQLException ex) {
            if (isMissingTable(ex)) {
                return List.of();
            }
            throw ex;
        }
        return list;
    }

    private static boolean isMissingTable(SQLException ex) {
        return ex.getErrorCode() == 1146 || "42S02".equals(ex.getSQLState());
    }

    private List<Long> loadEventLocationIds(Connection connection, long eventId) throws SQLException {
        List<Long> ids = new ArrayList<>();
        try (PreparedStatement stmt = connection.prepareStatement(
                "SELECT location_id FROM event_locations WHERE event_id = ?")) {
            stmt.setLong(1, eventId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    ids.add(rs.getLong("location_id"));
                }
            }
        }
        return ids;
    }

    private void recordLinkedRequestHistory(
            Connection connection,
            long eventId,
            long actorId,
            HistoryActionType actionType,
            String comments
    ) throws SQLException {
        String findReqSql = "SELECT request_id FROM event_requests WHERE resulting_event_id = ? LIMIT 1";
        Long requestId = null;
        try (PreparedStatement stmt = connection.prepareStatement(findReqSql)) {
            stmt.setLong(1, eventId);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    requestId = rs.getLong("request_id");
                }
            }
        }
        if (requestId != null) {
            String insertHist = """
                    INSERT INTO event_request_history (request_id, actor_id, action_type, comments)
                    VALUES (?, ?, ?, ?)
                    """;
            try (PreparedStatement histStmt = connection.prepareStatement(insertHist)) {
                histStmt.setLong(1, requestId);
                histStmt.setLong(2, actorId);
                histStmt.setString(3, actionType.name());
                histStmt.setString(4, comments);
                histStmt.executeUpdate();
            }
        }
    }
}
