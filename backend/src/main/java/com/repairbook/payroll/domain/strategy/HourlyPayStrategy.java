package com.repairbook.payroll.domain.strategy;

import com.repairbook.employee.domain.PayType;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * Lương giờ (HOURLY):
 * - BASE = đơn_giá_giờ * (regular_minutes / 60)
 * - Đơn giá giờ OT = đơn_giá_giờ
 */
@Component
public class HourlyPayStrategy implements PayStrategy {

    private static final MathContext MC = MathContext.DECIMAL128;
    private static final BigDecimal SIXTY = BigDecimal.valueOf(60);

    @Override
    public PayType supports() {
        return PayType.HOURLY;
    }

    @Override
    public PayResult calculate(PayInput input) {
        BigDecimal regularHours = BigDecimal.valueOf(input.regularMinutes()).divide(SIXTY, MC);
        BigDecimal hourlyRate = BigDecimal.valueOf(input.rateAmount());

        long baseAmount = hourlyRate.multiply(regularHours, MC).setScale(0, RoundingMode.HALF_UP).longValueExact();

        List<OvertimeLineCalc> otLines = new ArrayList<>();
        long totalOt = 0L;
        for (OvertimeSlice slice : input.paidOvertimeSlices()) {
            if (slice.minutes() <= 0) continue;
            BigDecimal hours = BigDecimal.valueOf(slice.minutes()).divide(SIXTY, MC);
            long lineAmount = hourlyRate.multiply(hours, MC)
                    .multiply(slice.multiplier(), MC)
                    .setScale(0, RoundingMode.HALF_UP)
                    .longValueExact();
            otLines.add(new OvertimeLineCalc(slice.minutes(), slice.multiplier(), input.rateAmount(), lineAmount));
            totalOt += lineAmount;
        }

        return new PayResult(
                baseAmount,
                regularHours.setScale(3, RoundingMode.HALF_UP),
                input.rateAmount(),
                0L,
                BigDecimal.ZERO,
                0L,
                otLines,
                totalOt
        );
    }
}
