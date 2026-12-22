package com.repairbook.expense.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "expense_claims")
public class ExpenseClaim {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "code", nullable = false, unique = true, length = 30)
    private String code;

    @Column(name = "employee_id", nullable = false)
    private Long employeeId;

    @Column(name = "ticket_id")
    private Long ticketId;

    @Column(name = "description", nullable = false)
    private String description;

    @Column(name = "amount", nullable = false)
    private long amount;

    @Column(name = "spent_on", nullable = false)
    private LocalDate spentOn;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private ExpenseStatus status;

    @Enumerated(EnumType.STRING)
    @Column(name = "source", nullable = false, length = 20)
    private ExpenseSource source;

    @Column(name = "submitted_by", nullable = false)
    private Long submittedBy;

    @Column(name = "decided_by")
    private Long decidedBy;

    @Column(name = "decided_at")
    private Instant decidedAt;

    @Column(name = "reject_reason")
    private String rejectReason;

    @Column(name = "payroll_period_id")
    private Long payrollPeriodId;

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

    protected ExpenseClaim() {
    }

    public ExpenseClaim(
            String code,
            Long employeeId,
            Long ticketId,
            String description,
            long amount,
            LocalDate spentOn,
            ExpenseSource source,
            Long submittedBy
    ) {
        Instant now = Instant.now();
        this.code = code;
        this.employeeId = employeeId;
        this.ticketId = ticketId;
        this.description = description;
        this.amount = amount;
        this.spentOn = spentOn;
        this.status = ExpenseStatus.SUBMITTED;
        this.source = source;
        this.submittedBy = submittedBy;
        this.createdAt = now;
        this.updatedAt = now;
        this.createdBy = submittedBy;
        this.updatedBy = submittedBy;
    }

    /**
     * Duyệt hoàn ứng (idempotent nếu đã APPROVED). Trả về true nếu vừa chuyển từ SUBMITTED -> APPROVED.
     */
    public boolean approve(Long actorId, Long payrollPeriodId) {
        if (this.status == ExpenseStatus.APPROVED) {
            return false;
        }
        if (this.status != ExpenseStatus.SUBMITTED) {
            throw new IllegalStateException("Chỉ có thể duyệt đề nghị hoàn ứng đang ở trạng thái chờ duyệt.");
        }
        Instant now = Instant.now();
        this.status = ExpenseStatus.APPROVED;
        this.decidedBy = actorId;
        this.decidedAt = now;
        this.payrollPeriodId = payrollPeriodId;
        this.updatedAt = now;
        this.updatedBy = actorId;
        return true;
    }

    public void reject(Long actorId, String reason) {
        if (this.status != ExpenseStatus.SUBMITTED) {
            throw new IllegalStateException("Chỉ có thể từ chối đề nghị hoàn ứng đang ở trạng thái chờ duyệt.");
        }
        Instant now = Instant.now();
        this.status = ExpenseStatus.REJECTED;
        this.decidedBy = actorId;
        this.decidedAt = now;
        this.rejectReason = reason;
        this.updatedAt = now;
        this.updatedBy = actorId;
    }

    public void cancel(Long actorId) {
        if (this.status != ExpenseStatus.SUBMITTED) {
            throw new IllegalStateException("Chỉ có thể hủy đề nghị hoàn ứng đang ở trạng thái chờ duyệt.");
        }
        Instant now = Instant.now();
        this.status = ExpenseStatus.CANCELLED;
        this.updatedAt = now;
        this.updatedBy = actorId;
    }

    public Long getId() { return id; }
    public String getCode() { return code; }
    public Long getEmployeeId() { return employeeId; }
    public Long getTicketId() { return ticketId; }
    public String getDescription() { return description; }
    public long getAmount() { return amount; }
    public LocalDate getSpentOn() { return spentOn; }
    public ExpenseStatus getStatus() { return status; }
    public ExpenseSource getSource() { return source; }
    public Long getSubmittedBy() { return submittedBy; }
    public Long getDecidedBy() { return decidedBy; }
    public Instant getDecidedAt() { return decidedAt; }
    public String getRejectReason() { return rejectReason; }
    public Long getPayrollPeriodId() { return payrollPeriodId; }
    public long getVersion() { return version; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
