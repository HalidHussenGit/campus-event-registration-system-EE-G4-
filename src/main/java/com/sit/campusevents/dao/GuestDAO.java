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
import java.util.ArrayList;
import java.util.List;

public class GuestDAO {

    public Guest addGuest(Guest guest) throws SQLException {
        String sql = """
                INSERT INTO guests
                (event_id, full_name, email, phone_number, organization,
                 guest_type, invitation_status, attendance_status, invited_by)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement stmt = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            stmt.setLong(1, guest.getEventId());
            stmt.setString(2, guest.getFullName());
            stmt.setString(3, guest.getEmail());
            stmt.setString(4, guest.getPhoneNumber());
            stmt.setString(5, guest.getOrganization());
            stmt.setString(6, guest.getGuestType().name());
            stmt.setString(7, guest.getInvitationStatus().name());
            stmt.setString(8, guest.getAttendanceStatus().name());
            stmt.setLong(9, guest.getInvitedBy());

            stmt.executeUpdate();
            try (ResultSet keys = stmt.getGeneratedKeys()) {
                if (keys.next()) {
                    guest.setGuestId(keys.getLong(1));
                }
            }
            return getGuestById(guest.getGuestId());
        }
    }

    public Guest updateGuest(Guest guest) throws SQLException {
        String sql = """
                UPDATE guests
                SET event_id = ?, full_name = ?, email = ?, phone_number = ?,
                    organization = ?, guest_type = ?, invitation_status = ?, attendance_status = ?
                WHERE guest_id = ?
                """;
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setLong(1, guest.getEventId());
            stmt.setString(2, guest.getFullName());
            stmt.setString(3, guest.getEmail());
            stmt.setString(4, guest.getPhoneNumber());
            stmt.setString(5, guest.getOrganization());
            stmt.setString(6, guest.getGuestType().name());
            stmt.setString(7, guest.getInvitationStatus().name());
            stmt.setString(8, guest.getAttendanceStatus().name());
            stmt.setLong(9, guest.getGuestId());

            if (stmt.executeUpdate() == 0) {
                throw new IllegalArgumentException("Guest not found.");
            }
            return getGuestById(guest.getGuestId());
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
        String sql = """
                SELECT g.*, e.title AS event_title, u.full_name AS invited_by_name
                FROM guests g
                INNER JOIN events e ON e.event_id = g.event_id
                INNER JOIN users u ON u.user_id = g.invited_by
                WHERE g.guest_id = ?
                """;
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setLong(1, guestId);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() ? mapGuest(rs) : null;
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
        StringBuilder sql = new StringBuilder("""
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
            sql.append(" AND (LOWER(g.full_name) LIKE ? OR LOWER(COALESCE(g.email, '')) LIKE ? OR LOWER(COALESCE(g.organization, '')) LIKE ?)");
            String pattern = "%" + searchQuery.trim().toLowerCase() + "%";
            params.add(pattern);
            params.add(pattern);
            params.add(pattern);
        }
        sql.append(" ORDER BY g.invited_at DESC, g.guest_id DESC");

        List<Guest> guests = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement stmt = connection.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) {
                stmt.setObject(i + 1, params.get(i));
            }
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    guests.add(mapGuest(rs));
                }
            }
        }
        return guests;
    }

    private Guest mapGuest(ResultSet rs) throws SQLException {
        Timestamp invitedTs = rs.getTimestamp("invited_at");
        return new Guest(
                rs.getLong("guest_id"),
                rs.getLong("event_id"),
                rs.getString("event_title"),
                rs.getString("full_name"),
                rs.getString("email"),
                rs.getString("phone_number"),
                rs.getString("organization"),
                GuestType.valueOf(rs.getString("guest_type")),
                InvitationStatus.valueOf(rs.getString("invitation_status")),
                GuestAttendanceStatus.valueOf(rs.getString("attendance_status")),
                rs.getLong("invited_by"),
                rs.getString("invited_by_name"),
                invitedTs == null ? null : invitedTs.toLocalDateTime()
        );
    }
}
