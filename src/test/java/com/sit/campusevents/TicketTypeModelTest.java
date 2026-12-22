package com.sit.campusevents;

import com.sit.campusevents.models.TicketType;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TicketTypeModelTest {

    @Test
    void handlesNullPriceAndAvailabilityChecks() {
        TicketType ticket = new TicketType(1L, "VIP", "Front row", null, 25);
        assertEquals(BigDecimal.ZERO, ticket.getPrice());
        assertFalse(ticket.hasAvailableSeats());

        ticket.setRemainingCapacity(5);
        assertTrue(ticket.hasAvailableSeats());
        assertTrue(ticket.toString().contains("VIP"));
        assertTrue(ticket.toString().contains("5 left"));
    }
}
