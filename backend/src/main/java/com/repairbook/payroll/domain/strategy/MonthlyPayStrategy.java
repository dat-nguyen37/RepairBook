package com.repairbook.payroll.domain.strategy;

import com.repairbook.employee.domain.PayType;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * Lương tháng (MONTHLY):
 * - BASE = lương_tháng / công_chuẩn * min(công_thực_tế, công_chuẩn)
 * - EXTRA_DAYS = lương_tháng / công_chuẩn * max(công_thực_tế - công_chuẩn, 0) * hệ_số (không đặt trần)
 * - Đơn giá giờ OT = lương_tháng / công_chuẩn / standardHoursPerDay
 */
@Component
public class MonthlyPayStrategy implements PayStrategy {

    private static final MathContext MC = MathContext.DECIMAL128;
    private static final BigDecimal SIXTY = BigDecimal.valueOf(60);

    @Override
    public PayType supports() {
        return PayType.MONTHLY;
    }

    @Override
    public PayResult calculate(PayInput input) {
        BigDecimal minutesPerDay = input.standardHoursPerDay().multiply(SIXTY, MC);
        BigDecimal actualDays = BigDecimal.valueOf(input.regularMinutes()).divide(minutesPerDay, MC);
        BigDecimal rate = BigDecimal.valueOf(input.rateAmount());
        BigDecimal dailyRate = rate.divide(input.standardWorkdays(), MC);
        BigDecimal hourlyRate = dailyRate.divide(input.standardHoursPerDay(), MC);

        BigDecimal baseDays = actualDays.min(input.standardWorkdays());
        long baseAmount = dailyRate.multiply(baseDays, MC).setScale(0, RoundingMode.HALF_UP).longValueExact();

        BigDecimal extraDays = actualDays.subtract(input.standardWorkdays()).max(BigDecimal.ZERO);
        long extraDaysAmount = extraDays.compareTo(BigDecimal.ZERO) > 0
                ? dailyRate.multiply(extraDays, MC)
                        .multiply(input.extraDayMultiplier(), MC)
                        .setScale(0, RoundingMode.HALF_UP)
                        .longValueExact()
                : 0L;

        long roundedDailyUnit = dailyRate.setScale(0, RoundingMode.HALF_UP).longValueExact();
        long roundedHourlyUnit = hourlyRate.setScale(0, RoundingMode.HALF_UP).longValueExact();

        List<OvertimeLineCalc> otLines = new ArrayList<>();
        long totalOt = 0L;
        for (OvertimeSlice slice : input.paidOvertimeSlices()) {
            if (slice.minutes() <= 0) continue;
            BigDecimal hours = BigDecimal.valueOf(slice.minutes()).divide(SIXTY, MC);
            long lineAmount = hourlyRate.multiply(hours, MC)
                    .multiply(slice.multiplier(), MC)
                    .setScale(0, RoundingMode.HALF_UP)
                    .longValueExact();
            otLines.add(new OvertimeLineCalc(slice.minutes(), slice.multiplier(), roundedHourlyUnit, lineAmount));
            totalOt += lineAmount;
        }

        return new PayResult(
                baseAmount,
                baseDays.setScale(3, RoundingMode.HALF_UP),
                roundedDailyUnit,
                extraDaysAmount,
                extraDays.setScale(3, RoundingMode.HALF_UP),
                roundedDailyUnit,
                otLines,
                totalOt
        );
    }
}
