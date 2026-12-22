package com.sit.campusevents.models;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class TicketType {

    private long ticketTypeId;
    private long eventId;
    private String ticketName;
    private String description;
    private BigDecimal price = BigDecimal.ZERO;
    private int ticketCapacity;
    private LocalDateTime createdAt;

    // Transient availability fields populated by queries
    private int confirmedCount;
    private int remainingCapacity;

    public TicketType() {
    }

    public TicketType(
            long eventId,
            String ticketName,
            String description,
            BigDecimal price,
            int ticketCapacity
    ) {
        this.eventId = eventId;
        this.ticketName = ticketName;
        this.description = description;
        this.price = price != null ? price : BigDecimal.ZERO;
        this.ticketCapacity = ticketCapacity;
    }

    public TicketType(
            long ticketTypeId,
            long eventId,
            String ticketName,
            String description,
            BigDecimal price,
            int ticketCapacity,
            LocalDateTime createdAt
    ) {
        this(eventId, ticketName, description, price, ticketCapacity);
        this.ticketTypeId = ticketTypeId;
        this.createdAt = createdAt;
    }

    public long getTicketTypeId() {
        return ticketTypeId;
    }

    public void setTicketTypeId(long ticketTypeId) {
        this.ticketTypeId = ticketTypeId;
    }

    public long getEventId() {
        return eventId;
    }

    public void setEventId(long eventId) {
        this.eventId = eventId;
    }

    public String getTicketName() {
        return ticketName;
    }

    public void setTicketName(String ticketName) {
        this.ticketName = ticketName;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public void setPrice(BigDecimal price) {
        this.price = price != null ? price : BigDecimal.ZERO;
    }

    public int getTicketCapacity() {
        return ticketCapacity;
    }

    public void setTicketCapacity(int ticketCapacity) {
        this.ticketCapacity = ticketCapacity;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public int getConfirmedCount() {
        return confirmedCount;
    }

    public void setConfirmedCount(int confirmedCount) {
        this.confirmedCount = confirmedCount;
    }

    public int getRemainingCapacity() {
        return remainingCapacity;
    }

    public void setRemainingCapacity(int remainingCapacity) {
        this.remainingCapacity = remainingCapacity;
    }

    public boolean hasAvailableSeats() {
        return remainingCapacity > 0;
    }

    @Override
    public String toString() {
        BigDecimal displayPrice = price != null ? price : BigDecimal.ZERO;
        return ticketName + " (" + displayPrice.toPlainString() + " ETB, " + remainingCapacity + " left)";
    }
}
