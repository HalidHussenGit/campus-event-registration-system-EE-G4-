package com.sit.campusevents.dao;

import com.sit.campusevents.config.DatabaseConnection;
import com.sit.campusevents.models.Event;
import com.sit.campusevents.models.EventStatus;
import com.sit.campusevents.models.TicketType;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class EventDAO {

    public record EventLocationDetail(
            long locationId,
            String buildingName,
            String parentName,
            String locationName,
            String locationType,
            String hierarchyPath
    ) {}

    public record EventOrganizerDetail(
            long userId,
            String fullName,
            String email,
            boolean activeAssignment,
            String assignmentType
    ) {}

    public record EventRegistrationSummary(
            int totalRegistrations,
            int confirmedRegistrations,
            int cancelledRegistrations,
            int waitlistedRegistrations
    ) {}

    public record EventDetails(
            Event event,
            List<EventLocationDetail> locations,
            EventRegistrationSummary registrationSummary,
            List<EventOrganizerDetail> organizers,
            List<TicketType> ticketTypes
    ) {}

    public void saveEvent(Event event) throws SQLException {
        if (event.getLocationIds() == null || event.getLocationIds().isEmpty()) {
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
                    venue,
                    start_datetime,
                    end_datetime,
                    registration_deadline,
                    capacity,
                    event_status
                )
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;

        String locationSql = """
                INSERT INTO event_locations (event_id, location_id)
                VALUES (?, ?)
                """;

        try (Connection connection = DatabaseConnection.getConnection()) {
            connection.setAutoCommit(false);

            try {
                String venueSummary = resolveVenueSummary(connection, event.getLocationIds());
                long generatedEventId;

                try (PreparedStatement statement = connection.prepareStatement(
                        eventSql, Statement.RETURN_GENERATED_KEYS)) {
                    statement.setLong(1, event.getOrganizerId());
                    statement.setString(2, event.getTitle());
                    statement.setString(3, event.getDescription());
                    statement.setString(4, event.getCategory());
                    statement.setString(5, venueSummary);
                    statement.setTimestamp(6, Timestamp.valueOf(event.getStartDateTime()));
                    statement.setTimestamp(7, Timestamp.valueOf(event.getEndDateTime()));
                    statement.setTimestamp(8, Timestamp.valueOf(event.getRegistrationDeadline()));
                    statement.setInt(9, event.getCapacity());
                    statement.setString(10, event.getEventStatus().name());

                    statement.executeUpdate();

                    try (ResultSet keys = statement.getGeneratedKeys()) {
                        if (!keys.next()) {
                            throw new SQLException("Failed to create the event.");
                        }
                        generatedEventId = keys.getLong(1);
                    }
                }

                insertEventLocations(connection, locationSql, generatedEventId, event.getLocationIds());
                connection.commit();

                event.setEventId(generatedEventId);
                event.setVenueSummary(venueSummary);
            } catch (SQLException | RuntimeException exception) {
                connection.rollback();
                throw exception;
            }
        }
    }

    public void updateEvent(Event event) throws SQLException {
        if (event.getLocationIds() == null || event.getLocationIds().isEmpty()) {
            throw new IllegalArgumentException(
                    "An event must have at least one campus location."
            );
        }

        String updateSql = """
                UPDATE events
                SET title = ?, description = ?, category = ?, venue = ?,
                    start_datetime = ?, end_datetime = ?, registration_deadline = ?,
                    capacity = ?, event_status = ?
                WHERE event_id = ?
                """;
        String deleteLocsSql = "DELETE FROM event_locations WHERE event_id = ?";
        String insertLocSql = "INSERT INTO event_locations (event_id, location_id) VALUES (?, ?)";

        try (Connection connection = DatabaseConnection.getConnection()) {
            connection.setAutoCommit(false);
            try {
                String venueSummary = resolveVenueSummary(connection, event.getLocationIds());

                try (PreparedStatement stmt = connection.prepareStatement(updateSql)) {
                    stmt.setString(1, event.getTitle());
                    stmt.setString(2, event.getDescription());
                    stmt.setString(3, event.getCategory());
                    stmt.setString(4, venueSummary);
                    stmt.setTimestamp(5, Timestamp.valueOf(event.getStartDateTime()));
                    stmt.setTimestamp(6, Timestamp.valueOf(event.getEndDateTime()));
                    stmt.setTimestamp(7, Timestamp.valueOf(event.getRegistrationDeadline()));
                    stmt.setInt(8, event.getCapacity());
                    stmt.setString(9, event.getEventStatus().name());
                    stmt.setLong(10, event.getEventId());

                    if (stmt.executeUpdate() == 0) {
                        throw new IllegalArgumentException("Event not found.");
                    }
                }

                try (PreparedStatement delStmt = connection.prepareStatement(deleteLocsSql)) {
                    delStmt.setLong(1, event.getEventId());
                    delStmt.executeUpdate();
                }

                insertEventLocations(connection, insertLocSql, event.getEventId(), event.getLocationIds());
                connection.commit();
                event.setVenueSummary(venueSummary);
            } catch (SQLException | RuntimeException ex) {
                connection.rollback();
                throw ex;
            }
        }
    }

    public boolean updateEventStatus(long eventId, EventStatus status) throws SQLException {
        String sql = "UPDATE events SET event_status = ? WHERE event_id = ?";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, status.name());
            statement.setLong(2, eventId);
            return statement.executeUpdate() > 0;
        }
    }

    public Event getEventById(long eventId) throws SQLException {
        String sql = """
                SELECT e.*,
                       (SELECT GROUP_CONCAT(COALESCE(CONCAT(p.location_name, ' - ', c.location_name), c.location_name)
                                            ORDER BY c.location_name SEPARATOR ', ')
                        FROM event_locations el
                        INNER JOIN campus_locations c ON el.location_id = c.location_id
                        LEFT JOIN campus_locations p ON c.parent_location_id = p.location_id
                        WHERE el.event_id = e.event_id) AS venue_summary
                FROM events e
                WHERE e.event_id = ?
                """;
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, eventId);
            try (ResultSet rs = statement.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                Event event = mapEvent(rs);
                event.setLocationIds(getLocationIdsForEvent(connection, event.getEventId()));
                return event;
            }
        }
    }

    public List<Event> getAllEvents() throws SQLException {
        return queryEvents(null, null, null, null);
    }

    public List<Event> getEventsByOrganizer(long organizerId) throws SQLException {
        return queryEvents(organizerId, null, null, null);
    }

    public List<Event> getPublishedEvents(String searchQuery, String category) throws SQLException {
        return queryEvents(null, EventStatus.PUBLISHED, searchQuery, category);
    }

    public List<Event> searchOrganizerEvents(long organizerId, String searchQuery, EventStatus statusFilter) throws SQLException {
        return queryEvents(organizerId, statusFilter, searchQuery, null);
    }

    private List<Event> queryEvents(
            Long organizerId,
            EventStatus statusFilter,
            String searchQuery,
            String category
    ) throws SQLException {
        StringBuilder sql = new StringBuilder("""
                SELECT e.*,
                       (SELECT GROUP_CONCAT(COALESCE(CONCAT(p.location_name, ' - ', c.location_name), c.location_name)
                                            ORDER BY c.location_name SEPARATOR ', ')
                        FROM event_locations el
                        INNER JOIN campus_locations c ON el.location_id = c.location_id
                        LEFT JOIN campus_locations p ON c.parent_location_id = p.location_id
                        WHERE el.event_id = e.event_id) AS venue_summary
                FROM events e
                WHERE 1=1
                """);

        List<Object> params = new ArrayList<>();
        if (organizerId != null) {
            sql.append(" AND e.organizer_id = ?");
            params.add(organizerId);
        }
        if (statusFilter != null) {
            sql.append(" AND e.event_status = ?");
            params.add(statusFilter.name());
        }
        if (searchQuery != null && !searchQuery.isBlank()) {
            sql.append(" AND (LOWER(e.title) LIKE ? OR LOWER(COALESCE(e.description, '')) LIKE ?)");
            String pattern = "%" + searchQuery.trim().toLowerCase() + "%";
            params.add(pattern);
            params.add(pattern);
        }
        if (category != null && !category.isBlank() && !"All".equalsIgnoreCase(category)) {
            sql.append(" AND e.category = ?");
            params.add(category.trim());
        }
        sql.append(" ORDER BY e.start_datetime ASC, e.event_id DESC");

        List<Event> events = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) {
                statement.setObject(i + 1, params.get(i));
            }
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    Event event = mapEvent(rs);
                    event.setLocationIds(getLocationIdsForEvent(connection, event.getEventId()));
                    events.add(event);
                }
            }
        }
        return events;
    }

    public String findOverlappingEventMessage(
            List<Long> locationIds,
            LocalDateTime start,
            LocalDateTime end,
            Long excludeEventId
    ) throws SQLException {
        if (locationIds == null || locationIds.isEmpty()) {
            return null;
        }
        CampusLocationDAO locationDAO = new CampusLocationDAO();
        Set<Long> effectiveLocationIds = new LinkedHashSet<>();
        for (Long locId : locationIds) {
            if (locId != null && locId > 0) {
                effectiveLocationIds.add(locId);
                effectiveLocationIds.addAll(locationDAO.getAncestorAndDescendantIds(locId));
            }
        }
        if (effectiveLocationIds.isEmpty()) {
            return null;
        }

        String placeholders = String.join(",", effectiveLocationIds.stream().map(id -> "?").toList());
        StringBuilder sql = new StringBuilder("""
                SELECT e.title, c.location_name, e.start_datetime, e.end_datetime
                FROM events e
                INNER JOIN event_locations el ON e.event_id = el.event_id
                INNER JOIN campus_locations c ON el.location_id = c.location_id
                WHERE el.location_id IN (""").append(placeholders).append("""
                )
                  AND e.event_status <> 'CANCELLED'
                  AND e.start_datetime < ?
                  AND e.end_datetime > ?
                """);
        if (excludeEventId != null && excludeEventId > 0) {
            sql.append(" AND e.event_id <> ?");
        }
        sql.append(" LIMIT 1");

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql.toString())) {
            int idx = 1;
            for (Long locId : effectiveLocationIds) {
                statement.setLong(idx++, locId);
            }
            statement.setTimestamp(idx++, Timestamp.valueOf(end));
            statement.setTimestamp(idx++, Timestamp.valueOf(start));
            if (excludeEventId != null && excludeEventId > 0) {
                statement.setLong(idx, excludeEventId);
            }
            try (ResultSet rs = statement.executeQuery()) {
                if (rs.next()) {
                    return "Venue '" + rs.getString("location_name")
                            + "' (or its parent/child space) is already booked by '" + rs.getString("title")
                            + "' during this schedule.";
                }
            }
        }
        return null;
    }

    public boolean deleteDraftEvent(long eventId) throws SQLException {
        String checkRegSql = "SELECT COUNT(*) FROM registrations WHERE event_id = ?";
        String deleteTicketsSql = "DELETE FROM ticket_types WHERE event_id = ?";
        String deleteGuestsSql = "DELETE FROM guests WHERE event_id = ?";
        String deleteEventSql = "DELETE FROM events WHERE event_id = ? AND event_status = 'DRAFT'";
        try (Connection connection = DatabaseConnection.getConnection()) {
            connection.setAutoCommit(false);
            try {
                try (PreparedStatement checkStmt = connection.prepareStatement(checkRegSql)) {
                    checkStmt.setLong(1, eventId);
                    try (ResultSet rs = checkStmt.executeQuery()) {
                        if (rs.next() && rs.getInt(1) > 0) {
                            throw new IllegalStateException("Cannot delete an event that has registrations.");
                        }
                    }
                }
                try (PreparedStatement delT = connection.prepareStatement(deleteTicketsSql)) {
                    delT.setLong(1, eventId);
                    delT.executeUpdate();
                }
                try (PreparedStatement delG = connection.prepareStatement(deleteGuestsSql)) {
                    delG.setLong(1, eventId);
                    delG.executeUpdate();
                }
                int deleted;
                try (PreparedStatement delE = connection.prepareStatement(deleteEventSql)) {
                    delE.setLong(1, eventId);
                    deleted = delE.executeUpdate();
                }
                connection.commit();
                return deleted > 0;
            } catch (SQLException | RuntimeException ex) {
                connection.rollback();
                throw ex;
            }
        }
    }

    private void insertEventLocations(
            Connection connection,
            String locationSql,
            long eventId,
            List<Long> locationIds
    ) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(locationSql)) {
            for (Long locationId : locationIds) {
                if (locationId == null) {
                    throw new SQLException("Invalid campus location ID.");
                }
                statement.setLong(1, eventId);
                statement.setLong(2, locationId);
                statement.addBatch();
            }
            statement.executeBatch();
        }
    }

    private String resolveVenueSummary(Connection connection, List<Long> locationIds) throws SQLException {
        String placeholders = String.join(",", locationIds.stream().map(id -> "?").toList());
        String sql = """
                SELECT COALESCE(CONCAT(p.location_name, ' - ', c.location_name), c.location_name) AS label
                FROM campus_locations c
                LEFT JOIN campus_locations p ON c.parent_location_id = p.location_id
                WHERE c.location_id IN (""" + placeholders + ") ORDER BY label";
        List<String> labels = new ArrayList<>();
        try (PreparedStatement stmt = connection.prepareStatement(sql)) {
            for (int i = 0; i < locationIds.size(); i++) {
                stmt.setLong(i + 1, locationIds.get(i));
            }
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    labels.add(rs.getString("label"));
                }
            }
        }
        String joined = String.join(", ", labels);
        return joined.length() > 150 ? joined.substring(0, 147) + "..." : joined;
    }

    private List<Long> getLocationIdsForEvent(Connection connection, long eventId) throws SQLException {
        List<Long> ids = new ArrayList<>();
        String sql = "SELECT location_id FROM event_locations WHERE event_id = ?";
        try (PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setLong(1, eventId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    ids.add(rs.getLong("location_id"));
                }
            }
        }
        return ids;
    }

    private Event mapEvent(ResultSet rs) throws SQLException {
        Event event = new Event();
        event.setEventId(rs.getLong("event_id"));
        event.setOrganizerId(rs.getLong("organizer_id"));
        event.setTitle(rs.getString("title"));
        event.setDescription(rs.getString("description"));
        event.setCategory(rs.getString("category"));
        event.setStartDateTime(rs.getTimestamp("start_datetime").toLocalDateTime());
        event.setEndDateTime(rs.getTimestamp("end_datetime").toLocalDateTime());
        event.setRegistrationDeadline(rs.getTimestamp("registration_deadline").toLocalDateTime());
        event.setCapacity(rs.getInt("capacity"));
        event.setEventStatus(EventStatus.valueOf(rs.getString("event_status")));

        String summary = rs.getString("venue_summary");
        if (summary == null || summary.isBlank()) {
            summary = rs.getString("venue");
        }
        event.setVenueSummary(summary);
        Timestamp createdTs = rs.getTimestamp("created_at");
        Timestamp updatedTs = rs.getTimestamp("updated_at");
        event.setCreatedAt(createdTs == null ? null : createdTs.toLocalDateTime());
        event.setUpdatedAt(updatedTs == null ? null : updatedTs.toLocalDateTime());
        return event;
    }

    public EventDetails getEventDetails(long eventId) throws SQLException {
        Event event = getEventById(eventId);
        if (event == null) {
            return null;
        }
        List<EventLocationDetail> locations = loadEventLocationDetails(eventId);
        EventRegistrationSummary regSummary = loadRegistrationSummary(eventId);
        List<EventOrganizerDetail> organizers = loadEventOrganizers(eventId, event.getOrganizerId());
        List<TicketType> tickets = new TicketTypeDAO().getTicketTypesByEvent(eventId);
        return new EventDetails(event, locations, regSummary, organizers, tickets);
    }

    private List<EventLocationDetail> loadEventLocationDetails(long eventId) throws SQLException {
        String sql = """
                WITH RECURSIVE loc_tree AS (
                    SELECT location_id, parent_location_id, location_name, location_type,
                           location_name AS root_name,
                           CAST(NULL AS CHAR(120)) AS parent_name,
                           CAST(location_name AS CHAR(500)) AS hierarchy_path
                    FROM campus_locations
                    WHERE parent_location_id IS NULL
                    UNION ALL
                    SELECT c.location_id, c.parent_location_id, c.location_name, c.location_type,
                           t.root_name,
                           t.location_name AS parent_name,
                           CONCAT(t.hierarchy_path, ' > ', c.location_name) AS hierarchy_path
                    FROM campus_locations c
                    INNER JOIN loc_tree t ON c.parent_location_id = t.location_id
                )
                SELECT t.location_id, t.root_name, t.parent_name, t.location_name, t.location_type, t.hierarchy_path
                FROM event_locations el
                INNER JOIN loc_tree t ON t.location_id = el.location_id
                WHERE el.event_id = ?
                ORDER BY t.hierarchy_path
                """;
        List<EventLocationDetail> list = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setLong(1, eventId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    list.add(new EventLocationDetail(
                            rs.getLong("location_id"),
                            rs.getString("root_name"),
                            rs.getString("parent_name"),
                            rs.getString("location_name"),
                            rs.getString("location_type"),
                            rs.getString("hierarchy_path")
                    ));
                }
            }
        }
        return list;
    }

    private EventRegistrationSummary loadRegistrationSummary(long eventId) throws SQLException {
        String sql = """
                SELECT
                    COUNT(*) AS total_cnt,
                    COALESCE(SUM(CASE WHEN registration_status = 'CONFIRMED' THEN 1 ELSE 0 END), 0) AS confirmed_cnt,
                    COALESCE(SUM(CASE WHEN registration_status = 'CANCELLED' THEN 1 ELSE 0 END), 0) AS cancelled_cnt,
                    COALESCE(SUM(CASE WHEN registration_status = 'WAITLISTED' THEN 1 ELSE 0 END), 0) AS waitlisted_cnt
                FROM registrations
                WHERE event_id = ?
                """;
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setLong(1, eventId);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return new EventRegistrationSummary(
                            rs.getInt("total_cnt"),
                            rs.getInt("confirmed_cnt"),
                            rs.getInt("cancelled_cnt"),
                            rs.getInt("waitlisted_cnt")
                    );
                }
            }
        }
        return new EventRegistrationSummary(0, 0, 0, 0);
    }

    private List<EventOrganizerDetail> loadEventOrganizers(long eventId, long ownerUserId) throws SQLException {
        List<EventOrganizerDetail> list = new ArrayList<>();
        String assignedSql = """
                SELECT u.user_id, u.full_name, u.email, eo.is_active
                FROM event_organizers eo
                INNER JOIN users u ON u.user_id = eo.user_id
                WHERE eo.event_id = ?
                ORDER BY eo.is_active DESC, eo.assigned_at DESC
                """;
        try (Connection connection = DatabaseConnection.getConnection()) {
            try (PreparedStatement stmt = connection.prepareStatement(assignedSql)) {
                stmt.setLong(1, eventId);
                try (ResultSet rs = stmt.executeQuery()) {
                    while (rs.next()) {
                        boolean active = rs.getBoolean("is_active");
                        list.add(new EventOrganizerDetail(
                                rs.getLong("user_id"),
                                rs.getString("full_name"),
                                rs.getString("email"),
                                active,
                                active ? "Active Assigned Organizer" : "Revoked Assignment"
                        ));
                    }
                }
            } catch (SQLException ex) {
                if (!(ex.getErrorCode() == 1146 || "42S02".equals(ex.getSQLState()))) {
                    throw ex;
                }
            }

            if (list.isEmpty() && ownerUserId > 0) {
                try (PreparedStatement stmt = connection.prepareStatement(
                        "SELECT user_id, full_name, email, role FROM users WHERE user_id = ?")) {
                    stmt.setLong(1, ownerUserId);
                    try (ResultSet rs = stmt.executeQuery()) {
                        if (rs.next()) {
                            list.add(new EventOrganizerDetail(
                                    rs.getLong("user_id"),
                                    rs.getString("full_name"),
                                    rs.getString("email"),
                                    true,
                                    "ADMIN".equalsIgnoreCase(rs.getString("role"))
                                            ? "Platform Administrator (Owner)"
                                            : "Event Owner"
                            ));
                        }
                    }
                }
            }
        }
        return list;
    }
}
