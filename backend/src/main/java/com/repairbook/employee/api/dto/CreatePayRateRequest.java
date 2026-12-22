package com.repairbook.employee.api.dto;

import com.repairbook.employee.domain.PayType;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

public record CreatePayRateRequest(
        @NotNull(message = "Kiểu trả lương không được để trống")
        PayType payType,

        @NotNull(message = "Mức lương không được để trống")
        @Min(value = 1, message = "Mức lương phải lớn hơn 0 đồng")
        Long amount,

        @NotNull(message = "Ngày bắt đầu hiệu lực không được để trống")
        LocalDate effectiveFrom,

        LocalDate effectiveTo
) {
}

