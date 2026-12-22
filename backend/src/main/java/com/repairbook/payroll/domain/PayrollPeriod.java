package com.repairbook.payroll.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.YearMonth;

@Entity
@Table(name = "payroll_periods")
public class PayrollPeriod {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "year", nullable = false)
    private int year;

    @Column(name = "month", nullable = false)
    private int month;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private PayrollPeriodStatus status;

    @Column(name = "standard_workdays", nullable = false, precision = 4, scale = 1)
    private BigDecimal standardWorkdays;

    @Column(name = "standard_hours", nullable = false, precision = 4, scale = 1)
    private BigDecimal standardHours;

    @Column(name = "extra_day_multiplier", nullable = false, precision = 4, scale = 2)
    private BigDecimal extraDayMultiplier;

    @Column(name = "locked_at")
    private Instant lockedAt;

    @Column(name = "locked_by")
    private Long lockedBy;

    @Column(name = "paid_at")
    private Instant paidAt;

    @Column(name = "paid_by")
    private Long paidBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "created_by")
    private Long createdBy;

    @Column(name = "updated_by")
    private Long updatedBy;

    protected PayrollPeriod() {
    }

    public PayrollPeriod(
            int year,
            int month,
            BigDecimal standardWorkdays,
            BigDecimal standardHours,
            BigDecimal extraDayMultiplier,
            Long actorId
    ) {
        Instant now = Instant.now();
        this.year = year;
        this.month = month;
        this.status = PayrollPeriodStatus.OPEN;
        this.standardWorkdays = standardWorkdays;
        this.standardHours = standardHours != null ? standardHours : BigDecimal.valueOf(8.0);
        this.extraDayMultiplier = extraDayMultiplier != null ? extraDayMultiplier : BigDecimal.ONE;
        this.createdAt = now;
        this.updatedAt = now;
        this.createdBy = actorId;
        this.updatedBy = actorId;
    }

    public void updateStandardWorkdays(BigDecimal standardWorkdays, Long actorId) {
        if (this.status != PayrollPeriodStatus.OPEN) {
            throw new IllegalStateException("Chỉ có thể sửa công chuẩn khi kỳ lương đang mở (OPEN).");
        }
        this.standardWorkdays = standardWorkdays;
        this.updatedAt = Instant.now();
        this.updatedBy = actorId;
    }

    public void lock(Long actorId) {
        if (this.status == PayrollPeriodStatus.LOCKED) {
            return;
        }
        if (this.status != PayrollPeriodStatus.OPEN) {
            throw new IllegalStateException("Chỉ có thể chốt kỳ lương đang ở trạng thái OPEN.");
        }
        Instant now = Instant.now();
        this.status = PayrollPeriodStatus.LOCKED;
        this.lockedAt = now;
        this.lockedBy = actorId;
        this.updatedAt = now;
        this.updatedBy = actorId;
    }

    public void unlock(Long actorId) {
        if (this.status != PayrollPeriodStatus.LOCKED) {
            throw new IllegalStateException("Chỉ có thể mở khóa kỳ lương đang ở trạng thái LOCKED.");
        }
        Instant now = Instant.now();
        this.status = PayrollPeriodStatus.OPEN;
        this.lockedAt = null;
        this.lockedBy = null;
        this.updatedAt = now;
        this.updatedBy = actorId;
    }

    public void markPaid(Long actorId) {
        if (this.status == PayrollPeriodStatus.PAID) {
            return;
        }
        if (this.status != PayrollPeriodStatus.LOCKED) {
            throw new IllegalStateException("Chỉ có thể đánh dấu đã trả khi kỳ lương đã chốt (LOCKED).");
        }
        Instant now = Instant.now();
        this.status = PayrollPeriodStatus.PAID;
        this.paidAt = now;
        this.paidBy = actorId;
        this.updatedAt = now;
        this.updatedBy = actorId;
    }

    public YearMonth yearMonth() {
        return YearMonth.of(year, month);
    }

    public Long getId() { return id; }
    public int getYear() { return year; }
    public int getMonth() { return month; }
    public PayrollPeriodStatus getStatus() { return status; }
    public BigDecimal getStandardWorkdays() { return standardWorkdays; }
    public BigDecimal getStandardHours() { return standardHours; }
    public BigDecimal getExtraDayMultiplier() { return extraDayMultiplier; }
    public Instant getLockedAt() { return lockedAt; }
    public Long getLockedBy() { return lockedBy; }
    public Instant getPaidAt() { return paidAt; }
    public Long getPaidBy() { return paidBy; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
