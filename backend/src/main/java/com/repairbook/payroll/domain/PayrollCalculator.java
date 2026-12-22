package com.repairbook.payroll.domain;

import com.repairbook.employee.domain.PayType;
import com.repairbook.payroll.domain.strategy.PayStrategy;
import com.repairbook.payroll.domain.strategy.PayStrategyRegistry;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * Tách riêng logic dựng phiếu lương và tổng hợp các dòng khỏi PayrollService (SOLID - Single Responsibility).
 */
@Component
public class PayrollCalculator {

    private final PayStrategyRegistry strategyRegistry;

    public PayrollCalculator(PayStrategyRegistry strategyRegistry) {
        this.strategyRegistry = strategyRegistry;
    }

    public record AdjustmentInput(Long id, AdjustmentType type, long amount, String reason) {
    }

    public record ReimbursementInput(Long id, String code, String description, long amount) {
    }

    public record CalculationRequest(
            PayType payType,
            long rateAmount,
            BigDecimal standardWorkdays,
            BigDecimal standardHoursPerDay,
            BigDecimal extraDayMultiplier,
            int regularMinutes,
            List<PayStrategy.OvertimeSlice> paidOvertimeSlices,
            List<AdjustmentInput> adjustments,
            List<ReimbursementInput> reimbursements
    ) {
    }

    public record ComputedLine(
            PayslipLineType lineType,
            String description,
            BigDecimal quantity,
            Long unitAmount,
            long amount,
            String refType,
            Long refId
    ) {
    }

    public record ComputedPayslip(
            PayType payType,
            long rateAmount,
            BigDecimal standardWorkdays,
            int regularMinutes,
            int paidOvertimeMinutes,
            long grossAmount,
            long deductionAmount,
            long netAmount,
            List<ComputedLine> lines
    ) {
    }

    public ComputedPayslip compute(CalculationRequest req) {
        PayStrategy strategy = strategyRegistry.of(req.payType());
        PayStrategy.PayResult payResult = strategy.calculate(new PayStrategy.PayInput(
                req.rateAmount(),
                req.regularMinutes(),
                req.paidOvertimeSlices(),
                req.standardWorkdays(),
                req.standardHoursPerDay(),
                req.extraDayMultiplier()
        ));

        List<ComputedLine> lines = new ArrayList<>();

        // 1. BASE
        String baseDesc = switch (req.payType()) {
            case MONTHLY -> "Lương cơ bản theo công (công chuẩn " + req.standardWorkdays().stripTrailingZeros().toPlainString() + ")";
            case DAILY -> "Lương theo ngày công";
            case HOURLY -> "Lương theo giờ làm";
        };
        lines.add(new ComputedLine(
                PayslipLineType.BASE,
                baseDesc,
                payResult.baseQuantity(),
                payResult.baseUnitAmount(),
                payResult.baseAmount(),
                null,
                null
        ));

        // 2. EXTRA_DAYS (chỉ MONTHLY khi vượt công chuẩn)
        if (payResult.extraDaysAmount() > 0) {
            lines.add(new ComputedLine(
                    PayslipLineType.EXTRA_DAYS,
                    "Công vượt công chuẩn (×" + req.extraDayMultiplier().stripTrailingZeros().toPlainString() + ")",
                    payResult.extraDaysQuantity(),
                    payResult.extraDaysUnitAmount(),
                    payResult.extraDaysAmount(),
                    null,
                    null
            ));
        }

        // 3. OVERTIME (đã quyết định PAID)
        int totalPaidOtMinutes = 0;
        for (PayStrategy.OvertimeLineCalc ot : payResult.overtimeLines()) {
            totalPaidOtMinutes += ot.minutes();
            BigDecimal hours = BigDecimal.valueOf(ot.minutes())
                    .divide(BigDecimal.valueOf(60), 3, RoundingMode.HALF_UP);
            lines.add(new ComputedLine(
                    PayslipLineType.OVERTIME,
                    "Làm thêm giờ (hệ số ×" + ot.multiplier().stripTrailingZeros().toPlainString() + ")",
                    hours,
                    ot.unitHourlyAmount(),
                    ot.amount(),
                    null,
                    null
            ));
        }

        // 4. REIMBURSEMENT (hoàn ứng đã duyệt)
        if (req.reimbursements() != null) {
            for (ReimbursementInput r : req.reimbursements()) {
                lines.add(new ComputedLine(
                        PayslipLineType.REIMBURSEMENT,
                        "Hoàn ứng " + r.code() + ": " + r.description(),
                        BigDecimal.ONE,
                        r.amount(),
                        r.amount(),
                        "EXPENSE_CLAIM",
                        r.id()
                ));
            }
        }

        // 5. ADJUSTMENTS (BONUS +, PENALTY -, ADVANCE -)
        if (req.adjustments() != null) {
            for (AdjustmentInput adj : req.adjustments()) {
                PayslipLineType lineType = switch (adj.type()) {
                    case BONUS -> PayslipLineType.BONUS;
                    case PENALTY -> PayslipLineType.PENALTY;
                    case ADVANCE -> PayslipLineType.ADVANCE;
                };
                long signedAmount = adj.type() == AdjustmentType.BONUS ? adj.amount() : -adj.amount();
                lines.add(new ComputedLine(
                        lineType,
                        adj.reason(),
                        BigDecimal.ONE,
                        adj.amount(),
                        signedAmount,
                        "PAYROLL_ADJUSTMENT",
                        adj.id()
                ));
            }
        }

        long gross = 0L;
        long deduction = 0L;
        for (ComputedLine line : lines) {
            if (line.amount() >= 0) {
                gross += line.amount();
            } else {
                deduction += Math.abs(line.amount());
            }
        }
        long net = gross - deduction;

        return new ComputedPayslip(
                req.payType(),
                req.rateAmount(),
                req.standardWorkdays(),
                req.regularMinutes(),
                totalPaidOtMinutes,
                gross,
                deduction,
                net,
                lines
        );
    }
}
