package com.repairbook.payroll.domain.strategy;

import com.repairbook.employee.domain.PayType;

import java.math.BigDecimal;
import java.util.List;

/**
 * Chiến lược tính lương cơ bản, công vượt (nếu có) và đơn giá giờ làm thêm (SOLID: Open/Closed & Liskov).
 * Thuần hàm, không phụ thuộc DB hay Spring Web.
 */
public interface PayStrategy {

    PayType supports();

    PayResult calculate(PayInput input);

    record OvertimeSlice(int minutes, BigDecimal multiplier) {
    }

    record PayInput(
            long rateAmount,
            int regularMinutes,
            List<OvertimeSlice> paidOvertimeSlices,
            BigDecimal standardWorkdays,
            BigDecimal standardHoursPerDay,
            BigDecimal extraDayMultiplier
    ) {
        public PayInput {
            if (rateAmount < 0) {
                throw new IllegalArgumentException("Mức lương không được âm");
            }
            if (regularMinutes < 0) {
                throw new IllegalArgumentException("Phút công không được âm");
            }
            if (standardWorkdays == null || standardWorkdays.compareTo(BigDecimal.ZERO) <= 0) {
                throw new IllegalArgumentException("Công chuẩn phải lớn hơn 0");
            }
            if (standardHoursPerDay == null || standardHoursPerDay.compareTo(BigDecimal.ZERO) <= 0) {
                throw new IllegalArgumentException("Giờ chuẩn mỗi ngày phải lớn hơn 0");
            }
            if (extraDayMultiplier == null || extraDayMultiplier.compareTo(BigDecimal.ZERO) <= 0) {
                throw new IllegalArgumentException("Hệ số công vượt phải lớn hơn 0");
            }
            paidOvertimeSlices = paidOvertimeSlices == null ? List.of() : List.copyOf(paidOvertimeSlices);
        }
    }

    record OvertimeLineCalc(int minutes, BigDecimal multiplier, long unitHourlyAmount, long amount) {
    }

    record PayResult(
            long baseAmount,
            BigDecimal baseQuantity,
            long baseUnitAmount,
            long extraDaysAmount,
            BigDecimal extraDaysQuantity,
            long extraDaysUnitAmount,
            List<OvertimeLineCalc> overtimeLines,
            long totalOvertimeAmount
    ) {
    }
}
