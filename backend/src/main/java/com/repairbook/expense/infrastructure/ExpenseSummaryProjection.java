package com.repairbook.expense.infrastructure;

import com.repairbook.expense.domain.ExpenseSource;
import com.repairbook.expense.domain.ExpenseStatus;

import java.time.Instant;
import java.time.LocalDate;

public interface ExpenseSummaryProjection {
    Long getId();
    String getCode();
    Long getEmployeeId();
    String getEmployeeCode();
    String getEmployeeName();
    Long getTicketId();
    String getTicketCode();
    String getDescription();
    long getAmount();
    LocalDate getSpentOn();
    ExpenseStatus getStatus();
    ExpenseSource getSource();
    Long getSubmittedBy();
    Long getDecidedBy();
    Instant getDecidedAt();
    String getRejectReason();
    Long getPayrollPeriodId();
    long getAttachmentCount();
    long getVersion();
    Instant getCreatedAt();
    Instant getUpdatedAt();
}
