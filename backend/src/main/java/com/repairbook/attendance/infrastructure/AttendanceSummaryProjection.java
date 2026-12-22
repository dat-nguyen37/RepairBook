package com.repairbook.attendance.infrastructure;

import com.repairbook.attendance.domain.AttendanceSource;
import com.repairbook.attendance.domain.AttendanceStatus;
import com.repairbook.attendance.domain.DayType;

import java.time.Instant;
import java.time.LocalDate;

public interface AttendanceSummaryProjection {
    Long getId();
    Long getEmployeeId();
    String getEmployeeCode();
    String getEmployeeName();
    LocalDate getWorkDate();
    DayType getDayType();
    Instant getCheckInAt();
    Instant getCheckOutAt();
    int getBreakMinutes();
    int getWorkedMinutes();
    int getRegularMinutes();
    int getOvertimeMinutes();
    AttendanceSource getSource();
    AttendanceStatus getStatus();
    String getRequestReason();
    String getNote();
    long getVersion();
}

