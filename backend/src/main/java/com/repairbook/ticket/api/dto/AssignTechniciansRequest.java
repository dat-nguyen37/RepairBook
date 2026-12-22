package com.repairbook.ticket.api.dto;

import com.repairbook.ticket.domain.AssignmentRole;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.List;

public record AssignTechniciansRequest(
        @NotEmpty(message = "Cần gán ít nhất một thợ")
        List<@Valid TechnicianAssignmentItem> assignments
) {
    public record TechnicianAssignmentItem(
            @NotNull(message = "Thiếu mã nhân viên")
            Long employeeId,

            @NotNull(message = "Thiếu vai trò phân công")
            AssignmentRole role,

            @DecimalMin(value = "0.00", message = "Tỷ lệ hoa hồng không được âm")
            @DecimalMax(value = "100.00", message = "Tỷ lệ hoa hồng tối đa 100%")
            BigDecimal commissionShare
    ) {}
}
