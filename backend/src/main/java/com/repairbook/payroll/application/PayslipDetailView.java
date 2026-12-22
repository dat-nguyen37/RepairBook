package com.repairbook.payroll.application;

import com.repairbook.employee.domain.PayType;
import com.repairbook.payroll.domain.PayslipLineType;

import java.math.BigDecimal;
import java.util.List;

public record PayslipDetailView(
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
        List<LineView> lines
) {
    public record LineView(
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
}
