package com.repairbook.attendance.infrastructure;

import com.repairbook.attendance.domain.OvertimeDecision;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public interface OvertimeSummaryProjection {
    Long getId();
    Long getAttendanceId();
    Long getEmployeeId();
    String getEmployeeCode();
    String getEmployeeName();
    LocalDate getWorkDate();
    int getMinutes();
    OvertimeDecision getDecision();
    BigDecimal getMultiplier();
    Instant getDecidedAt();
    String getNote();
}

