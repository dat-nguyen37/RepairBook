package com.repairbook.employee.api.dto;

import com.repairbook.employee.domain.EmploymentType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record CreateEmployeeRequest(
        @NotBlank(message = "Mã nhân viên không được để trống")
        @Size(max = 32, message = "Mã nhân viên tối đa 32 ký tự")
        String code,

        @NotBlank(message = "Họ tên không được để trống")
        @Size(max = 150, message = "Họ tên tối đa 150 ký tự")
        String fullName,

        @Size(max = 30, message = "Số điện thoại tối đa 30 ký tự")
        String phone,

        @Size(max = 100, message = "Chức danh tối đa 100 ký tự")
        String position,

        @NotNull(message = "Loại hợp đồng không được để trống")
        EmploymentType employmentType,

        LocalDate hiredOn,

        @Size(max = 1000, message = "Ghi chú tối đa 1000 ký tự")
        String note
) {
}

