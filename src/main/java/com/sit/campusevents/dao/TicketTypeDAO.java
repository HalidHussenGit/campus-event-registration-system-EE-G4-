package com.sit.campusevents.dao;

import com.sit.campusevents.config.DatabaseConnection;
import com.sit.campusevents.models.TicketType;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

public class TicketTypeDAO {

    public TicketType createTicketType(TicketType ticketType) throws SQLException {
        String sql = """
                INSERT INTO ticket_types (event_id, ticket_name, description, price, ticket_capacity)
                VALUES (?, ?, ?, ?, ?)
                """;
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setLong(1, ticketType.getEventId());
            statement.setString(2, ticketType.getTicketName());
            statement.setString(3, ticketType.getDescription());
            statement.setBigDecimal(4, ticketType.getPrice());
            statement.setInt(5, ticketType.getTicketCapacity());
            statement.executeUpdate();

            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (keys.next()) {
                    ticketType.setTicketTypeId(keys.getLong(1));
                }
            }
            return getTicketTypeById(ticketType.getTicketTypeId());
        }
    }

    public TicketType updateTicketType(TicketType ticketType) throws SQLException {
        String sql = """
                UPDATE ticket_types
                SET ticket_name = ?, description = ?, price = ?, ticket_capacity = ?
                WHERE ticket_type_id = ? AND event_id = ?
                """;
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, ticketType.getTicketName());
            statement.setString(2, ticketType.getDescription());
            statement.setBigDecimal(3, ticketType.getPrice());
            statement.setInt(4, ticketType.getTicketCapacity());
            statement.setLong(5, ticketType.getTicketTypeId());
            statement.setLong(6, ticketType.getEventId());

            int rows = statement.executeUpdate();
            if (rows == 0) {
                throw new IllegalArgumentException("Ticket type not found for this event.");
            }
            return getTicketTypeById(ticketType.getTicketTypeId());
        }
    }

    public TicketType getTicketTypeById(long ticketTypeId) throws SQLException {
        String sql = """
                SELECT t.ticket_type_id, t.event_id, t.ticket_name, t.description, t.price,
                       t.ticket_capacity, t.created_at,
                       e.capacity AS event_capacity,
                       (SELECT COUNT(*) FROM registrations r
                        WHERE r.ticket_type_id = t.ticket_type_id
                          AND r.event_id = t.event_id
                          AND r.registration_status = 'CONFIRMED') AS ticket_confirmed,
                       (SELECT COUNT(*) FROM registrations r2
                        WHERE r2.event_id = t.event_id
                          AND r2.registration_status = 'CONFIRMED') AS event_confirmed
                FROM ticket_types t
                INNER JOIN events e ON e.event_id = t.event_id
                WHERE t.ticket_type_id = ?
                """;
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, ticketTypeId);
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next() ? mapTicketType(rs) : null;
            }
        }
    }

    public List<TicketType> getTicketTypesByEvent(long eventId) throws SQLException {
        List<TicketType> list = new ArrayList<>();
        String sql = """
                SELECT t.ticket_type_id, t.event_id, t.ticket_name, t.description, t.price,
                       t.ticket_capacity, t.created_at,
                       e.capacity AS event_capacity,
                       (SELECT COUNT(*) FROM registrations r
                        WHERE r.ticket_type_id = t.ticket_type_id
                          AND r.event_id = t.event_id
                          AND r.registration_status = 'CONFIRMED') AS ticket_confirmed,
                       (SELECT COUNT(*) FROM registrations r2
                        WHERE r2.event_id = t.event_id
                          AND r2.registration_status = 'CONFIRMED') AS event_confirmed
                FROM ticket_types t
                INNER JOIN events e ON e.event_id = t.event_id
                WHERE t.event_id = ?
                ORDER BY t.price ASC, t.ticket_name ASC
                """;
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, eventId);
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    list.add(mapTicketType(rs));
                }
            }
        }
        return list;
    }

    public int getTotalTicketCapacityForEvent(long eventId) throws SQLException {
        String sql = "SELECT COALESCE(SUM(ticket_capacity), 0) FROM ticket_types WHERE event_id = ?";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, eventId);
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    public boolean deleteTicketType(long ticketTypeId, long eventId) throws SQLException {
        String checkRegSql = "SELECT COUNT(*) FROM registrations WHERE ticket_type_id = ? AND event_id = ?";
        String checkGuestSql = "SELECT COUNT(*) FROM guests WHERE ticket_type_id = ? AND event_id = ?";
        String deleteSql = "DELETE FROM ticket_types WHERE ticket_type_id = ? AND event_id = ?";
        try (Connection connection = DatabaseConnection.getConnection()) {
            try (PreparedStatement checkStmt = connection.prepareStatement(checkRegSql)) {
                checkStmt.setLong(1, ticketTypeId);
                checkStmt.setLong(2, eventId);
                try (ResultSet rs = checkStmt.executeQuery()) {
                    if (rs.next() && rs.getInt(1) > 0) {
                        throw new IllegalStateException("Cannot delete a ticket type with existing registrations.");
                    }
                }
            }
            try (PreparedStatement checkGuestStmt = connection.prepareStatement(checkGuestSql)) {
                checkGuestStmt.setLong(1, ticketTypeId);
                checkGuestStmt.setLong(2, eventId);
                try (ResultSet rs = checkGuestStmt.executeQuery()) {
                    if (rs.next() && rs.getInt(1) > 0) {
                        throw new IllegalStateException("Cannot delete a ticket type assigned to existing guests.");
                    }
                }
            } catch (SQLException ex) {
                if (!(ex.getErrorCode() == 1054 || "42S22".equals(ex.getSQLState()))) {
                    throw ex;
                }
            }
            try (PreparedStatement delStmt = connection.prepareStatement(deleteSql)) {
                delStmt.setLong(1, ticketTypeId);
                delStmt.setLong(2, eventId);
                return delStmt.executeUpdate() > 0;
            }
        }
    }

    private TicketType mapTicketType(ResultSet rs) throws SQLException {
        Timestamp created = rs.getTimestamp("created_at");
        TicketType ticket = new TicketType(
                rs.getLong("ticket_type_id"),
                rs.getLong("event_id"),
                rs.getString("ticket_name"),
                rs.getString("description"),
                rs.getBigDecimal("price"),
                rs.getInt("ticket_capacity"),
                created == null ? null : created.toLocalDateTime()
        );
        int ticketConfirmed = rs.getInt("ticket_confirmed");
        int eventConfirmed = rs.getInt("event_confirmed");
        int eventCapacity = rs.getInt("event_capacity");

        int ticketRemaining = Math.max(0, ticket.getTicketCapacity() - ticketConfirmed);
        int eventRemaining = Math.max(0, eventCapacity - eventConfirmed);

        ticket.setConfirmedCount(ticketConfirmed);
        ticket.setRemainingCapacity(Math.min(ticketRemaining, eventRemaining));
        return ticket;
    }
}
