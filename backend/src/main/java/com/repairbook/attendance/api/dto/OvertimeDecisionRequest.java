package com.repairbook.attendance.api.dto;

import com.repairbook.attendance.domain.OvertimeDecision;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record OvertimeDecisionRequest(
        @NotNull(message = "Thiếu quyết định giờ làm thêm")
        OvertimeDecision decision,

        @DecimalMin(value = "0.10", message = "Hệ số làm thêm phải lớn hơn 0")
        BigDecimal multiplier,

        @Size(max = 500, message = "Ghi chú tối đa 500 ký tự")
        String note
) {
    public record ApproveAttendanceRequest(
            @Size(max = 500, message = "Ghi chú tối đa 500 ký tự")
            String note
    ) {}

    public record RejectAttendanceRequest(
            @NotBlank(message = "Từ chối bắt buộc phải nhập lý do")
            @Size(max = 500, message = "Lý do tối đa 500 ký tự")
            String reason
    ) {}
}
