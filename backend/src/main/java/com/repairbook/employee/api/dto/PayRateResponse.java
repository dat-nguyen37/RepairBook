package com.repairbook.employee.api.dto;

import com.repairbook.employee.domain.PayType;

import java.time.Instant;
import java.time.LocalDate;

public record PayRateResponse(
        Long id,
        Long employeeId,
        PayType payType,
        long amount,
        LocalDate effectiveFrom,
        LocalDate effectiveTo,
        Instant createdAt
) {
}

