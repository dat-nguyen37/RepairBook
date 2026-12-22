package com.repairbook.payroll.api.dto;

import com.repairbook.employee.domain.PayType;
import com.repairbook.payroll.domain.AdjustmentType;
import com.repairbook.payroll.domain.PayrollPeriodStatus;
import com.repairbook.payroll.domain.PayslipLineType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class PayrollDtos {

    private PayrollDtos() {
    }

    public record CreatePeriodRequest(
            @Min(2020) @Max(2100) int year,
            @Min(1) @Max(12) int month,
            @DecimalMin(value = "1.0", message = "Công chuẩn phải lớn hơn 0") BigDecimal standardWorkdays,
            @DecimalMin(value = "1.0") BigDecimal standardHours,
            @DecimalMin(value = "0.1") BigDecimal extraDayMultiplier
    ) {
    }

    public record UpdateWorkdaysRequest(
            @NotNull(message = "Thiếu số công chuẩn")
            @DecimalMin(value = "1.0", message = "Công chuẩn phải lớn hơn 0")
            BigDecimal standardWorkdays
    ) {
    }

    public record OverrideWorkdaysRequest(
            @DecimalMin(value = "1.0", message = "Công chuẩn ghi đè phải lớn hơn 0")
            BigDecimal standardWorkdaysOverride
    ) {
    }

    public record CreateAdjustmentRequest(
            @NotNull(message = "Thiếu nhân viên") Long employeeId,
            @NotNull(message = "Thiếu loại điều chỉnh") AdjustmentType type,
            @Min(value = 1, message = "Số tiền phải lớn hơn 0") long amount,
            @NotBlank(message = "Vui lòng nhập lý do") @Size(max = 500) String reason
    ) {
    }

    public record UnlockPeriodRequest(
            @NotBlank(message = "Mở khóa kỳ lương bắt buộc phải nhập lý do")
            @Size(max = 500)
            String reason
    ) {
    }

    public record PeriodResponse(
            Long id,
            int year,
            int month,
            PayrollPeriodStatus status,
            BigDecimal standardWorkdays,
            BigDecimal standardHours,
            BigDecimal extraDayMultiplier,
            Instant lockedAt,
            Instant paidAt,
            Instant createdAt
    ) {
    }

    public record AdjustmentResponse(
            Long id,
            Long periodId,
            Long employeeId,
            AdjustmentType type,
            long amount,
            String reason,
            Instant createdAt
    ) {
    }

    public record PayslipLineResponse(
            Long id,
            PayslipLineType lineType,
            String description,
            BigDecimal quantity,
            Long unitAmount,
            long amount,
            String refType,
            Long refId
    ) {
    }

    public record PayslipResponse(
            Long id,
            Long periodId,
            int year,
            int month,
            Long employeeId,
            String employeeCode,
            String employeeName,
            PayType payType,
            long rateAmount,
            BigDecimal standardWorkdays,
            BigDecimal standardWorkdaysOverride,
            int regularMinutes,
            int paidOvertimeMinutes,
            long grossAmount,
            long deductionAmount,
            long netAmount,
            String status,
            List<PayslipLineResponse> lines
    ) {
    }

    public record PayrollPreviewResponse(
            PeriodResponse period,
            long pendingOvertimeCount,
            long totalGross,
            long totalDeduction,
            long totalNet,
            List<PayslipResponse> payslips
    ) {
    }
}
