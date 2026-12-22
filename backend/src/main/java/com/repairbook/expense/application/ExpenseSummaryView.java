package com.repairbook.expense.application;

import com.repairbook.expense.domain.ExpenseSource;
import com.repairbook.expense.domain.ExpenseStatus;

import java.time.Instant;
import java.time.LocalDate;

public record ExpenseSummaryView(
        Long id,
        String code,
        Long employeeId,
        String employeeCode,
        String employeeName,
        Long ticketId,
        String ticketCode,
        String description,
        long amount,
        LocalDate spentOn,
        ExpenseStatus status,
        ExpenseSource source,
        Long submittedBy,
        Long decidedBy,
        Instant decidedAt,
        String rejectReason,
        Long payrollPeriodId,
        long attachmentCount,
        long version,
        Instant createdAt,
        Instant updatedAt
) {
}
