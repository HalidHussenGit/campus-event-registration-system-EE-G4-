package com.sit.campusevents.dao;

import com.sit.campusevents.config.DatabaseConnection;
import com.sit.campusevents.models.EventStatus;
import com.sit.campusevents.models.Registration;
import com.sit.campusevents.models.RegistrationStatus;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class RegistrationDAO {

    public record RegistrationDetail(
            long registrationId,
            Long userId,
            long eventId,
            String eventTitle,
            LocalDateTime eventStart,
            String venue,
            long ticketTypeId,
            String ticketName,
            BigDecimal ticketPrice,
            RegistrationStatus status,
            LocalDateTime registeredAt,
            String attendeeName,
            String attendeeEmail,
            String attendeePhone,
            String bookingReference
    ) {}

    public record CancelResult(
            boolean cancelled,
            Long promotedRegistrationId
    ) {}

    /**
     * Transactional registration with SELECT ... FOR UPDATE row locking on the event and ticket type.
     * Prevents overbooking and handles re-registration after cancellation without violating unique constraints.
     */
    public Registration registerTransactional(
            Long userId,
            long eventId,
            long ticketTypeId,
            String attendeeName,
            String attendeeEmail,
            String attendeePhone
    ) throws SQLException {

        String lockEventSql = """
                SELECT event_status, registration_deadline, end_datetime, capacity
                FROM events
                WHERE event_id = ?
                FOR UPDATE
                """;

        String lockTicketSql = """
                SELECT ticket_capacity
                FROM ticket_types
                WHERE ticket_type_id = ? AND event_id = ?
                FOR UPDATE
                """;

        String lockExistingSql = """
                SELECT registration_id, registration_status, user_id
                FROM registrations
                WHERE event_id = ?
                  AND ((? IS NOT NULL AND user_id = ?) OR LOWER(attendee_email) = LOWER(?))
                FOR UPDATE
                """;

        String countEventConfirmedSql = """
                SELECT COUNT(*) FROM registrations
                WHERE event_id = ? AND registration_status = 'CONFIRMED'
                """;

        String countTicketConfirmedSql = """
                SELECT COUNT(*) FROM registrations
                WHERE event_id = ? AND ticket_type_id = ? AND registration_status = 'CONFIRMED'
                """;

        String insertSql = """
                INSERT INTO registrations
                (user_id, event_id, ticket_type_id, registration_status,
                 attendee_name, attendee_email, attendee_phone, booking_reference)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """;

        String reactivateSql = """
                UPDATE registrations
                SET user_id = ?, ticket_type_id = ?, registration_status = ?,
                    registered_at = CURRENT_TIMESTAMP, attendee_name = ?,
                    attendee_email = ?, attendee_phone = ?, booking_reference = ?
                WHERE registration_id = ?
                """;

        String clearStaleAttendanceSql = "DELETE FROM attendance WHERE registration_id = ?";

        try (Connection connection = DatabaseConnection.getConnection()) {
            connection.setAutoCommit(false);

            try {
                // 1. Lock and validate event
                int eventCapacity;
                try (PreparedStatement stmt = connection.prepareStatement(lockEventSql)) {
                    stmt.setLong(1, eventId);
                    try (ResultSet rs = stmt.executeQuery()) {
                        if (!rs.next()) {
                            throw new IllegalArgumentException("Event not found.");
                        }
                        EventStatus eventStatus = EventStatus.valueOf(rs.getString("event_status"));
                        LocalDateTime deadline = rs.getTimestamp("registration_deadline").toLocalDateTime();
                        LocalDateTime end = rs.getTimestamp("end_datetime").toLocalDateTime();
                        eventCapacity = rs.getInt("capacity");

                        if (eventStatus != EventStatus.PUBLISHED) {
                            throw new IllegalStateException("Registration is only allowed for published events.");
                        }
                        LocalDateTime now = LocalDateTime.now();
                        if (now.isAfter(deadline)) {
                            throw new IllegalStateException("Registration deadline has passed.");
                        }
                        if (!now.isBefore(end)) {
                            throw new IllegalStateException("This event has already ended.");
                        }
                    }
                }

                // 2. Lock and validate ticket type belongs to this event
                int ticketCapacity;
                try (PreparedStatement stmt = connection.prepareStatement(lockTicketSql)) {
                    stmt.setLong(1, ticketTypeId);
                    stmt.setLong(2, eventId);
                    try (ResultSet rs = stmt.executeQuery()) {
                        if (!rs.next()) {
                            throw new IllegalArgumentException("Selected ticket type does not belong to this event.");
                        }
                        ticketCapacity = rs.getInt("ticket_capacity");
                    }
                }

                // 3. Lock existing registration rows for this student/email + event to prevent duplicates
                Long cancelledRegistrationId = null;
                try (PreparedStatement stmt = connection.prepareStatement(lockExistingSql)) {
                    stmt.setLong(1, eventId);
                    if (userId == null) {
                        stmt.setNull(2, Types.BIGINT);
                        stmt.setNull(3, Types.BIGINT);
                    } else {
                        stmt.setLong(2, userId);
                        stmt.setLong(3, userId);
                    }
                    stmt.setString(4, attendeeEmail);
                    try (ResultSet rs = stmt.executeQuery()) {
                        while (rs.next()) {
                            RegistrationStatus existingStatus =
                                    RegistrationStatus.valueOf(rs.getString("registration_status"));
                            if (existingStatus != RegistrationStatus.CANCELLED) {
                                throw new IllegalStateException(
                                        "You already have an active (" + existingStatus + ") registration for this event."
                                );
                            }
                            if (cancelledRegistrationId == null) {
                                cancelledRegistrationId = rs.getLong("registration_id");
                            }
                        }
                    }
                }

                // 4. Recalculate capacities under lock
                int eventConfirmed = queryCount(connection, countEventConfirmedSql, eventId, null);
                int ticketConfirmed = queryCount(connection, countTicketConfirmedSql, eventId, ticketTypeId);

                RegistrationStatus targetStatus =
                        (eventConfirmed < eventCapacity && ticketConfirmed < ticketCapacity)
                                ? RegistrationStatus.CONFIRMED
                                : RegistrationStatus.WAITLISTED;

                String bookingReference = generateBookingReference(eventId);
                long registrationId;

                if (cancelledRegistrationId != null) {
                    try (PreparedStatement delAtt = connection.prepareStatement(clearStaleAttendanceSql)) {
                        delAtt.setLong(1, cancelledRegistrationId);
                        delAtt.executeUpdate();
                    }
                    try (PreparedStatement upd = connection.prepareStatement(reactivateSql)) {
                        if (userId == null) {
                            upd.setNull(1, Types.BIGINT);
                        } else {
                            upd.setLong(1, userId);
                        }
                        upd.setLong(2, ticketTypeId);
                        upd.setString(3, targetStatus.name());
                        upd.setString(4, attendeeName);
                        upd.setString(5, attendeeEmail);
                        upd.setString(6, attendeePhone);
                        upd.setString(7, bookingReference);
                        upd.setLong(8, cancelledRegistrationId);
                        upd.executeUpdate();
                    }
                    registrationId = cancelledRegistrationId;
                } else {
                    try (PreparedStatement ins = connection.prepareStatement(
                            insertSql, PreparedStatement.RETURN_GENERATED_KEYS)) {
                        if (userId == null) {
                            ins.setNull(1, Types.BIGINT);
                        } else {
                            ins.setLong(1, userId);
                        }
                        ins.setLong(2, eventId);
                        ins.setLong(3, ticketTypeId);
                        ins.setString(4, targetStatus.name());
                        ins.setString(5, attendeeName);
                        ins.setString(6, attendeeEmail);
                        ins.setString(7, attendeePhone);
                        ins.setString(8, bookingReference);
                        ins.executeUpdate();

                        try (ResultSet keys = ins.getGeneratedKeys()) {
                            if (!keys.next()) {
                                throw new SQLException("Creating registration failed. No ID was returned.");
                            }
                            registrationId = keys.getLong(1);
                        }
                    }
                }

                connection.commit();
                return getRegistrationById(registrationId);

            } catch (SQLException | RuntimeException ex) {
                connection.rollback();
                throw ex;
            }
        }
    }

    /**
     * Cancels a registration and, if it was CONFIRMED, promotes the earliest eligible WAITLISTED
     * registration in FIFO order within the same transaction using row locking.
     */
    public CancelResult cancelAndPromoteTransactional(long registrationId) throws SQLException {
        String lockRegSql = """
                SELECT registration_id, event_id, ticket_type_id, registration_status
                FROM registrations
                WHERE registration_id = ?
                FOR UPDATE
                """;
        String lockEventSql = "SELECT capacity, event_status, end_datetime FROM events WHERE event_id = ? FOR UPDATE";
        String cancelSql = "UPDATE registrations SET registration_status = 'CANCELLED' WHERE registration_id = ?";
        String countEventConfirmedSql = """
                SELECT COUNT(*) FROM registrations
                WHERE event_id = ? AND registration_status = 'CONFIRMED'
                """;
        String findNextEligibleWaitlistedSql = """
                SELECT r.registration_id
                FROM registrations r
                INNER JOIN ticket_types t
                    ON t.ticket_type_id = r.ticket_type_id AND t.event_id = r.event_id
                WHERE r.event_id = ?
                  AND r.registration_status = 'WAITLISTED'
                  AND (
                        SELECT COUNT(*)
                        FROM registrations r2
                        WHERE r2.event_id = r.event_id
                          AND r2.ticket_type_id = r.ticket_type_id
                          AND r2.registration_status = 'CONFIRMED'
                      ) < t.ticket_capacity
                ORDER BY r.registered_at ASC, r.registration_id ASC
                LIMIT 1
                FOR UPDATE OF r
                """;
        String promoteSql = """
                UPDATE registrations
                SET registration_status = 'CONFIRMED'
                WHERE registration_id = ? AND registration_status = 'WAITLISTED'
                """;

        try (Connection connection = DatabaseConnection.getConnection()) {
            connection.setAutoCommit(false);
            try {
                long eventId;
                RegistrationStatus previousStatus;

                try (PreparedStatement stmt = connection.prepareStatement(lockRegSql)) {
                    stmt.setLong(1, registrationId);
                    try (ResultSet rs = stmt.executeQuery()) {
                        if (!rs.next()) {
                            connection.rollback();
                            return new CancelResult(false, null);
                        }
                        eventId = rs.getLong("event_id");
                        previousStatus = RegistrationStatus.valueOf(rs.getString("registration_status"));
                    }
                }

                if (previousStatus == RegistrationStatus.CANCELLED) {
                    connection.rollback();
                    return new CancelResult(false, null);
                }

                int eventCapacity;
                EventStatus eventStatus;
                LocalDateTime eventEnd;
                try (PreparedStatement stmt = connection.prepareStatement(lockEventSql)) {
                    stmt.setLong(1, eventId);
                    try (ResultSet rs = stmt.executeQuery()) {
                        if (!rs.next()) {
                            throw new SQLException("Associated event not found.");
                        }
                        eventCapacity = rs.getInt("capacity");
                        eventStatus = EventStatus.valueOf(rs.getString("event_status"));
                        eventEnd = rs.getTimestamp("end_datetime").toLocalDateTime();
                    }
                }

                try (PreparedStatement stmt = connection.prepareStatement(cancelSql)) {
                    stmt.setLong(1, registrationId);
                    stmt.executeUpdate();
                }

                Long promotedId = null;
                if (previousStatus == RegistrationStatus.CONFIRMED
                        && eventStatus == EventStatus.PUBLISHED
                        && LocalDateTime.now().isBefore(eventEnd)) {
                    int confirmedAfterCancel = queryCount(connection, countEventConfirmedSql, eventId, null);
                    if (confirmedAfterCancel < eventCapacity) {
                        try (PreparedStatement findStmt = connection.prepareStatement(findNextEligibleWaitlistedSql)) {
                            findStmt.setLong(1, eventId);
                            try (ResultSet rs = findStmt.executeQuery()) {
                                if (rs.next()) {
                                    long candidateId = rs.getLong("registration_id");
                                    try (PreparedStatement promStmt = connection.prepareStatement(promoteSql)) {
                                        promStmt.setLong(1, candidateId);
                                        if (promStmt.executeUpdate() > 0) {
                                            promotedId = candidateId;
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                connection.commit();
                return new CancelResult(true, promotedId);

            } catch (SQLException | RuntimeException ex) {
                connection.rollback();
                throw ex;
            }
        }
    }

    /**
     * Promotes the earliest eligible waitlisted registration for an event (if capacity permits).
     */
    public Long promoteNextWaitlisted(long eventId) throws SQLException {
        String lockEventSql = "SELECT capacity, event_status, end_datetime FROM events WHERE event_id = ? FOR UPDATE";
        String countEventConfirmedSql = """
                SELECT COUNT(*) FROM registrations
                WHERE event_id = ? AND registration_status = 'CONFIRMED'
                """;
        String findNextSql = """
                SELECT r.registration_id
                FROM registrations r
                INNER JOIN ticket_types t
                    ON t.ticket_type_id = r.ticket_type_id AND t.event_id = r.event_id
                WHERE r.event_id = ?
                  AND r.registration_status = 'WAITLISTED'
                  AND (
                        SELECT COUNT(*)
                        FROM registrations r2
                        WHERE r2.event_id = r.event_id
                          AND r2.ticket_type_id = r.ticket_type_id
                          AND r2.registration_status = 'CONFIRMED'
                      ) < t.ticket_capacity
                ORDER BY r.registered_at ASC, r.registration_id ASC
                LIMIT 1
                FOR UPDATE OF r
                """;
        String promoteSql = """
                UPDATE registrations
                SET registration_status = 'CONFIRMED'
                WHERE registration_id = ? AND registration_status = 'WAITLISTED'
                """;

        try (Connection connection = DatabaseConnection.getConnection()) {
            connection.setAutoCommit(false);
            try {
                int eventCapacity;
                EventStatus eventStatus;
                LocalDateTime eventEnd;
                try (PreparedStatement stmt = connection.prepareStatement(lockEventSql)) {
                    stmt.setLong(1, eventId);
                    try (ResultSet rs = stmt.executeQuery()) {
                        if (!rs.next()) {
                            connection.rollback();
                            return null;
                        }
                        eventCapacity = rs.getInt("capacity");
                        eventStatus = EventStatus.valueOf(rs.getString("event_status"));
                        eventEnd = rs.getTimestamp("end_datetime").toLocalDateTime();
                    }
                }

                if (eventStatus != EventStatus.PUBLISHED || !LocalDateTime.now().isBefore(eventEnd)) {
                    connection.rollback();
                    return null;
                }

                int eventConfirmed = queryCount(connection, countEventConfirmedSql, eventId, null);
                if (eventConfirmed >= eventCapacity) {
                    connection.rollback();
                    return null;
                }

                Long promotedId = null;
                try (PreparedStatement findStmt = connection.prepareStatement(findNextSql)) {
                    findStmt.setLong(1, eventId);
                    try (ResultSet rs = findStmt.executeQuery()) {
                        if (rs.next()) {
                            long candidateId = rs.getLong("registration_id");
                            try (PreparedStatement promStmt = connection.prepareStatement(promoteSql)) {
                                promStmt.setLong(1, candidateId);
                                if (promStmt.executeUpdate() > 0) {
                                    promotedId = candidateId;
                                }
                            }
                        }
                    }
                }
                connection.commit();
                return promotedId;
            } catch (SQLException | RuntimeException ex) {
                connection.rollback();
                throw ex;
            }
        }
    }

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
                statement.setTimestamp(5, Timestamp.valueOf(LocalDateTime.now()));
            } else {
                statement.setTimestamp(5, Timestamp.valueOf(registration.getRegisteredAt()));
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
    public Registration getRegistrationById(long registrationId) throws SQLException {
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
    public List<Registration> getRegistrationsByUser(long userId) throws SQLException {
        List<Registration> registrations = new ArrayList<>();
        String sql = "SELECT * FROM registrations WHERE user_id = ? ORDER BY registered_at DESC";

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

    public List<RegistrationDetail> getRegistrationDetailsByUser(long userId) throws SQLException {
        String sql = """
                SELECT r.*, e.title AS event_title, e.start_datetime, e.venue,
                       t.ticket_name, t.price
                FROM registrations r
                INNER JOIN events e ON e.event_id = r.event_id
                INNER JOIN ticket_types t ON t.ticket_type_id = r.ticket_type_id
                WHERE r.user_id = ?
                ORDER BY r.registered_at DESC, r.registration_id DESC
                """;
        List<RegistrationDetail> details = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, userId);
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    details.add(mapDetail(rs));
                }
            }
        }
        return details;
    }

    public List<RegistrationDetail> getRegistrationDetails(Long eventIdFilter, RegistrationStatus statusFilter)
            throws SQLException {
        StringBuilder sql = new StringBuilder("""
                SELECT r.*, e.title AS event_title, e.start_datetime, e.venue,
                       t.ticket_name, t.price
                FROM registrations r
                INNER JOIN events e ON e.event_id = r.event_id
                INNER JOIN ticket_types t ON t.ticket_type_id = r.ticket_type_id
                WHERE 1=1
                """);
        List<Object> params = new ArrayList<>();
        if (eventIdFilter != null && eventIdFilter > 0) {
            sql.append(" AND r.event_id = ?");
            params.add(eventIdFilter);
        }
        if (statusFilter != null) {
            sql.append(" AND r.registration_status = ?");
            params.add(statusFilter.name());
        }
        sql.append(" ORDER BY r.registered_at DESC, r.registration_id DESC");

        List<RegistrationDetail> details = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) {
                statement.setObject(i + 1, params.get(i));
            }
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    details.add(mapDetail(rs));
                }
            }
        }
        return details;
    }

    // Retrieves all registrations
    public List<Registration> getAllRegistrations() throws SQLException {
        List<Registration> registrations = new ArrayList<>();
        String sql = "SELECT * FROM registrations ORDER BY registered_at DESC";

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
    public boolean updateRegistrationStatus(long registrationId, RegistrationStatus status)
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
    public int getConfirmedCount(long eventId, long ticketTypeId) throws SQLException {
        String sql = """
                SELECT COUNT(*) FROM registrations
                WHERE event_id = ?
                  AND ticket_type_id = ?
                  AND registration_status = 'CONFIRMED'
                """;
        try (Connection connection = DatabaseConnection.getConnection()) {
            return queryCount(connection, sql, eventId, ticketTypeId);
        }
    }

    public int getEventConfirmedCount(long eventId) throws SQLException {
        String sql = """
                SELECT COUNT(*) FROM registrations
                WHERE event_id = ? AND registration_status = 'CONFIRMED'
                """;
        try (Connection connection = DatabaseConnection.getConnection()) {
            return queryCount(connection, sql, eventId, null);
        }
    }

    // Counts waitlisted registrations for a particular ticket type
    public int getWaitlistedCount(long eventId, long ticketTypeId) throws SQLException {
        String sql = """
                SELECT COUNT(*) FROM registrations
                WHERE event_id = ?
                  AND ticket_type_id = ?
                  AND registration_status = 'WAITLISTED'
                """;
        try (Connection connection = DatabaseConnection.getConnection()) {
            return queryCount(connection, sql, eventId, ticketTypeId);
        }
    }

    // Checks whether an email has an active registration for an event
    public boolean hasActiveRegistrationForEventAndEmail(String attendeeEmail, long eventId)
            throws SQLException {
        String sql = """
                SELECT COUNT(*) FROM registrations
                WHERE LOWER(attendee_email) = LOWER(?)
                  AND event_id = ?
                  AND registration_status <> 'CANCELLED'
                """;

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, attendeeEmail);
            statement.setLong(2, eventId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() && resultSet.getInt(1) > 0;
            }
        }
    }

    private int queryCount(Connection connection, String sql, long eventId, Long ticketTypeId)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, eventId);
            if (ticketTypeId != null) {
                statement.setLong(2, ticketTypeId);
            }
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    private String generateBookingReference(long eventId) {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase();
        return "SIT-" + eventId + "-" + suffix;
    }

    private RegistrationDetail mapDetail(ResultSet rs) throws SQLException {
        long userIdValue = rs.getLong("user_id");
        Long userId = rs.wasNull() ? null : userIdValue;
        Timestamp regTs = rs.getTimestamp("registered_at");
        Timestamp startTs = rs.getTimestamp("start_datetime");

        return new RegistrationDetail(
                rs.getLong("registration_id"),
                userId,
                rs.getLong("event_id"),
                rs.getString("event_title"),
                startTs == null ? null : startTs.toLocalDateTime(),
                rs.getString("venue"),
                rs.getLong("ticket_type_id"),
                rs.getString("ticket_name"),
                rs.getBigDecimal("price"),
                RegistrationStatus.valueOf(rs.getString("registration_status")),
                regTs == null ? null : regTs.toLocalDateTime(),
                rs.getString("attendee_name"),
                rs.getString("attendee_email"),
                rs.getString("attendee_phone"),
                rs.getString("booking_reference")
        );
    }

    private Registration mapRegistration(ResultSet resultSet) throws SQLException {
        long userIdValue = resultSet.getLong("user_id");
        Long userId = resultSet.wasNull() ? null : userIdValue;
        Timestamp timestamp = resultSet.getTimestamp("registered_at");

        return new Registration(
                resultSet.getLong("registration_id"),
                userId,
                resultSet.getLong("event_id"),
                resultSet.getLong("ticket_type_id"),
                RegistrationStatus.valueOf(resultSet.getString("registration_status")),
                timestamp == null ? null : timestamp.toLocalDateTime(),
                resultSet.getString("attendee_name"),
                resultSet.getString("attendee_email"),
                resultSet.getString("attendee_phone"),
                resultSet.getString("booking_reference")
        );
    }
}
