package com.repairbook.attendance.api.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

public record CheckInRequest(
        @Size(max = 500, message = "Ghi chú tối đa 500 ký tự")
        String note
) {
    public record CheckOutRequest(
            @Min(value = 0, message = "Phút nghỉ không được âm")
            Integer breakMinutes
    ) {}
}
