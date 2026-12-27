package com.sit.campusevents.dao;

import com.sit.campusevents.config.DatabaseConnection;
import com.sit.campusevents.models.Guest;
import com.sit.campusevents.models.Guest.GuestAttendanceStatus;
import com.sit.campusevents.models.Guest.GuestType;
import com.sit.campusevents.models.Guest.InvitationStatus;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

public class GuestDAO {

    public boolean hasExtendedGuestColumns() throws SQLException {
        try (Connection connection = DatabaseConnection.getConnection()) {
            return hasExtendedGuestColumns(connection);
        }
    }

    private boolean hasExtendedGuestColumns(Connection connection) throws SQLException {
        String sql = """
                SELECT COUNT(*) FROM information_schema.COLUMNS
                WHERE TABLE_SCHEMA = DATABASE()
                  AND TABLE_NAME = 'guests'
                  AND COLUMN_NAME IN ('position', 'ticket_type_id')
                """;
        try (PreparedStatement stmt = connection.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {
            return rs.next() && rs.getInt(1) == 2;
        }
    }

    public Guest addGuest(Guest guest) throws SQLException {
        String legacySql = """
                INSERT INTO guests
                (event_id, full_name, email, phone_number, organization,
                 guest_type, invitation_status, attendance_status, invited_by)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        String extendedSql = """
                INSERT INTO guests
                (event_id, ticket_type_id, full_name, email, phone_number, organization, position,
                 guest_type, invitation_status, attendance_status, invited_by)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;

        try (Connection connection = DatabaseConnection.getConnection()) {
            boolean hasExt = hasExtendedGuestColumns(connection);
            String sql = hasExt ? extendedSql : legacySql;
            try (PreparedStatement stmt = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                int idx = 1;
                stmt.setLong(idx++, guest.getEventId());
                if (hasExt) {
                    if (guest.getTicketTypeId() == null) {
                        stmt.setNull(idx++, Types.BIGINT);
                    } else {
                        stmt.setLong(idx++, guest.getTicketTypeId());
                    }
                }
                stmt.setString(idx++, guest.getFullName());
                stmt.setString(idx++, guest.getEmail());
                stmt.setString(idx++, guest.getPhoneNumber());
                stmt.setString(idx++, guest.getOrganization());
                if (hasExt) {
                    if (guest.getPosition() == null || guest.getPosition().isBlank()) {
                        stmt.setNull(idx++, Types.VARCHAR);
                    } else {
                        stmt.setString(idx++, guest.getPosition());
                    }
                }
                stmt.setString(idx++, guest.getGuestType().name());
                stmt.setString(idx++, guest.getInvitationStatus().name());
                stmt.setString(idx++, guest.getAttendanceStatus().name());
                stmt.setLong(idx, guest.getInvitedBy());

                stmt.executeUpdate();
                try (ResultSet keys = stmt.getGeneratedKeys()) {
                    if (keys.next()) {
                        guest.setGuestId(keys.getLong(1));
                    }
                }
                return getGuestById(guest.getGuestId());
            }
        }
    }

    public Guest updateGuest(Guest guest) throws SQLException {
        String legacySql = """
                UPDATE guests
                SET event_id = ?, full_name = ?, email = ?, phone_number = ?,
                    organization = ?, guest_type = ?, invitation_status = ?, attendance_status = ?
                WHERE guest_id = ?
                """;
        String extendedSql = """
                UPDATE guests
                SET event_id = ?, ticket_type_id = ?, full_name = ?, email = ?, phone_number = ?,
                    organization = ?, position = ?, guest_type = ?, invitation_status = ?, attendance_status = ?
                WHERE guest_id = ?
                """;

        try (Connection connection = DatabaseConnection.getConnection()) {
            boolean hasExt = hasExtendedGuestColumns(connection);
            String sql = hasExt ? extendedSql : legacySql;
            try (PreparedStatement stmt = connection.prepareStatement(sql)) {
                int idx = 1;
                stmt.setLong(idx++, guest.getEventId());
                if (hasExt) {
                    if (guest.getTicketTypeId() == null) {
                        stmt.setNull(idx++, Types.BIGINT);
                    } else {
                        stmt.setLong(idx++, guest.getTicketTypeId());
                    }
                }
                stmt.setString(idx++, guest.getFullName());
                stmt.setString(idx++, guest.getEmail());
                stmt.setString(idx++, guest.getPhoneNumber());
                stmt.setString(idx++, guest.getOrganization());
                if (hasExt) {
                    if (guest.getPosition() == null || guest.getPosition().isBlank()) {
                        stmt.setNull(idx++, Types.VARCHAR);
                    } else {
                        stmt.setString(idx++, guest.getPosition());
                    }
                }
                stmt.setString(idx++, guest.getGuestType().name());
                stmt.setString(idx++, guest.getInvitationStatus().name());
                stmt.setString(idx++, guest.getAttendanceStatus().name());
                stmt.setLong(idx, guest.getGuestId());

                if (stmt.executeUpdate() == 0) {
                    throw new IllegalArgumentException("Guest not found.");
                }
                return getGuestById(guest.getGuestId());
            }
        }
    }

    public boolean updateInvitationStatus(long guestId, InvitationStatus status) throws SQLException {
        String sql = "UPDATE guests SET invitation_status = ? WHERE guest_id = ?";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setString(1, status.name());
            stmt.setLong(2, guestId);
            return stmt.executeUpdate() > 0;
        }
    }

    public boolean updateAttendanceStatus(long guestId, GuestAttendanceStatus status) throws SQLException {
        String sql = "UPDATE guests SET attendance_status = ? WHERE guest_id = ?";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setString(1, status.name());
            stmt.setLong(2, guestId);
            return stmt.executeUpdate() > 0;
        }
    }

    public Guest getGuestById(long guestId) throws SQLException {
        try (Connection connection = DatabaseConnection.getConnection()) {
            boolean hasExt = hasExtendedGuestColumns(connection);
            String sql = hasExt
                    ? """
                    SELECT g.*, e.title AS event_title, u.full_name AS invited_by_name,
                           t.ticket_name AS ticket_type_name
                    FROM guests g
                    INNER JOIN events e ON e.event_id = g.event_id
                    INNER JOIN users u ON u.user_id = g.invited_by
                    LEFT JOIN ticket_types t
                           ON t.ticket_type_id = g.ticket_type_id AND t.event_id = g.event_id
                    WHERE g.guest_id = ?
                    """
                    : """
                    SELECT g.*, e.title AS event_title, u.full_name AS invited_by_name
                    FROM guests g
                    INNER JOIN events e ON e.event_id = g.event_id
                    INNER JOIN users u ON u.user_id = g.invited_by
                    WHERE g.guest_id = ?
                    """;
            try (PreparedStatement stmt = connection.prepareStatement(sql)) {
                stmt.setLong(1, guestId);
                try (ResultSet rs = stmt.executeQuery()) {
                    return rs.next() ? mapGuest(rs, hasExt) : null;
                }
            }
        }
    }

    public boolean deleteGuest(long guestId) throws SQLException {
        String sql = "DELETE FROM guests WHERE guest_id = ? AND attendance_status = 'NOT_MARKED'";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setLong(1, guestId);
            return stmt.executeUpdate() > 0;
        }
    }

    public List<Guest> searchGuests(Long eventIdFilter, String searchQuery) throws SQLException {
        return searchGuests(eventIdFilter, searchQuery, null, null);
    }

    public List<Guest> searchGuests(
            Long eventIdFilter,
            String searchQuery,
            GuestType typeFilter,
            InvitationStatus invitationFilter
    ) throws SQLException {
        List<Guest> guests = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection()) {
            boolean hasExt = hasExtendedGuestColumns(connection);
            StringBuilder sql = new StringBuilder(hasExt
                    ? """
                    SELECT g.*, e.title AS event_title, u.full_name AS invited_by_name,
                           t.ticket_name AS ticket_type_name
                    FROM guests g
                    INNER JOIN events e ON e.event_id = g.event_id
                    INNER JOIN users u ON u.user_id = g.invited_by
                    LEFT JOIN ticket_types t
                           ON t.ticket_type_id = g.ticket_type_id AND t.event_id = g.event_id
                    WHERE 1=1
                    """
                    : """
                    SELECT g.*, e.title AS event_title, u.full_name AS invited_by_name
                    FROM guests g
                    INNER JOIN events e ON e.event_id = g.event_id
                    INNER JOIN users u ON u.user_id = g.invited_by
                    WHERE 1=1
                    """);
            List<Object> params = new ArrayList<>();
            if (eventIdFilter != null && eventIdFilter > 0) {
                sql.append(" AND g.event_id = ?");
                params.add(eventIdFilter);
            }
            if (typeFilter != null) {
                sql.append(" AND g.guest_type = ?");
                params.add(typeFilter.name());
            }
            if (invitationFilter != null) {
                sql.append(" AND g.invitation_status = ?");
                params.add(invitationFilter.name());
            }
            if (searchQuery != null && !searchQuery.isBlank()) {
                sql.append(hasExt
                        ? " AND (LOWER(g.full_name) LIKE ? OR LOWER(COALESCE(g.email, '')) LIKE ? OR LOWER(COALESCE(g.organization, '')) LIKE ? OR LOWER(COALESCE(g.position, '')) LIKE ?)"
                        : " AND (LOWER(g.full_name) LIKE ? OR LOWER(COALESCE(g.email, '')) LIKE ? OR LOWER(COALESCE(g.organization, '')) LIKE ?)");
                String pattern = "%" + searchQuery.trim().toLowerCase() + "%";
                params.add(pattern);
                params.add(pattern);
                params.add(pattern);
                if (hasExt) {
                    params.add(pattern);
                }
            }
            sql.append(" ORDER BY g.invited_at DESC, g.guest_id DESC");

            try (PreparedStatement stmt = connection.prepareStatement(sql.toString())) {
                for (int i = 0; i < params.size(); i++) {
                    stmt.setObject(i + 1, params.get(i));
                }
                try (ResultSet rs = stmt.executeQuery()) {
                    while (rs.next()) {
                        guests.add(mapGuest(rs, hasExt));
                    }
                }
            }
        }
        return guests;
    }

    private Guest mapGuest(ResultSet rs, boolean hasExt) throws SQLException {
        Timestamp invitedTs = rs.getTimestamp("invited_at");
        Long ticketTypeId = null;
        String ticketTypeName = null;
        String position = null;
        if (hasExt) {
            long rawTicket = rs.getLong("ticket_type_id");
            ticketTypeId = rs.wasNull() ? null : rawTicket;
            ticketTypeName = rs.getString("ticket_type_name");
            position = rs.getString("position");
        }
        return new Guest(
                rs.getLong("guest_id"),
                rs.getLong("event_id"),
                ticketTypeId,
                ticketTypeName,
                rs.getString("event_title"),
                rs.getString("full_name"),
                rs.getString("email"),
                rs.getString("phone_number"),
                rs.getString("organization"),
                position,
                GuestType.valueOf(rs.getString("guest_type")),
                InvitationStatus.valueOf(rs.getString("invitation_status")),
                GuestAttendanceStatus.valueOf(rs.getString("attendance_status")),
                rs.getLong("invited_by"),
                rs.getString("invited_by_name"),
                invitedTs == null ? null : invitedTs.toLocalDateTime()
        );
    }
}
