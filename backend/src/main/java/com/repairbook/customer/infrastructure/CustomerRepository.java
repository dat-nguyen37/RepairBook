package com.repairbook.customer.infrastructure;

import com.repairbook.customer.domain.Customer;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CustomerRepository extends JpaRepository<Customer, Long> {

    List<Customer> findByPhone(String phone);

    @Query(
            value = """
                    SELECT c.id         AS id,
                           c.name       AS name,
                           c.phone      AS phone,
                           c.address    AS address,
                           c.note       AS note,
                           c.status     AS status,
                           COALESCE(COUNT(t.id), 0) AS ticketCount,
                           COALESCE(SUM(CASE WHEN t.status <> 'CANCELLED' THEN t.paid_amount ELSE 0 END), 0) AS totalPaid,
                           COALESCE(SUM(CASE WHEN t.status IN ('COMPLETED', 'CLOSED') AND t.total_amount > t.paid_amount
                                             THEN (t.total_amount - t.paid_amount) ELSE 0 END), 0) AS totalDebt,
                           c.created_at AS createdAt,
                           c.updated_at AS updatedAt
                    FROM customers c
                    LEFT JOIN tickets t ON t.customer_id = c.id
                    WHERE (:status IS NULL OR c.status = :status)
                      AND (:q IS NULL OR :q = ''
                           OR c.name ILIKE CONCAT('%', :q, '%')
                           OR c.phone ILIKE CONCAT('%', :q, '%'))
                    GROUP BY c.id
                    """,
            countQuery = """
                    SELECT COUNT(*)
                    FROM customers c
                    WHERE (:status IS NULL OR c.status = :status)
                      AND (:q IS NULL OR :q = ''
                           OR c.name ILIKE CONCAT('%', :q, '%')
                           OR c.phone ILIKE CONCAT('%', :q, '%'))
                    """,
            nativeQuery = true
    )
    Page<CustomerSummaryProjection> searchSummaries(
            @Param("status") String status,
            @Param("q") String q,
            Pageable pageable
    );

    @Query(
            value = """
                    SELECT c.id         AS id,
                           c.name       AS name,
                           c.phone      AS phone,
                           c.address    AS address,
                           c.note       AS note,
                           c.status     AS status,
                           COALESCE(COUNT(t.id), 0) AS ticketCount,
                           COALESCE(SUM(CASE WHEN t.status <> 'CANCELLED' THEN t.paid_amount ELSE 0 END), 0) AS totalPaid,
                           COALESCE(SUM(CASE WHEN t.status IN ('COMPLETED', 'CLOSED') AND t.total_amount > t.paid_amount
                                             THEN (t.total_amount - t.paid_amount) ELSE 0 END), 0) AS totalDebt,
                           c.created_at AS createdAt,
                           c.updated_at AS updatedAt
                    FROM customers c
                    LEFT JOIN tickets t ON t.customer_id = c.id
                    WHERE c.id = :id
                    GROUP BY c.id
                    """,
            nativeQuery = true
    )
    Optional<CustomerSummaryProjection> findDetailSummaryById(@Param("id") Long id);
}
