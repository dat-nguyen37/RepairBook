package com.repairbook.payroll.domain;

import com.repairbook.employee.domain.PayType;
import com.repairbook.payroll.domain.strategy.DailyPayStrategy;
import com.repairbook.payroll.domain.strategy.HourlyPayStrategy;
import com.repairbook.payroll.domain.strategy.MonthlyPayStrategy;
import com.repairbook.payroll.domain.strategy.PayStrategy;
import com.repairbook.payroll.domain.strategy.PayStrategyRegistry;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Kiểm thử toàn bộ ví dụ trong docs/01 mục 3.8 và hợp đồng chung (Liskov) cho cả 3 PayStrategy.
 */
class PayStrategyTest {

    private final MonthlyPayStrategy monthly = new MonthlyPayStrategy();
    private final DailyPayStrategy daily = new DailyPayStrategy();
    private final HourlyPayStrategy hourly = new HourlyPayStrategy();
    private final PayrollCalculator calculator = new PayrollCalculator(
            new PayStrategyRegistry(List.of(monthly, daily, hourly))
    );

    static Stream<PayStrategy> allStrategies() {
        return Stream.of(new MonthlyPayStrategy(), new DailyPayStrategy(), new HourlyPayStrategy());
    }

    @ParameterizedTest
    @MethodSource("allStrategies")
    void contractNonNegativeAndZeroMinutesYieldsZeroBase(PayStrategy strategy) {
        var zero = strategy.calculate(new PayStrategy.PayInput(
                10_000_000L, 0, List.of(), BigDecimal.valueOf(26), BigDecimal.valueOf(8), BigDecimal.ONE
        ));
        assertThat(zero.baseAmount()).isEqualTo(0L);
        assertThat(zero.extraDaysAmount()).isEqualTo(0L);
        assertThat(zero.totalOvertimeAmount()).isEqualTo(0L);

        var positive = strategy.calculate(new PayStrategy.PayInput(
                500_000L, 480,
                List.of(new PayStrategy.OvertimeSlice(60, new BigDecimal("1.5"))),
                BigDecimal.valueOf(26), BigDecimal.valueOf(8), BigDecimal.ONE
        ));
        assertThat(positive.baseAmount()).isGreaterThanOrEqualTo(0L);
        assertThat(positive.totalOvertimeAmount()).isGreaterThanOrEqualTo(0L);
    }

    @Test
    void docExample1_monthly25Point5DaysAnd2HoursOt15() {
        // MONTHLY 10.400.000đ, công chuẩn 26, 25,5 công (12240p) -> 10.200.000đ; OT 2h x 1.5 -> 150.000đ
        var res = calculator.compute(new PayrollCalculator.CalculationRequest(
                PayType.MONTHLY,
                10_400_000L,
                BigDecimal.valueOf(26),
                BigDecimal.valueOf(8),
                BigDecimal.ONE,
                25 * 480 + 240,
                List.of(new PayStrategy.OvertimeSlice(120, new BigDecimal("1.5"))),
                List.of(),
                List.of()
        ));
        assertThat(res.lines()).anySatisfy(l -> {
            assertThat(l.lineType()).isEqualTo(PayslipLineType.BASE);
            assertThat(l.amount()).isEqualTo(10_200_000L);
        });
        assertThat(res.lines()).anySatisfy(l -> {
            assertThat(l.lineType()).isEqualTo(PayslipLineType.OVERTIME);
            assertThat(l.amount()).isEqualTo(150_000L);
        });
        assertThat(res.netAmount()).isEqualTo(10_350_000L);
    }

    @Test
    void docExample2_monthly27DaysExceeds26StandardYieldsExtraDaysLine() {
        // MONTHLY 10.400.000đ, công chuẩn 26, đi làm 27 công -> BASE 10.400.000 + EXTRA_DAYS 400.000 = 10.800.000
        var res = calculator.compute(new PayrollCalculator.CalculationRequest(
                PayType.MONTHLY,
                10_400_000L,
                BigDecimal.valueOf(26),
                BigDecimal.valueOf(8),
                BigDecimal.ONE,
                27 * 480,
                List.of(),
                List.of(),
                List.of()
        ));
        assertThat(res.lines()).anySatisfy(l -> {
            assertThat(l.lineType()).isEqualTo(PayslipLineType.BASE);
            assertThat(l.amount()).isEqualTo(10_400_000L);
        });
        assertThat(res.lines()).anySatisfy(l -> {
            assertThat(l.lineType()).isEqualTo(PayslipLineType.EXTRA_DAYS);
            assertThat(l.amount()).isEqualTo(400_000L);
        });
        assertThat(res.netAmount()).isEqualTo(10_800_000L);
    }

    @Test
    void docExample3_monthly27DaysWith27StandardHasNoExtraDays() {
        // MONTHLY 10.800.000đ, công chuẩn 27, đi làm 27 công -> 10.800.000, không có EXTRA_DAYS
        var res = calculator.compute(new PayrollCalculator.CalculationRequest(
                PayType.MONTHLY,
                10_800_000L,
                BigDecimal.valueOf(27),
                BigDecimal.valueOf(8),
                BigDecimal.ONE,
                27 * 480,
                List.of(),
                List.of(),
                List.of()
        ));
        assertThat(res.lines()).noneMatch(l -> l.lineType() == PayslipLineType.EXTRA_DAYS);
        assertThat(res.netAmount()).isEqualTo(10_800_000L);
    }

    @Test
    void docExample4_daily300kSixHoursYields225k() {
        // DAILY 300.000đ, làm 6 giờ (360p) -> 225.000đ
        var res = calculator.compute(new PayrollCalculator.CalculationRequest(
                PayType.DAILY,
                300_000L,
                BigDecimal.valueOf(26),
                BigDecimal.valueOf(8),
                BigDecimal.ONE,
                360,
                List.of(),
                List.of(),
                List.of()
        ));
        assertThat(res.netAmount()).isEqualTo(225_000L);
    }

    @Test
    void docExample5_daily300kTenHoursWith2hPaidOt15Yields412500() {
        // DAILY 300.000đ, làm 8h regular + 2h OT x 1.5 -> 300.000 + 112.500 = 412.500đ
        var res = calculator.compute(new PayrollCalculator.CalculationRequest(
                PayType.DAILY,
                300_000L,
                BigDecimal.valueOf(26),
                BigDecimal.valueOf(8),
                BigDecimal.ONE,
                480,
                List.of(new PayStrategy.OvertimeSlice(120, new BigDecimal("1.5"))),
                List.of(),
                List.of()
        ));
        assertThat(res.netAmount()).isEqualTo(412_500L);
    }

    @Test
    void docExample6_hourly40kFivePointFiveHoursYields220k() {
        // HOURLY 40.000đ, làm 5,5 giờ (330p) -> 220.000đ
        var res = calculator.compute(new PayrollCalculator.CalculationRequest(
                PayType.HOURLY,
                40_000L,
                BigDecimal.valueOf(26),
                BigDecimal.valueOf(8),
                BigDecimal.ONE,
                330,
                List.of(),
                List.of(),
                List.of()
        ));
        assertThat(res.netAmount()).isEqualTo(220_000L);
    }

    @Test
    void docExample7_unpaidOvertimeNotIncludedAndAdjustmentsReimbursementsSumCorrectly() {
        // Làm 8h regular (OT UNPAID nên không truyền vào paidOvertimeSlices) + hoàn ứng 180k + thưởng 200k - ứng 100k
        var res = calculator.compute(new PayrollCalculator.CalculationRequest(
                PayType.DAILY,
                300_000L,
                BigDecimal.valueOf(26),
                BigDecimal.valueOf(8),
                BigDecimal.ONE,
                480,
                List.of(),
                List.of(
                        new PayrollCalculator.AdjustmentInput(1L, AdjustmentType.BONUS, 200_000L, "Thưởng nóng"),
                        new PayrollCalculator.AdjustmentInput(2L, AdjustmentType.ADVANCE, 100_000L, "Ứng giữa tháng")
                ),
                List.of(new PayrollCalculator.ReimbursementInput(10L, "HU-2026-000001", "Mua ống đồng", 180_000L))
        ));
        assertThat(res.grossAmount()).isEqualTo(680_000L);
        assertThat(res.deductionAmount()).isEqualTo(100_000L);
        assertThat(res.netAmount()).isEqualTo(580_000L);
    }
}
