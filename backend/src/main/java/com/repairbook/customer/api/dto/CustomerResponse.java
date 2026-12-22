package com.repairbook.customer.api.dto;

import com.repairbook.customer.domain.CustomerStatus;

import java.time.Instant;

public record CustomerResponse(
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
