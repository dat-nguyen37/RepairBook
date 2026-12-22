package com.repairbook.ticket.infrastructure;

import com.repairbook.ticket.domain.TicketStatus;

import java.time.Instant;
import java.time.LocalDate;

public interface TicketSummaryProjection {
    Long getId();
    String getCode();
    Long getCustomerId();
    String getCustomerName();
    String getCustomerPhone();
    String getDeviceType();
    String getDeviceBrand();
    String getDeviceModel();
    TicketStatus getStatus();
    Instant getScheduledAt();
    Instant getCompletedAt();
    long getTotalAmount();
    long getPaidAmount();
    LocalDate getWarrantyUntil();
    Instant getCreatedAt();
}
