package com.repairbook.employee.infrastructure;

import com.repairbook.employee.domain.Employee;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EmployeeRepository extends JpaRepository<Employee, Long> {

    boolean existsByCodeIgnoreCase(String code);

    @Query(
            value = """
                    SELECT e.id              AS id,
                           e.code            AS code,
                           e.full_name       AS fullName,
                           e.phone           AS phone,
                           e.position        AS position,
                           e.employment_type AS employmentType,
                           e.status          AS status,
                           e.hired_on        AS hiredOn,
                           e.created_at      AS createdAt
                    FROM employees e
                    WHERE (:status IS NULL OR e.status = :status)
                      AND (:employmentType IS NULL OR e.employment_type = :employmentType)
                      AND (:q IS NULL OR :q = ''
                           OR e.full_name ILIKE CONCAT('%', :q, '%')
                           OR e.phone ILIKE CONCAT('%', :q, '%')
                           OR e.code ILIKE CONCAT('%', :q, '%'))
                    """,
            countQuery = """
                    SELECT COUNT(*)
                    FROM employees e
                    WHERE (:status IS NULL OR e.status = :status)
                      AND (:employmentType IS NULL OR e.employment_type = :employmentType)
                      AND (:q IS NULL OR :q = ''
                           OR e.full_name ILIKE CONCAT('%', :q, '%')
                           OR e.phone ILIKE CONCAT('%', :q, '%')
                           OR e.code ILIKE CONCAT('%', :q, '%'))
                    """,
            nativeQuery = true
    )
    Page<EmployeeSummaryProjection> searchSummaries(
            @Param("status") String status,
            @Param("employmentType") String employmentType,
            @Param("q") String q,
            Pageable pageable
    );
}
