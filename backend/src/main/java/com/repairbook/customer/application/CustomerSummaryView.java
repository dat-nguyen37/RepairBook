package com.repairbook.customer.application;

import com.repairbook.customer.domain.CustomerStatus;

import java.time.Instant;

public record CustomerSummaryView(
        Long id,
        String name,
        String phone,
        String address,
        String note,
        CustomerStatus status,
        long ticketCount,
        long totalPaid,
        long totalDebt,
        Instant createdAt,
        Instant updatedAt
) {
}
