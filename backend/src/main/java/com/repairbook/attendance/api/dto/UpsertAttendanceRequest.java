package com.repairbook.attendance.api.dto;

import com.repairbook.attendance.domain.DayType;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record UpsertAttendanceRequest(
        @NotNull(message = "Thiếu loại ngày công")
        DayType dayType,

        Instant checkInAt,
        Instant checkOutAt,

        @Min(value = 0, message = "Phút nghỉ không được âm")
        Integer breakMinutes,

        @Size(max = 500, message = "Lý do tối đa 500 ký tự")
        String reason,

        @Size(max = 500, message = "Ghi chú tối đa 500 ký tự")
        String note,

        Long version
) {
    public record BulkAttendanceRequest(
            @NotNull(message = "Thiếu ngày công")
            LocalDate workDate,

            @NotEmpty(message = "Vui lòng chọn ít nhất một nhân viên")
            List<@NotNull Long> employeeIds,

            @NotNull(message = "Thiếu loại ngày công")
            DayType dayType,

            Instant checkInAt,
            Instant checkOutAt,

            @Min(value = 0, message = "Phút nghỉ không được âm")
            Integer breakMinutes,

            @Size(max = 500, message = "Ghi chú tối đa 500 ký tự")
            String note
    ) {}
}
