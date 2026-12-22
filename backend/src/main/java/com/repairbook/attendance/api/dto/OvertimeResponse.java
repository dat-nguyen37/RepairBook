package com.repairbook.attendance.api.dto;

import com.repairbook.attendance.domain.OvertimeDecision;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public record OvertimeResponse(
        Long id,
        Long attendanceId,
        Long employeeId,
        String employeeCode,
        String employeeName,
        LocalDate workDate,
        int minutes,
        OvertimeDecision decision,
        BigDecimal multiplier,
        Instant decidedAt,
        String note
) {
}
