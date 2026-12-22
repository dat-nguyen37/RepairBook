package com.repairbook.employee.api.dto;

import com.repairbook.employee.domain.EmployeeStatus;
import com.repairbook.employee.domain.EmploymentType;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record UpdateEmployeeRequest(
        @Size(min = 1, max = 150, message = "Họ tên phải từ 1 đến 150 ký tự")
        String fullName,

        @Size(max = 30, message = "Số điện thoại tối đa 30 ký tự")
        String phone,

        @Size(max = 100, message = "Chức danh tối đa 100 ký tự")
        String position,

        EmploymentType employmentType,
        EmployeeStatus status,
        LocalDate hiredOn,
        LocalDate leftOn,

        @Size(max = 1000, message = "Ghi chú tối đa 1000 ký tự")
        String note
) {
}

