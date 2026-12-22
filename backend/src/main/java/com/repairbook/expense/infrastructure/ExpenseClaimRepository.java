package com.repairbook.expense.infrastructure;

import com.repairbook.expense.domain.ExpenseClaim;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Optional;

public interface ExpenseClaimRepository extends JpaRepository<ExpenseClaim, Long> {

    @Query(value = "SELECT nextval('expense_claim_code_seq')", nativeQuery = true)
    long nextCodeSequence();

    @Query(
            value = """
                    SELECT c.id                AS id,
                           c.code              AS code,
                           c.employee_id       AS employeeId,
                           e.code              AS employeeCode,
                           e.full_name         AS employeeName,
                           c.ticket_id         AS ticketId,
                           t.code              AS ticketCode,
                           c.description       AS description,
                           c.amount            AS amount,
                           c.spent_on          AS spentOn,
                           c.status            AS status,
                           c.source            AS source,
                           c.submitted_by      AS submittedBy,
                           c.decided_by        AS decidedBy,
                           c.decided_at        AS decidedAt,
                           c.reject_reason     AS rejectReason,
                           c.payroll_period_id AS payrollPeriodId,
                           (SELECT COUNT(*) FROM expense_attachments a WHERE a.claim_id = c.id) AS attachmentCount,
                           c.version           AS version,
                           c.created_at        AS createdAt,
                           c.updated_at        AS updatedAt
                    FROM expense_claims c
                    JOIN employees e ON e.id = c.employee_id
                    LEFT JOIN tickets t ON t.id = c.ticket_id
                    WHERE (:status IS NULL OR c.status = :status)
                      AND (:employeeId IS NULL OR c.employee_id = :employeeId)
                      AND (CAST(:fromDate AS DATE) IS NULL OR c.spent_on >= CAST(:fromDate AS DATE))
                      AND (CAST(:toDate AS DATE) IS NULL OR c.spent_on <= CAST(:toDate AS DATE))
                    """,
            countQuery = """
                    SELECT COUNT(*)
                    FROM expense_claims c
                    WHERE (:status IS NULL OR c.status = :status)
                      AND (:employeeId IS NULL OR c.employee_id = :employeeId)
                      AND (CAST(:fromDate AS DATE) IS NULL OR c.spent_on >= CAST(:fromDate AS DATE))
                      AND (CAST(:toDate AS DATE) IS NULL OR c.spent_on <= CAST(:toDate AS DATE))
                    """,
            nativeQuery = true
    )
    Page<ExpenseSummaryProjection> searchSummaries(
            @Param("status") String status,
            @Param("employeeId") Long employeeId,
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate,
            Pageable pageable
    );

    @Query(
            value = """
                    SELECT c.id                AS id,
                           c.code              AS code,
                           c.employee_id       AS employeeId,
                           e.code              AS employeeCode,
                           e.full_name         AS employeeName,
                           c.ticket_id         AS ticketId,
                           t.code              AS ticketCode,
                           c.description       AS description,
                           c.amount            AS amount,
                           c.spent_on          AS spentOn,
                           c.status            AS status,
                           c.source            AS source,
                           c.submitted_by      AS submittedBy,
                           c.decided_by        AS decidedBy,
                           c.decided_at        AS decidedAt,
                           c.reject_reason     AS rejectReason,
                           c.payroll_period_id AS payrollPeriodId,
                           (SELECT COUNT(*) FROM expense_attachments a WHERE a.claim_id = c.id) AS attachmentCount,
                           c.version           AS version,
                           c.created_at        AS createdAt,
                           c.updated_at        AS updatedAt
                    FROM expense_claims c
                    JOIN employees e ON e.id = c.employee_id
                    LEFT JOIN tickets t ON t.id = c.ticket_id
                    WHERE c.id = :id
                    """,
            nativeQuery = true
    )
    Optional<ExpenseSummaryProjection> findSummaryById(@Param("id") Long id);
}
