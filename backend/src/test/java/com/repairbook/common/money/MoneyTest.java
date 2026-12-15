package com.repairbook.common.money;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MoneyTest {

    @Test
    void roundsHalfUpWhenConstructedFromBigDecimal() {
        assertThat(Money.of(new BigDecimal("1000.5")).amount()).isEqualTo(1001L);
        assertThat(Money.of(new BigDecimal("1000.49")).amount()).isEqualTo(1000L);
        assertThat(Money.of(new BigDecimal("-1000.5")).amount()).isEqualTo(-1001L);
    }

    @Test
    void supportsArithmeticWithHalfUpRounding() {
        Money dailyRate = Money.of(300_000L);

        // Ví dụ docs/01: 300.000 * 0.75 = 225.000
        assertThat(dailyRate.multiply(new BigDecimal("0.75"))).isEqualTo(Money.of(225_000L));

        // Ví dụ docs/01: 300.000 / 8 = 37.500; * 2 * 1.5 = 112.500
        Money hourlyRate = dailyRate.divide(BigDecimal.valueOf(8));
        assertThat(hourlyRate).isEqualTo(Money.of(37_500L));
        Money overtime = hourlyRate.multiply(new BigDecimal("3.0"));
        assertThat(dailyRate.plus(overtime)).isEqualTo(Money.of(412_500L));

        // Chia lẻ làm tròn HALF_UP: 100 / 3 = 33.33 -> 33; 200 / 3 = 66.67 -> 67
        assertThat(Money.of(100L).divide(BigDecimal.valueOf(3))).isEqualTo(Money.of(33L));
        assertThat(Money.of(200L).divide(BigDecimal.valueOf(3))).isEqualTo(Money.of(67L));
    }

    @Test
    void supportsPlusMinusNegateAbsAndPredicates() {
        Money a = Money.of(500_000L);
        Money b = Money.of(150_000L);

        assertThat(a.plus(b)).isEqualTo(Money.of(650_000L));
        assertThat(a.minus(b)).isEqualTo(Money.of(350_000L));
        assertThat(b.minus(a)).isEqualTo(Money.of(-350_000L));
        assertThat(b.minus(a).isNegative()).isTrue();
        assertThat(b.minus(a).abs()).isEqualTo(Money.of(350_000L));
        assertThat(a.negate()).isEqualTo(Money.of(-500_000L));
        assertThat(Money.ZERO.isZero()).isTrue();
        assertThat(a.isPositive()).isTrue();
        assertThat(a.compareTo(b)).isPositive();
    }

    @Test
    void rejectsDivisionByZero() {
        assertThatThrownBy(() -> Money.of(100_000L).divide(BigDecimal.ZERO))
                .isInstanceOf(ArithmeticException.class);
    }
}
