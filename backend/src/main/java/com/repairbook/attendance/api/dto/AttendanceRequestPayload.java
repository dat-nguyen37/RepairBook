package com.repairbook.attendance.api.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.time.LocalDate;

public record AttendanceRequestPayload(
        @NotNull(message = "Thiếu ngày công")
        LocalDate workDate,

        @NotNull(message = "Thiếu giờ vào ca")
        Instant checkInAt,

        @NotNull(message = "Thiếu giờ ra ca")
        Instant checkOutAt,

        @Min(value = 0, message = "Phút nghỉ không được âm")
        Integer breakMinutes,

        @NotBlank(message = "Vui lòng nhập lý do bổ sung công")
        @Size(max = 500, message = "Lý do tối đa 500 ký tự")
        String reason
) {
}
