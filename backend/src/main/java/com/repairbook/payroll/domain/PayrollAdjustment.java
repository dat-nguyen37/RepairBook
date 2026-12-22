package com.repairbook.payroll.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "payroll_adjustments")
public class PayrollAdjustment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "period_id", nullable = false)
    private Long periodId;

    @Column(name = "employee_id", nullable = false)
    private Long employeeId;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 20)
    private AdjustmentType type;

    @Column(name = "amount", nullable = false)
    private long amount;

    @Column(name = "reason", nullable = false)
    private String reason;

    @Column(name = "created_by")
    private Long createdBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected PayrollAdjustment() {
    }

    public PayrollAdjustment(Long periodId, Long employeeId, AdjustmentType type, long amount, String reason, Long createdBy) {
        this.periodId = periodId;
        this.employeeId = employeeId;
        this.type = type;
        this.amount = amount;
        this.reason = reason;
        this.createdBy = createdBy;
        this.createdAt = Instant.now();
    }

    public Long getId() { return id; }
    public Long getPeriodId() { return periodId; }
    public Long getEmployeeId() { return employeeId; }
    public AdjustmentType getType() { return type; }
    public long getAmount() { return amount; }
    public String getReason() { return reason; }
    public Long getCreatedBy() { return createdBy; }
    public Instant getCreatedAt() { return createdAt; }
}
