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

@Entity
@Table(name = "payslip_lines")
public class PayslipLine {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "payslip_id", nullable = false)
    private Long payslipId;

    @Enumerated(EnumType.STRING)
    @Column(name = "line_type", nullable = false, length = 20)
    private PayslipLineType lineType;

    @Column(name = "description", nullable = false)
    private String description;

    @Column(name = "quantity", precision = 10, scale = 3)
    private BigDecimal quantity;

    @Column(name = "unit_amount")
    private Long unitAmount;

    @Column(name = "amount", nullable = false)
    private long amount;

    @Column(name = "ref_type", length = 40)
    private String refType;

    @Column(name = "ref_id")
    private Long refId;

    protected PayslipLine() {
    }

    public PayslipLine(
            Long payslipId,
            PayslipLineType lineType,
            String description,
            BigDecimal quantity,
            Long unitAmount,
            long amount,
            String refType,
            Long refId
    ) {
        this.payslipId = payslipId;
        this.lineType = lineType;
        this.description = description;
        this.quantity = quantity;
        this.unitAmount = unitAmount;
        this.amount = amount;
        this.refType = refType;
        this.refId = refId;
    }

    public Long getId() { return id; }
    public Long getPayslipId() { return payslipId; }
    public PayslipLineType getLineType() { return lineType; }
    public String getDescription() { return description; }
    public BigDecimal getQuantity() { return quantity; }
    public Long getUnitAmount() { return unitAmount; }
    public long getAmount() { return amount; }
    public String getRefType() { return refType; }
    public Long getRefId() { return refId; }
}
