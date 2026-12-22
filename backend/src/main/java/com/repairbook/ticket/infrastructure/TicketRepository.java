package com.repairbook.ticket.infrastructure;

import com.repairbook.ticket.domain.Ticket;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;

public interface TicketRepository extends JpaRepository<Ticket, Long> {

    @Query(value = "SELECT nextval('ticket_code_seq')", nativeQuery = true)
    long nextCodeSequence();

    @Query(
            value = """
                    SELECT t.id             AS id,
                           t.code           AS code,
                           t.customer_id    AS customerId,
                           c.name           AS customerName,
                           c.phone          AS customerPhone,
                           t.device_type    AS deviceType,
                           t.device_brand   AS deviceBrand,
                           t.device_model   AS deviceModel,
                           t.status         AS status,
                           t.scheduled_at   AS scheduledAt,
                           t.completed_at   AS completedAt,
                           t.total_amount   AS totalAmount,
                           t.paid_amount    AS paidAmount,
                           t.warranty_until AS warrantyUntil,
                           t.created_at     AS createdAt
                    FROM tickets t
                    JOIN customers c ON c.id = t.customer_id
                    WHERE (:status IS NULL OR t.status = :status)
                      AND (:customerId IS NULL OR t.customer_id = :customerId)
                      AND (:technicianId IS NULL OR EXISTS (
                            SELECT 1 FROM ticket_assignments ta
                            WHERE ta.ticket_id = t.id AND ta.employee_id = :technicianId
                          ))
                      AND (CAST(:fromAt AS TIMESTAMPTZ) IS NULL OR t.created_at >= CAST(:fromAt AS TIMESTAMPTZ))
                      AND (CAST(:toAt AS TIMESTAMPTZ) IS NULL OR t.created_at < CAST(:toAt AS TIMESTAMPTZ))
                      AND (:hasDebt IS NULL
                           OR (:hasDebt = TRUE AND t.status IN ('COMPLETED', 'CLOSED') AND t.total_amount > t.paid_amount)
                           OR (:hasDebt = FALSE AND (t.status NOT IN ('COMPLETED', 'CLOSED') OR t.total_amount <= t.paid_amount)))
                      AND (:q IS NULL OR :q = ''
                           OR t.code ILIKE CONCAT('%', :q, '%')
                           OR c.name ILIKE CONCAT('%', :q, '%')
                           OR c.phone ILIKE CONCAT('%', :q, '%')
                           OR t.device_type ILIKE CONCAT('%', :q, '%')
                           OR t.problem_description ILIKE CONCAT('%', :q, '%'))
                    """,
            countQuery = """
                    SELECT COUNT(*)
                    FROM tickets t
                    JOIN customers c ON c.id = t.customer_id
                    WHERE (:status IS NULL OR t.status = :status)
                      AND (:customerId IS NULL OR t.customer_id = :customerId)
                      AND (:technicianId IS NULL OR EXISTS (
                            SELECT 1 FROM ticket_assignments ta
                            WHERE ta.ticket_id = t.id AND ta.employee_id = :technicianId
                          ))
                      AND (CAST(:fromAt AS TIMESTAMPTZ) IS NULL OR t.created_at >= CAST(:fromAt AS TIMESTAMPTZ))
                      AND (CAST(:toAt AS TIMESTAMPTZ) IS NULL OR t.created_at < CAST(:toAt AS TIMESTAMPTZ))
                      AND (:hasDebt IS NULL
                           OR (:hasDebt = TRUE AND t.status IN ('COMPLETED', 'CLOSED') AND t.total_amount > t.paid_amount)
                           OR (:hasDebt = FALSE AND (t.status NOT IN ('COMPLETED', 'CLOSED') OR t.total_amount <= t.paid_amount)))
                      AND (:q IS NULL OR :q = ''
                           OR t.code ILIKE CONCAT('%', :q, '%')
                           OR c.name ILIKE CONCAT('%', :q, '%')
                           OR c.phone ILIKE CONCAT('%', :q, '%')
                           OR t.device_type ILIKE CONCAT('%', :q, '%')
                           OR t.problem_description ILIKE CONCAT('%', :q, '%'))
                    """,
            nativeQuery = true
    )
    Page<TicketSummaryProjection> searchSummaries(
            @Param("status") String status,
            @Param("technicianId") Long technicianId,
            @Param("customerId") Long customerId,
            @Param("fromAt") Instant fromAt,
            @Param("toAt") Instant toAt,
            @Param("hasDebt") Boolean hasDebt,
            @Param("q") String q,
            Pageable pageable
    );
}
