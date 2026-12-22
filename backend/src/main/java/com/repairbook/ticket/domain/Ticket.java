package com.repairbook.ticket.domain;

import com.repairbook.common.money.Money;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "tickets")
public class Ticket {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "code", nullable = false, unique = true, length = 32)
    private String code;

    @Column(name = "customer_id", nullable = false)
    private Long customerId;

    @Column(name = "device_type", nullable = false, length = 60)
    private String deviceType;

    @Column(name = "device_brand", length = 80)
    private String deviceBrand;

    @Column(name = "device_model", length = 80)
    private String deviceModel;

    @Column(name = "problem_description", nullable = false)
    private String problemDescription;

    @Column(name = "service_address")
    private String serviceAddress;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private TicketStatus status;

    @Column(name = "scheduled_at")
    private Instant scheduledAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "labor_total", nullable = false)
    private long laborTotal;

    @Column(name = "parts_total", nullable = false)
    private long partsTotal;

    @Column(name = "discount", nullable = false)
    private long discount;

    @Column(name = "vat_rate", nullable = false, precision = 5, scale = 2)
    private BigDecimal vatRate = BigDecimal.ZERO;

    @Column(name = "vat_amount", nullable = false)
    private long vatAmount;

    @Column(name = "total_amount", nullable = false)
    private long totalAmount;

    @Column(name = "paid_amount", nullable = false)
    private long paidAmount;

    @Column(name = "warranty_until")
    private LocalDate warrantyUntil;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "created_by")
    private Long createdBy;

    @Column(name = "updated_by")
    private Long updatedBy;

    protected Ticket() {
    }

    public Ticket(
            String code,
            Long customerId,
            String deviceType,
            String deviceBrand,
            String deviceModel,
            String problemDescription,
            String serviceAddress,
            Instant scheduledAt,
            LocalDate warrantyUntil,
            Long actorId
    ) {
        Instant now = Instant.now();
        this.code = code;
        this.customerId = customerId;
        this.deviceType = deviceType;
        this.deviceBrand = deviceBrand;
        this.deviceModel = deviceModel;
        this.problemDescription = problemDescription;
        this.serviceAddress = serviceAddress;
        this.status = TicketStatus.NEW;
        this.scheduledAt = scheduledAt;
        this.warrantyUntil = warrantyUntil;
        this.createdAt = now;
        this.updatedAt = now;
        this.createdBy = actorId;
        this.updatedBy = actorId;
    }

    public void updateInfo(
            String deviceType,
            String deviceBrand,
            String deviceModel,
            String problemDescription,
            String serviceAddress,
            Instant scheduledAt,
            LocalDate warrantyUntil,
            Long actorId
    ) {
        if (deviceType != null) this.deviceType = deviceType;
        if (deviceBrand != null) this.deviceBrand = deviceBrand;
        if (deviceModel != null) this.deviceModel = deviceModel;
        if (problemDescription != null) this.problemDescription = problemDescription;
        if (serviceAddress != null) this.serviceAddress = serviceAddress;
        if (scheduledAt != null) this.scheduledAt = scheduledAt;
        if (warrantyUntil != null) this.warrantyUntil = warrantyUntil;
        this.updatedAt = Instant.now();
        this.updatedBy = actorId;
    }

    public void applyTransition(TicketStatus target, Instant now, Long actorId) {
        this.status = target;
        if (target == TicketStatus.COMPLETED) {
            this.completedAt = now;
        }
        this.updatedAt = now;
        this.updatedBy = actorId;
    }

    public void updateTotals(long laborTotal, long partsTotal, long discount, BigDecimal vatRate, Long actorId) {
        this.laborTotal = Math.max(0L, laborTotal);
        this.partsTotal = Math.max(0L, partsTotal);
        this.discount = Math.max(0L, discount);
        this.vatRate = vatRate != null ? vatRate : BigDecimal.ZERO;
        long gross = Math.addExact(this.laborTotal, this.partsTotal);
        long taxable = Math.max(0L, gross - this.discount);
        BigDecimal rateFraction = this.vatRate.divide(BigDecimal.valueOf(100), 6, RoundingMode.HALF_UP);
        this.vatAmount = Money.of(taxable).multiply(rateFraction).amount();
        this.totalAmount = Math.addExact(taxable, this.vatAmount);
        this.updatedAt = Instant.now();
        this.updatedBy = actorId;
    }

    public void updatePaidAmount(long paidAmount, Long actorId) {
        this.paidAmount = Math.max(0L, paidAmount);
        this.updatedAt = Instant.now();
        this.updatedBy = actorId;
    }

    public long debtAmount() {
        return Math.max(0L, totalAmount - paidAmount);
    }

    public Long getId() { return id; }
    public String getCode() { return code; }
    public Long getCustomerId() { return customerId; }
    public String getDeviceType() { return deviceType; }
    public String getDeviceBrand() { return deviceBrand; }
    public String getDeviceModel() { return deviceModel; }
    public String getProblemDescription() { return problemDescription; }
    public String getServiceAddress() { return serviceAddress; }
    public TicketStatus getStatus() { return status; }
    public Instant getScheduledAt() { return scheduledAt; }
    public Instant getCompletedAt() { return completedAt; }
    public long getLaborTotal() { return laborTotal; }
    public long getPartsTotal() { return partsTotal; }
    public long getDiscount() { return discount; }
    public BigDecimal getVatRate() { return vatRate; }
    public long getVatAmount() { return vatAmount; }
    public long getTotalAmount() { return totalAmount; }
    public long getPaidAmount() { return paidAmount; }
    public LocalDate getWarrantyUntil() { return warrantyUntil; }
    public long getVersion() { return version; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
