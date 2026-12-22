package com.repairbook.payroll.domain;

import com.repairbook.employee.domain.PayType;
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

@Entity
@Table(name = "payslips")
public class Payslip {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "period_id", nullable = false)
    private Long periodId;

    @Column(name = "employee_id", nullable = false)
    private Long employeeId;

    @Enumerated(EnumType.STRING)
    @Column(name = "pay_type", nullable = false, length = 20)
    private PayType payType;

    @Column(name = "rate_amount", nullable = false)
    private long rateAmount;

    @Column(name = "standard_workdays", nullable = false, precision = 4, scale = 1)
    private BigDecimal standardWorkdays;

    @Column(name = "regular_minutes", nullable = false)
    private int regularMinutes;

    @Column(name = "paid_overtime_minutes", nullable = false)
    private int paidOvertimeMinutes;

    @Column(name = "gross_amount", nullable = false)
    private long grossAmount;

    @Column(name = "deduction_amount", nullable = false)
    private long deductionAmount;

    @Column(name = "net_amount", nullable = false)
    private long netAmount;

    @Column(name = "status", nullable = false, length = 20)
    private String status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected Payslip() {
    }

    public Payslip(
            Long periodId,
            Long employeeId,
            PayType payType,
            long rateAmount,
            BigDecimal standardWorkdays,
            int regularMinutes,
            int paidOvertimeMinutes,
            long grossAmount,
            long deductionAmount,
            long netAmount,
            String status
    ) {
        this.periodId = periodId;
        this.employeeId = employeeId;
        this.payType = payType;
        this.rateAmount = rateAmount;
        this.standardWorkdays = standardWorkdays;
        this.regularMinutes = regularMinutes;
        this.paidOvertimeMinutes = paidOvertimeMinutes;
        this.grossAmount = grossAmount;
        this.deductionAmount = deductionAmount;
        this.netAmount = netAmount;
        this.status = status;
        this.createdAt = Instant.now();
    }

    public void markPaid() {
        this.status = "PAID";
    }

    public Long getId() { return id; }
    public Long getPeriodId() { return periodId; }
    public Long getEmployeeId() { return employeeId; }
    public PayType getPayType() { return payType; }
    public long getRateAmount() { return rateAmount; }
    public BigDecimal getStandardWorkdays() { return standardWorkdays; }
    public int getRegularMinutes() { return regularMinutes; }
    public int getPaidOvertimeMinutes() { return paidOvertimeMinutes; }
    public long getGrossAmount() { return grossAmount; }
    public long getDeductionAmount() { return deductionAmount; }
    public long getNetAmount() { return netAmount; }
    public String getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
}
