package com.repairbook.attendance.domain;

import java.time.Duration;
import java.time.Instant;

/**
 * Bộ tính phút công và giờ làm thêm thuần hàm theo docs/01 mục 3.6.
 * Ca chuẩn mặc định = 480 phút (8 giờ).
 */
public final class AttendanceTimeCalculator {

    public static final int DEFAULT_STANDARD_SHIFT_MINUTES = 480;

    private AttendanceTimeCalculator() {
    }

    public record CalculatedMinutes(int workedMinutes, int regularMinutes, int overtimeMinutes) {
        public static final CalculatedMinutes ZERO = new CalculatedMinutes(0, 0, 0);
    }

    public static CalculatedMinutes calculate(
            DayType dayType,
            Instant checkInAt,
            Instant checkOutAt,
            int breakMinutes
    ) {
        return calculate(dayType, checkInAt, checkOutAt, breakMinutes, DEFAULT_STANDARD_SHIFT_MINUTES);
    }

    public static CalculatedMinutes calculate(
            DayType dayType,
            Instant checkInAt,
            Instant checkOutAt,
            int breakMinutes,
            int standardShiftMinutes
    ) {
        if (dayType != DayType.WORK || checkInAt == null || checkOutAt == null) {
            return CalculatedMinutes.ZERO;
        }
        if (!checkOutAt.isAfter(checkInAt)) {
            throw new IllegalArgumentException("Giờ ra ca phải sau giờ vào ca");
        }
        if (breakMinutes < 0) {
            throw new IllegalArgumentException("Phút nghỉ không được âm");
        }

        long rawMinutes = Duration.between(checkInAt, checkOutAt).toMinutes();
        int worked = (int) Math.max(0L, rawMinutes - breakMinutes);
        int regular = Math.min(worked, standardShiftMinutes);
        int overtime = Math.max(worked - standardShiftMinutes, 0);
        return new CalculatedMinutes(worked, regular, overtime);
    }
}

