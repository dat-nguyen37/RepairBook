package com.repairbook.attendance.domain;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AttendanceTimeCalculatorTest {

    @Test
    void sixHoursWorkedYields360RegularAndZeroOvertime() {
        Instant in = Instant.parse("2026-12-10T01:00:00Z"); // 08:00 VN
        Instant out = Instant.parse("2026-12-10T07:00:00Z"); // 14:00 VN (6h)

        var result = AttendanceTimeCalculator.calculate(DayType.WORK, in, out, 0);

        assertThat(result.workedMinutes()).isEqualTo(360);
        assertThat(result.regularMinutes()).isEqualTo(360); // 360/480 = 0.75 công
        assertThat(result.overtimeMinutes()).isEqualTo(0);
    }

    @Test
    void tenHoursWorkedYields480RegularAnd120Overtime() {
        Instant in = Instant.parse("2026-12-10T01:00:00Z");
        Instant out = Instant.parse("2026-12-10T11:00:00Z"); // 10h

        var result = AttendanceTimeCalculator.calculate(DayType.WORK, in, out, 0);

        assertThat(result.workedMinutes()).isEqualTo(600);
        assertThat(result.regularMinutes()).isEqualTo(480);
        assertThat(result.overtimeMinutes()).isEqualTo(120);
    }

    @Test
    void breakMinutesAreSubtractedBeforeSplittingRegularAndOvertime() {
        Instant in = Instant.parse("2026-12-10T01:00:00Z");
        Instant out = Instant.parse("2026-12-10T12:00:00Z"); // 11h - 1h nghỉ = 10h

        var result = AttendanceTimeCalculator.calculate(DayType.WORK, in, out, 60);

        assertThat(result.workedMinutes()).isEqualTo(600);
        assertThat(result.regularMinutes()).isEqualTo(480);
        assertThat(result.overtimeMinutes()).isEqualTo(120);
    }

    @Test
    void nonWorkDayTypesReturnZeroMinutes() {
        Instant in = Instant.parse("2026-12-10T01:00:00Z");
        Instant out = Instant.parse("2026-12-10T10:00:00Z");

        assertThat(AttendanceTimeCalculator.calculate(DayType.LEAVE_PAID, in, out, 0))
                .isEqualTo(AttendanceTimeCalculator.CalculatedMinutes.ZERO);
        assertThat(AttendanceTimeCalculator.calculate(DayType.ABSENT, in, out, 0))
                .isEqualTo(AttendanceTimeCalculator.CalculatedMinutes.ZERO);
        assertThat(AttendanceTimeCalculator.calculate(DayType.HOLIDAY, in, out, 0))
                .isEqualTo(AttendanceTimeCalculator.CalculatedMinutes.ZERO);
    }

    @Test
    void invalidTimesOrNegativeBreakThrowException() {
        Instant t1 = Instant.parse("2026-12-10T08:00:00Z");
        Instant t2 = Instant.parse("2026-12-10T07:00:00Z");

        assertThatThrownBy(() -> AttendanceTimeCalculator.calculate(DayType.WORK, t1, t2, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> AttendanceTimeCalculator.calculate(DayType.WORK, t2, t1, -10))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
