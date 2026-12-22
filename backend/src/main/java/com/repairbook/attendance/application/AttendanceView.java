package com.repairbook.attendance.application;

import com.repairbook.attendance.domain.AttendanceSource;
import com.repairbook.attendance.domain.AttendanceStatus;
import com.repairbook.attendance.domain.DayType;

import java.time.Instant;
import java.time.LocalDate;

public record AttendanceView(
        Long id,
        Long employeeId,
        String employeeCode,
        String employeeName,
        LocalDate workDate,
        DayType dayType,
        Instant checkInAt,
        Instant checkOutAt,
        int breakMinutes,
        int workedMinutes,
        int regularMinutes,
        int overtimeMinutes,
        AttendanceSource source,
        AttendanceStatus status,
        String requestReason,
        String note,
        long version
) {
}

