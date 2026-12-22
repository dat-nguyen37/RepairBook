package com.repairbook.payroll.domain.strategy;

import com.repairbook.employee.domain.PayType;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * Lương ngày (DAILY - kiểu chính của nhân viên thời vụ):
 * - BASE = đơn_giá_ngày * công_thực_tế (không dùng công chuẩn, không có EXTRA_DAYS)
 * - Đơn giá giờ OT = đơn_giá_ngày / standardHoursPerDay
 */
@Component
public class DailyPayStrategy implements PayStrategy {

    private static final MathContext MC = MathContext.DECIMAL128;
    private static final BigDecimal SIXTY = BigDecimal.valueOf(60);

    @Override
    public PayType supports() {
        return PayType.DAILY;
    }

    @Override
    public PayResult calculate(PayInput input) {
        BigDecimal minutesPerDay = input.standardHoursPerDay().multiply(SIXTY, MC);
        BigDecimal actualDays = BigDecimal.valueOf(input.regularMinutes()).divide(minutesPerDay, MC);
        BigDecimal dailyRate = BigDecimal.valueOf(input.rateAmount());
        BigDecimal hourlyRate = dailyRate.divide(input.standardHoursPerDay(), MC);

        long baseAmount = dailyRate.multiply(actualDays, MC).setScale(0, RoundingMode.HALF_UP).longValueExact();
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
                actualDays.setScale(3, RoundingMode.HALF_UP),
                input.rateAmount(),
                0L,
                BigDecimal.ZERO,
                0L,
                otLines,
                totalOt
        );
    }
}
