package com.repairbook.attendance.application;

import com.repairbook.attendance.domain.OvertimeDecision;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public record OvertimeView(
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

