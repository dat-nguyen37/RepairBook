package com.repairbook.payroll.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Objects;

@Entity
@Table(name = "payroll_period_employees")
public class PayrollPeriodEmployee {

    @Embeddable
    public static class Id implements Serializable {
        @Column(name = "period_id", nullable = false)
        private Long periodId;

        @Column(name = "employee_id", nullable = false)
        private Long employeeId;

        protected Id() {
        }

        public Id(Long periodId, Long employeeId) {
            this.periodId = periodId;
            this.employeeId = employeeId;
        }

        public Long getPeriodId() { return periodId; }
        public Long getEmployeeId() { return employeeId; }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof Id other)) return false;
            return Objects.equals(periodId, other.periodId) && Objects.equals(employeeId, other.employeeId);
        }

        @Override
        public int hashCode() {
            return Objects.hash(periodId, employeeId);
        }
    }

    @EmbeddedId
    private Id id;

    @Column(name = "standard_workdays_override", precision = 4, scale = 1)
    private BigDecimal standardWorkdaysOverride;

    protected PayrollPeriodEmployee() {
    }

    public PayrollPeriodEmployee(Long periodId, Long employeeId, BigDecimal standardWorkdaysOverride) {
        this.id = new Id(periodId, employeeId);
        this.standardWorkdaysOverride = standardWorkdaysOverride;
    }

    public void setStandardWorkdaysOverride(BigDecimal standardWorkdaysOverride) {
        this.standardWorkdaysOverride = standardWorkdaysOverride;
    }

    public Id getId() { return id; }
    public BigDecimal getStandardWorkdaysOverride() { return standardWorkdaysOverride; }
}
