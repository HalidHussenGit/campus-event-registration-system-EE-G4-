package com.sit.campusevents.dao;

import com.sit.campusevents.config.DatabaseConnection;
import com.sit.campusevents.models.DeclineReason;
import com.sit.campusevents.models.EventRequest;
import com.sit.campusevents.models.EventRequestHistory;
import com.sit.campusevents.models.HistoryActionType;
import com.sit.campusevents.models.RequestStatus;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class EventRequestDAO {

    public record RequestCounts(
            int total,
            int pending,
            int approved,
            int declined,
            int revisionRequested
    ) {}

    private final EventOrganizerDAO organizerDAO = new EventOrganizerDAO();

    public List<DeclineReason> getActiveDeclineReasons() throws SQLException {
        String sql = """
                SELECT reason_id, reason_code, reason_label, requires_custom_text, is_active
                FROM decline_reasons
                WHERE is_active = 1
                ORDER BY CASE WHEN reason_code = 'OTHER' THEN 1 ELSE 0 END, reason_id ASC
                """;
        List<DeclineReason> reasons = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement stmt = connection.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {
            while (rs.next()) {
                reasons.add(mapDeclineReason(rs));
            }
        }
        return reasons;
    }

    public DeclineReason getDeclineReasonById(long reasonId) throws SQLException {
        String sql = """
                SELECT reason_id, reason_code, reason_label, requires_custom_text, is_active
                FROM decline_reasons
                WHERE reason_id = ?
                """;
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setLong(1, reasonId);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() ? mapDeclineReason(rs) : null;
            }
        }
    }

    public EventRequest submitRequest(EventRequest request, long actorId) throws SQLException {
        String insertSql = """
                INSERT INTO event_requests (
                    requester_id, requester_name, requester_email, requester_contact,
                    title, category, description, objectives, event_type, target_audience,
                    expected_participants, start_datetime, end_datetime, location_id,
                    venue_type, alternative_venue, venue_needs, organizing_club, extra_contact,
                    equipment_needs, technical_needs, special_arrangements,
                    requires_tickets, registration_needed, requested_capacity, notes,
                    request_status
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'PENDING')
                """;
        try (Connection connection = DatabaseConnection.getConnection()) {
            connection.setAutoCommit(false);
            try {
                long requestId;
                try (PreparedStatement stmt = connection.prepareStatement(insertSql, Statement.RETURN_GENERATED_KEYS)) {
                    bindRequestFields(stmt, request);
                    stmt.executeUpdate();
                    try (ResultSet keys = stmt.getGeneratedKeys()) {
                        if (!keys.next()) {
                            throw new SQLException("Failed to create event request.");
                        }
                        requestId = keys.getLong(1);
                    }
                }
                insertHistory(connection, requestId, actorId, HistoryActionType.SUBMITTED,
                        "Event creation request submitted.");
                connection.commit();
                return getRequestById(requestId);
            } catch (SQLException | RuntimeException ex) {
                connection.rollback();
                throw ex;
            }
        }
    }

    public EventRequest reviseAndResubmitRequest(EventRequest request, long actorId) throws SQLException {
        String lockSql = """
                SELECT requester_id, request_status
                FROM event_requests
                WHERE request_id = ?
                FOR UPDATE
                """;
        String updateSql = """
                UPDATE event_requests SET
                    requester_contact = ?, title = ?, category = ?, description = ?, objectives = ?,
                    event_type = ?, target_audience = ?, expected_participants = ?,
                    start_datetime = ?, end_datetime = ?, location_id = ?,
                    venue_type = ?, alternative_venue = ?, venue_needs = ?, organizing_club = ?,
                    extra_contact = ?, equipment_needs = ?, technical_needs = ?, special_arrangements = ?,
                    requires_tickets = ?, registration_needed = ?, requested_capacity = ?, notes = ?,
                    request_status = 'PENDING', submitted_at = CURRENT_TIMESTAMP
                WHERE request_id = ?
                """;
        try (Connection connection = DatabaseConnection.getConnection()) {
            connection.setAutoCommit(false);
            try {
                try (PreparedStatement lockStmt = connection.prepareStatement(lockSql)) {
                    lockStmt.setLong(1, request.getRequestId());
                    try (ResultSet rs = lockStmt.executeQuery()) {
                        if (!rs.next()) {
                            throw new IllegalArgumentException("Event request not found.");
                        }
                        if (rs.getLong("requester_id") != actorId) {
                            throw new SecurityException("Access denied: you can only revise your own requests.");
                        }
                        RequestStatus current = RequestStatus.valueOf(rs.getString("request_status"));
                        if (current != RequestStatus.REVISION_REQUESTED) {
                            throw new IllegalStateException(
                                    "Only requests marked REVISION_REQUESTED can be revised and resubmitted."
                            );
                        }
                    }
                }

                try (PreparedStatement updStmt = connection.prepareStatement(updateSql)) {
                    updStmt.setString(1, request.getRequesterContact());
                    updStmt.setString(2, request.getTitle());
                    updStmt.setString(3, request.getCategory());
                    updStmt.setString(4, request.getDescription());
                    updStmt.setString(5, request.getObjectives());
                    updStmt.setString(6, request.getEventType());
                    updStmt.setString(7, request.getTargetAudience());
                    updStmt.setInt(8, request.getExpectedParticipants());
                    updStmt.setTimestamp(9, Timestamp.valueOf(request.getStartDateTime()));
                    updStmt.setTimestamp(10, Timestamp.valueOf(request.getEndDateTime()));
                    updStmt.setLong(11, request.getLocationId());
                    updStmt.setString(12, request.getVenueType());
                    updStmt.setString(13, request.getAlternativeVenue());
                    updStmt.setString(14, request.getVenueNeeds());
                    updStmt.setString(15, request.getOrganizingClub());
                    updStmt.setString(16, request.getExtraContact());
                    updStmt.setString(17, request.getEquipmentNeeds());
                    updStmt.setString(18, request.getTechnicalNeeds());
                    updStmt.setString(19, request.getSpecialArrangements());
                    updStmt.setBoolean(20, request.isRequiresTickets());
                    updStmt.setBoolean(21, request.isRegistrationNeeded());
                    if (request.getRequestedCapacity() == null) {
                        updStmt.setNull(22, Types.INTEGER);
                    } else {
                        updStmt.setInt(22, request.getRequestedCapacity());
                    }
                    updStmt.setString(23, request.getNotes());
                    updStmt.setLong(24, request.getRequestId());
                    updStmt.executeUpdate();
                }

                insertHistory(connection, request.getRequestId(), actorId, HistoryActionType.UPDATED,
                        "Request updated after revision feedback.");
                insertHistory(connection, request.getRequestId(), actorId, HistoryActionType.RESUBMITTED,
                        "Request resubmitted for admin review.");
                connection.commit();
                return getRequestById(request.getRequestId());
            } catch (SQLException | RuntimeException ex) {
                connection.rollback();
                throw ex;
            }
        }
    }

    /**
     * Atomically approves a PENDING request, creates a DRAFT event, links the location,
     * assigns the requester as event organizer, links the resulting event, and records history.
     */
    public EventRequest approveRequestTransactional(long requestId, long adminId, String comments)
            throws SQLException {
        String lockReqSql = """
                SELECT requester_id, title, description, category, expected_participants,
                       requested_capacity, start_datetime, end_datetime, location_id,
                       request_status, resulting_event_id
                FROM event_requests
                WHERE request_id = ?
                FOR UPDATE
                """;
        String venueSql = """
                SELECT COALESCE(CONCAT(p.location_name, ' - ', c.location_name), c.location_name) AS label,
                       c.is_active
                FROM campus_locations c
                LEFT JOIN campus_locations p ON c.parent_location_id = p.location_id
                WHERE c.location_id = ?
                """;
        String insertEventSql = """
                INSERT INTO events (
                    organizer_id, title, description, category, venue,
                    start_datetime, end_datetime, registration_deadline, capacity, event_status
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, 'DRAFT')
                """;
        String insertEventLocSql = "INSERT INTO event_locations (event_id, location_id) VALUES (?, ?)";
        String updateReqSql = """
                UPDATE event_requests
                SET request_status = 'APPROVED',
                    reviewed_by = ?,
                    reviewed_at = CURRENT_TIMESTAMP,
                    review_comments = ?,
                    resulting_event_id = ?
                WHERE request_id = ?
                """;

        try (Connection connection = DatabaseConnection.getConnection()) {
            connection.setAutoCommit(false);
            try {
                long requesterId;
                String title;
                String description;
                String category;
                int capacity;
                LocalDateTime start;
                LocalDateTime end;
                long locationId;

                try (PreparedStatement lockStmt = connection.prepareStatement(lockReqSql)) {
                    lockStmt.setLong(1, requestId);
                    try (ResultSet rs = lockStmt.executeQuery()) {
                        if (!rs.next()) {
                            throw new IllegalArgumentException("Event request not found.");
                        }
                        RequestStatus status = RequestStatus.valueOf(rs.getString("request_status"));
                        long existingEventId = rs.getLong("resulting_event_id");
                        boolean hasEvent = !rs.wasNull() && existingEventId > 0;
                        if (status != RequestStatus.PENDING || hasEvent) {
                            throw new IllegalStateException(
                                    "Only PENDING requests without an existing event can be approved (current: " + status + ")."
                            );
                        }
                        requesterId = rs.getLong("requester_id");
                        title = rs.getString("title");
                        description = rs.getString("description");
                        category = rs.getString("category");
                        int expected = rs.getInt("expected_participants");
                        int reqCap = rs.getInt("requested_capacity");
                        capacity = (!rs.wasNull() && reqCap > 0) ? reqCap : expected;
                        start = rs.getTimestamp("start_datetime").toLocalDateTime();
                        end = rs.getTimestamp("end_datetime").toLocalDateTime();
                        locationId = rs.getLong("location_id");
                    }
                }

                String venueSummary;
                try (PreparedStatement venueStmt = connection.prepareStatement(venueSql)) {
                    venueStmt.setLong(1, locationId);
                    try (ResultSet rs = venueStmt.executeQuery()) {
                        if (!rs.next() || !rs.getBoolean("is_active")) {
                            throw new IllegalStateException("Selected venue is missing or inactive.");
                        }
                        venueSummary = rs.getString("label");
                        if (venueSummary.length() > 150) {
                            venueSummary = venueSummary.substring(0, 147) + "...";
                        }
                    }
                }

                long eventId;
                try (PreparedStatement evStmt = connection.prepareStatement(insertEventSql, Statement.RETURN_GENERATED_KEYS)) {
                    evStmt.setLong(1, requesterId);
                    evStmt.setString(2, title);
                    evStmt.setString(3, description);
                    evStmt.setString(4, category);
                    evStmt.setString(5, venueSummary);
                    evStmt.setTimestamp(6, Timestamp.valueOf(start));
                    evStmt.setTimestamp(7, Timestamp.valueOf(end));
                    evStmt.setTimestamp(8, Timestamp.valueOf(start));
                    evStmt.setInt(9, capacity);
                    evStmt.executeUpdate();
                    try (ResultSet keys = evStmt.getGeneratedKeys()) {
                        if (!keys.next()) {
                            throw new SQLException("Failed to create draft event.");
                        }
                        eventId = keys.getLong(1);
                    }
                }

                try (PreparedStatement locStmt = connection.prepareStatement(insertEventLocSql)) {
                    locStmt.setLong(1, eventId);
                    locStmt.setLong(2, locationId);
                    locStmt.executeUpdate();
                }

                organizerDAO.assignOrganizerInTransaction(connection, eventId, requesterId, adminId, false);

                try (PreparedStatement updReqStmt = connection.prepareStatement(updateReqSql)) {
                    updReqStmt.setLong(1, adminId);
                    updReqStmt.setString(2, comments);
                    updReqStmt.setLong(3, eventId);
                    updReqStmt.setLong(4, requestId);
                    updReqStmt.executeUpdate();
                }

                insertHistory(connection, requestId, adminId, HistoryActionType.APPROVED,
                        comments != null && !comments.isBlank()
                                ? comments
                                : "Approved and created draft event #" + eventId + ".");
                insertHistory(connection, requestId, adminId, HistoryActionType.ORGANIZER_ASSIGNED,
                        "Assigned requester (user #" + requesterId + ") as organizer for event #" + eventId + ".");

                connection.commit();
                return getRequestById(requestId);
            } catch (SQLException | RuntimeException ex) {
                connection.rollback();
                throw ex;
            }
        }
    }

    public EventRequest declineRequestTransactional(
            long requestId,
            long adminId,
            long reasonId,
            String customReason,
            String comments
    ) throws SQLException {
        String lockSql = "SELECT request_status FROM event_requests WHERE request_id = ? FOR UPDATE";
        String updateSql = """
                UPDATE event_requests
                SET request_status = 'DECLINED',
                    reviewed_by = ?,
                    reviewed_at = CURRENT_TIMESTAMP,
                    decline_reason_id = ?,
                    custom_decline_reason = ?,
                    review_comments = ?
                WHERE request_id = ?
                """;
        try (Connection connection = DatabaseConnection.getConnection()) {
            connection.setAutoCommit(false);
            try {
                try (PreparedStatement lockStmt = connection.prepareStatement(lockSql)) {
                    lockStmt.setLong(1, requestId);
                    try (ResultSet rs = lockStmt.executeQuery()) {
                        if (!rs.next()) {
                            throw new IllegalArgumentException("Event request not found.");
                        }
                        RequestStatus current = RequestStatus.valueOf(rs.getString("request_status"));
                        if (current != RequestStatus.PENDING) {
                            throw new IllegalStateException("Only PENDING requests can be declined.");
                        }
                    }
                }

                DeclineReason reason = getDeclineReasonById(reasonId);
                if (reason == null || !reason.isActive()) {
                    throw new IllegalArgumentException("Valid decline reason is required.");
                }
                if (reason.isRequiresCustomText() && (customReason == null || customReason.isBlank())) {
                    throw new IllegalArgumentException("Custom decline reason is required when selecting Other.");
                }

                try (PreparedStatement updStmt = connection.prepareStatement(updateSql)) {
                    updStmt.setLong(1, adminId);
                    updStmt.setLong(2, reasonId);
                    updStmt.setString(3, customReason);
                    updStmt.setString(4, comments);
                    updStmt.setLong(5, requestId);
                    updStmt.executeUpdate();
                }

                String histText = reason.getReasonLabel()
                        + (customReason != null && !customReason.isBlank() ? ": " + customReason : "")
                        + (comments != null && !comments.isBlank() ? " | " + comments : "");
                insertHistory(connection, requestId, adminId, HistoryActionType.DECLINED, histText);
                connection.commit();
                return getRequestById(requestId);
            } catch (SQLException | RuntimeException ex) {
                connection.rollback();
                throw ex;
            }
        }
    }

    public EventRequest requestRevisionTransactional(long requestId, long adminId, String comments)
            throws SQLException {
        String lockSql = "SELECT request_status FROM event_requests WHERE request_id = ? FOR UPDATE";
        String updateSql = """
                UPDATE event_requests
                SET request_status = 'REVISION_REQUESTED',
                    reviewed_by = ?,
                    reviewed_at = CURRENT_TIMESTAMP,
                    review_comments = ?
                WHERE request_id = ?
                """;
        try (Connection connection = DatabaseConnection.getConnection()) {
            connection.setAutoCommit(false);
            try {
                try (PreparedStatement lockStmt = connection.prepareStatement(lockSql)) {
                    lockStmt.setLong(1, requestId);
                    try (ResultSet rs = lockStmt.executeQuery()) {
                        if (!rs.next()) {
                            throw new IllegalArgumentException("Event request not found.");
                        }
                        RequestStatus current = RequestStatus.valueOf(rs.getString("request_status"));
                        if (current != RequestStatus.PENDING) {
                            throw new IllegalStateException("Revision can only be requested on PENDING requests.");
                        }
                    }
                }

                try (PreparedStatement updStmt = connection.prepareStatement(updateSql)) {
                    updStmt.setLong(1, adminId);
                    updStmt.setString(2, comments);
                    updStmt.setLong(3, requestId);
                    updStmt.executeUpdate();
                }

                insertHistory(connection, requestId, adminId, HistoryActionType.REVISION_REQUESTED, comments);
                connection.commit();
                return getRequestById(requestId);
            } catch (SQLException | RuntimeException ex) {
                connection.rollback();
                throw ex;
            }
        }
    }

    public EventRequest getRequestById(long requestId) throws SQLException {
        String sql = baseSelectSql() + " WHERE r.request_id = ?";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setLong(1, requestId);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() ? mapRequest(rs) : null;
            }
        }
    }

    public List<EventRequest> getRequestsByRequester(long userId) throws SQLException {
        String sql = baseSelectSql() + " WHERE r.requester_id = ? ORDER BY r.submitted_at DESC, r.request_id DESC";
        List<EventRequest> list = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setLong(1, userId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRequest(rs));
                }
            }
        }
        return list;
    }

    public List<EventRequest> getRequestsForAdmin(RequestStatus statusFilter, String searchQuery)
            throws SQLException {
        StringBuilder sql = new StringBuilder(baseSelectSql()).append(" WHERE 1=1");
        List<Object> params = new ArrayList<>();
        if (statusFilter != null) {
            sql.append(" AND r.request_status = ?");
            params.add(statusFilter.name());
        }
        if (searchQuery != null && !searchQuery.isBlank()) {
            sql.append("""
                     AND (LOWER(r.title) LIKE ?
                          OR LOWER(r.requester_name) LIKE ?
                          OR LOWER(r.requester_email) LIKE ?
                          OR LOWER(r.category) LIKE ?)
                    """);
            String pattern = "%" + searchQuery.trim().toLowerCase() + "%";
            params.add(pattern);
            params.add(pattern);
            params.add(pattern);
            params.add(pattern);
        }
        sql.append(" ORDER BY CASE WHEN r.request_status = 'PENDING' THEN 0 ELSE 1 END, r.submitted_at DESC, r.request_id DESC");

        List<EventRequest> list = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement stmt = connection.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) {
                stmt.setObject(i + 1, params.get(i));
            }
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRequest(rs));
                }
            }
        }
        return list;
    }

    public RequestCounts getRequestCounts() throws SQLException {
        String sql = """
                SELECT
                    COUNT(*) AS total_cnt,
                    COALESCE(SUM(CASE WHEN request_status = 'PENDING' THEN 1 ELSE 0 END), 0) AS pending_cnt,
                    COALESCE(SUM(CASE WHEN request_status = 'APPROVED' THEN 1 ELSE 0 END), 0) AS approved_cnt,
                    COALESCE(SUM(CASE WHEN request_status = 'DECLINED' THEN 1 ELSE 0 END), 0) AS declined_cnt,
                    COALESCE(SUM(CASE WHEN request_status = 'REVISION_REQUESTED' THEN 1 ELSE 0 END), 0) AS revision_cnt
                FROM event_requests
                """;
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement stmt = connection.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {
            if (rs.next()) {
                return new RequestCounts(
                        rs.getInt("total_cnt"),
                        rs.getInt("pending_cnt"),
                        rs.getInt("approved_cnt"),
                        rs.getInt("declined_cnt"),
                        rs.getInt("revision_cnt")
                );
            }
        }
        return new RequestCounts(0, 0, 0, 0, 0);
    }

    public List<EventRequestHistory> getHistoryForRequest(long requestId) throws SQLException {
        String sql = """
                SELECT h.*, u.full_name AS actor_name
                FROM event_request_history h
                INNER JOIN users u ON u.user_id = h.actor_id
                WHERE h.request_id = ?
                ORDER BY h.created_at ASC, h.history_id ASC
                """;
        List<EventRequestHistory> history = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setLong(1, requestId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    Timestamp ts = rs.getTimestamp("created_at");
                    history.add(new EventRequestHistory(
                            rs.getLong("history_id"),
                            rs.getLong("request_id"),
                            rs.getLong("actor_id"),
                            rs.getString("actor_name"),
                            HistoryActionType.valueOf(rs.getString("action_type")),
                            rs.getString("comments"),
                            ts == null ? null : ts.toLocalDateTime()
                    ));
                }
            }
        }
        return history;
    }

    public boolean isTicketRequiredForApprovedEvent(long eventId) throws SQLException {
        String sql = "SELECT requires_tickets FROM event_requests WHERE resulting_event_id = ? LIMIT 1";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setLong(1, eventId);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() && rs.getBoolean("requires_tickets");
            }
        } catch (SQLException ex) {
            // If migration 002 has not been applied yet, existing events without requests don't require it
            return false;
        }
    }

    private String baseSelectSql() {
        return """
                SELECT r.*,
                       COALESCE(CONCAT(p.location_name, ' - ', c.location_name), c.location_name) AS location_name,
                       rev.full_name AS reviewer_name,
                       dr.reason_label AS decline_reason_label
                FROM event_requests r
                INNER JOIN campus_locations c ON c.location_id = r.location_id
                LEFT JOIN campus_locations p ON p.location_id = c.parent_location_id
                LEFT JOIN users rev ON rev.user_id = r.reviewed_by
                LEFT JOIN decline_reasons dr ON dr.reason_id = r.decline_reason_id
                """;
    }

    private void bindRequestFields(PreparedStatement stmt, EventRequest req) throws SQLException {
        stmt.setLong(1, req.getRequesterId());
        stmt.setString(2, req.getRequesterName());
        stmt.setString(3, req.getRequesterEmail());
        stmt.setString(4, req.getRequesterContact());
        stmt.setString(5, req.getTitle());
        stmt.setString(6, req.getCategory());
        stmt.setString(7, req.getDescription());
        stmt.setString(8, req.getObjectives());
        stmt.setString(9, req.getEventType());
        stmt.setString(10, req.getTargetAudience());
        stmt.setInt(11, req.getExpectedParticipants());
        stmt.setTimestamp(12, Timestamp.valueOf(req.getStartDateTime()));
        stmt.setTimestamp(13, Timestamp.valueOf(req.getEndDateTime()));
        stmt.setLong(14, req.getLocationId());
        stmt.setString(15, req.getVenueType());
        stmt.setString(16, req.getAlternativeVenue());
        stmt.setString(17, req.getVenueNeeds());
        stmt.setString(18, req.getOrganizingClub());
        stmt.setString(19, req.getExtraContact());
        stmt.setString(20, req.getEquipmentNeeds());
        stmt.setString(21, req.getTechnicalNeeds());
        stmt.setString(22, req.getSpecialArrangements());
        stmt.setBoolean(23, req.isRequiresTickets());
        stmt.setBoolean(24, req.isRegistrationNeeded());
        if (req.getRequestedCapacity() == null) {
            stmt.setNull(25, Types.INTEGER);
        } else {
            stmt.setInt(25, req.getRequestedCapacity());
        }
        stmt.setString(26, req.getNotes());
    }

    private void insertHistory(
            Connection connection,
            long requestId,
            long actorId,
            HistoryActionType actionType,
            String comments
    ) throws SQLException {
        String sql = """
                INSERT INTO event_request_history (request_id, actor_id, action_type, comments)
                VALUES (?, ?, ?, ?)
                """;
        try (PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setLong(1, requestId);
            stmt.setLong(2, actorId);
            stmt.setString(3, actionType.name());
            stmt.setString(4, comments);
            stmt.executeUpdate();
        }
    }

    private DeclineReason mapDeclineReason(ResultSet rs) throws SQLException {
        return new DeclineReason(
                rs.getLong("reason_id"),
                rs.getString("reason_code"),
                rs.getString("reason_label"),
                rs.getBoolean("requires_custom_text"),
                rs.getBoolean("is_active")
        );
    }

    private EventRequest mapRequest(ResultSet rs) throws SQLException {
        EventRequest r = new EventRequest();
        r.setRequestId(rs.getLong("request_id"));
        r.setRequesterId(rs.getLong("requester_id"));
        r.setRequesterName(rs.getString("requester_name"));
        r.setRequesterEmail(rs.getString("requester_email"));
        r.setRequesterContact(rs.getString("requester_contact"));
        r.setTitle(rs.getString("title"));
        r.setCategory(rs.getString("category"));
        r.setDescription(rs.getString("description"));
        r.setObjectives(rs.getString("objectives"));
        r.setEventType(rs.getString("event_type"));
        r.setTargetAudience(rs.getString("target_audience"));
        r.setExpectedParticipants(rs.getInt("expected_participants"));
        r.setStartDateTime(rs.getTimestamp("start_datetime").toLocalDateTime());
        r.setEndDateTime(rs.getTimestamp("end_datetime").toLocalDateTime());
        r.setLocationId(rs.getLong("location_id"));
        r.setLocationName(rs.getString("location_name"));
        r.setVenueType(rs.getString("venue_type"));
        r.setAlternativeVenue(rs.getString("alternative_venue"));
        r.setVenueNeeds(rs.getString("venue_needs"));
        r.setOrganizingClub(rs.getString("organizing_club"));
        r.setExtraContact(rs.getString("extra_contact"));
        r.setEquipmentNeeds(rs.getString("equipment_needs"));
        r.setTechnicalNeeds(rs.getString("technical_needs"));
        r.setSpecialArrangements(rs.getString("special_arrangements"));
        r.setRequiresTickets(rs.getBoolean("requires_tickets"));
        r.setRegistrationNeeded(rs.getBoolean("registration_needed"));
        int reqCap = rs.getInt("requested_capacity");
        r.setRequestedCapacity(rs.wasNull() ? null : reqCap);
        r.setNotes(rs.getString("notes"));
        r.setRequestStatus(RequestStatus.valueOf(rs.getString("request_status")));
        Timestamp subTs = rs.getTimestamp("submitted_at");
        r.setSubmittedAt(subTs == null ? null : subTs.toLocalDateTime());
        Timestamp revTs = rs.getTimestamp("reviewed_at");
        r.setReviewedAt(revTs == null ? null : revTs.toLocalDateTime());
        long revBy = rs.getLong("reviewed_by");
        r.setReviewedBy(rs.wasNull() ? null : revBy);
        r.setReviewerName(rs.getString("reviewer_name"));
        long reasonId = rs.getLong("decline_reason_id");
        r.setDeclineReasonId(rs.wasNull() ? null : reasonId);
        r.setDeclineReasonLabel(rs.getString("decline_reason_label"));
        r.setCustomDeclineReason(rs.getString("custom_decline_reason"));
        r.setReviewComments(rs.getString("review_comments"));
        long resEvent = rs.getLong("resulting_event_id");
        r.setResultingEventId(rs.wasNull() ? null : resEvent);
        return r;
    }
}
