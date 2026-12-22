package com.repairbook.employee.application;

import com.repairbook.employee.domain.EmployeeStatus;
import com.repairbook.employee.domain.EmploymentType;

import java.time.Instant;
import java.time.LocalDate;

public record EmployeeSummaryView(
        Long id,
        String code,
        String fullName,
        String phone,
        String position,
        EmploymentType employmentType,
        EmployeeStatus status,
        LocalDate hiredOn,
        Instant createdAt
) {
}

