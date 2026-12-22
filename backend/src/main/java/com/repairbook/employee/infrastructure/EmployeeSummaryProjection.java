package com.repairbook.employee.infrastructure;

import com.repairbook.employee.domain.EmployeeStatus;
import com.repairbook.employee.domain.EmploymentType;

import java.time.Instant;
import java.time.LocalDate;

public interface EmployeeSummaryProjection {
    Long getId();
    String getCode();
    String getFullName();
    String getPhone();
    String getPosition();
    EmploymentType getEmploymentType();
    EmployeeStatus getStatus();
    LocalDate getHiredOn();
    Instant getCreatedAt();
}

