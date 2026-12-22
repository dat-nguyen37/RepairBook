package com.repairbook.employee.api.dto;

import com.repairbook.employee.domain.EmployeeStatus;
import com.repairbook.employee.domain.EmploymentType;

import java.time.Instant;
import java.time.LocalDate;

public record EmployeeDetailResponse(
        Long id,
        String code,
        String fullName,
        String phone,
        String position,
        EmploymentType employmentType,
        EmployeeStatus status,
        LocalDate hiredOn,
        LocalDate leftOn,
        String note,
        Instant createdAt,
        Instant updatedAt
) {
}

