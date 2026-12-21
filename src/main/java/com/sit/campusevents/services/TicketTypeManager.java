package com.sit.campusevents.services;

import com.sit.campusevents.dao.EventDAO;
import com.sit.campusevents.dao.TicketTypeDAO;
import com.sit.campusevents.models.Event;
import com.sit.campusevents.models.TicketType;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.List;

public class TicketTypeManager {

    private final TicketTypeDAO ticketTypeDAO = new TicketTypeDAO();
    private final EventDAO eventDAO = new EventDAO();

    public TicketType createTicketType(TicketType ticketType) throws SQLException {
        SessionManager.requireOrganizer();
        validateTicketType(ticketType, false);
        try {
            return ticketTypeDAO.createTicketType(ticketType);
        } catch (SQLException ex) {
            if ("23000".equals(ex.getSQLState())) {
                throw new IllegalArgumentException("A ticket type with this name already exists for this event.");
            }
            throw ex;
        }
    }

    public TicketType updateTicketType(TicketType ticketType) throws SQLException {
        SessionManager.requireOrganizer();
        validateTicketType(ticketType, true);
        try {
            return ticketTypeDAO.updateTicketType(ticketType);
        } catch (SQLException ex) {
            if ("23000".equals(ex.getSQLState())) {
                throw new IllegalArgumentException("A ticket type with this name already exists for this event.");
            }
            throw ex;
        }
    }

    public List<TicketType> getTicketTypesForEvent(long eventId) throws SQLException {
        if (eventId <= 0) {
            throw new IllegalArgumentException("Invalid event ID.");
        }
        return ticketTypeDAO.getTicketTypesByEvent(eventId);
    }

    public TicketType getTicketTypeById(long ticketTypeId) throws SQLException {
        if (ticketTypeId <= 0) {
            throw new IllegalArgumentException("Invalid ticket type ID.");
        }
        return ticketTypeDAO.getTicketTypeById(ticketTypeId);
    }

    private void validateTicketType(TicketType ticketType, boolean requireId) throws SQLException {
        if (ticketType == null) {
            throw new IllegalArgumentException("Ticket information is required.");
        }
        if (requireId && ticketType.getTicketTypeId() <= 0) {
            throw new IllegalArgumentException("Invalid ticket type ID.");
        }
        if (ticketType.getEventId() <= 0) {
            throw new IllegalArgumentException("Valid event ID is required.");
        }
        Event event = eventDAO.getEventById(ticketType.getEventId());
        if (event == null) {
            throw new IllegalArgumentException("Event not found.");
        }
        if (ticketType.getTicketName() == null || ticketType.getTicketName().isBlank()) {
            throw new IllegalArgumentException("Ticket name is required.");
        }
        String cleanName = ticketType.getTicketName().trim();
        if (cleanName.length() > 50) {
            throw new IllegalArgumentException("Ticket name cannot exceed 50 characters.");
        }
        ticketType.setTicketName(cleanName);

        if (ticketType.getDescription() != null) {
            String desc = ticketType.getDescription().trim();
            if (desc.length() > 255) {
                throw new IllegalArgumentException("Ticket description cannot exceed 255 characters.");
            }
            ticketType.setDescription(desc);
        }

        if (ticketType.getPrice() == null || ticketType.getPrice().compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Ticket price must be 0 or greater.");
        }
        if (ticketType.getTicketCapacity() < 1) {
            throw new IllegalArgumentException("Ticket capacity must be at least 1.");
        }
    }
}
