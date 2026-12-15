package com.repairbook.common.money;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * Giá trị tiền tệ theo đơn vị đồng (VND), lưu trữ bằng số nguyên 64-bit (khớp BIGINT).
 * Mọi phép tính tỷ lệ/chia thực hiện bằng BigDecimal và làm tròn HALF_UP về đơn vị đồng.
 */
public record Money(long amount) implements Comparable<Money> {

    public static final Money ZERO = new Money(0L);

    public static Money of(long amount) {
        return amount == 0L ? ZERO : new Money(amount);
    }

    public static Money of(BigDecimal amount) {
        Objects.requireNonNull(amount, "Số tiền không được null");
        long rounded = amount.setScale(0, RoundingMode.HALF_UP).longValueExact();
        return of(rounded);
    }

    public BigDecimal toBigDecimal() {
        return BigDecimal.valueOf(amount);
    }

    public Money plus(Money other) {
        Objects.requireNonNull(other, "Số tiền cộng thêm không được null");
        return of(Math.addExact(this.amount, other.amount));
    }

    public Money minus(Money other) {
        Objects.requireNonNull(other, "Số tiền trừ đi không được null");
        return of(Math.subtractExact(this.amount, other.amount));
    }

    public Money multiply(BigDecimal factor) {
        Objects.requireNonNull(factor, "Hệ số nhân không được null");
        return of(this.toBigDecimal().multiply(factor));
    }

    public Money divide(BigDecimal divisor) {
        Objects.requireNonNull(divisor, "Số chia không được null");
        if (divisor.compareTo(BigDecimal.ZERO) == 0) {
            throw new ArithmeticException("Không thể chia tiền cho 0");
        }
        return of(this.toBigDecimal().divide(divisor, 0, RoundingMode.HALF_UP));
    }

    public Money negate() {
        return of(Math.negateExact(this.amount));
    }

    public Money abs() {
        return of(Math.absExact(this.amount));
    }

    public boolean isNegative() {
        return this.amount < 0;
    }

    public boolean isZero() {
        return this.amount == 0;
    }

    public boolean isPositive() {
        return this.amount > 0;
    }

    @Override
    public int compareTo(Money other) {
        Objects.requireNonNull(other, "Số tiền so sánh không được null");
        return Long.compare(this.amount, other.amount);
    }
}
