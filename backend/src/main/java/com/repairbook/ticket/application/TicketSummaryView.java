package com.repairbook.ticket.application;

import com.repairbook.ticket.domain.TicketStatus;

import java.time.Instant;
import java.time.LocalDate;

public record TicketSummaryView(
        Long id,
        String code,
        Long customerId,
        String customerName,
        String customerPhone,
        String deviceType,
        String deviceBrand,
        String deviceModel,
        TicketStatus status,
        Instant scheduledAt,
        Instant completedAt,
        long totalAmount,
        long paidAmount,
        long debtAmount,
        LocalDate warrantyUntil,
        Instant createdAt
) {
}
