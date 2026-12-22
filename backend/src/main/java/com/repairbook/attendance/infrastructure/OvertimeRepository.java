package com.repairbook.attendance.infrastructure;

import com.repairbook.attendance.domain.OvertimeEntry;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Optional;

public interface OvertimeRepository extends JpaRepository<OvertimeEntry, Long> {

    Optional<OvertimeEntry> findByAttendanceId(Long attendanceId);

    void deleteByAttendanceId(Long attendanceId);

    @Query(
            value = """
                    SELECT o.id            AS id,
                           o.attendance_id AS attendanceId,
                           o.employee_id   AS employeeId,
                           e.code          AS employeeCode,
                           e.full_name     AS employeeName,
                           o.work_date     AS workDate,
                           o.minutes       AS minutes,
                           o.decision      AS decision,
                           o.multiplier    AS multiplier,
                           o.decided_at    AS decidedAt,
                           o.note          AS note
                    FROM overtime_entries o
                    JOIN employees e ON e.id = o.employee_id
                    WHERE (:decision IS NULL OR o.decision = :decision)
                      AND (:employeeId IS NULL OR o.employee_id = :employeeId)
                      AND (CAST(:fromDate AS DATE) IS NULL OR o.work_date >= CAST(:fromDate AS DATE))
                      AND (CAST(:toDate AS DATE) IS NULL OR o.work_date <= CAST(:toDate AS DATE))
                    """,
            countQuery = """
                    SELECT COUNT(*)
                    FROM overtime_entries o
                    WHERE (:decision IS NULL OR o.decision = :decision)
                      AND (:employeeId IS NULL OR o.employee_id = :employeeId)
                      AND (CAST(:fromDate AS DATE) IS NULL OR o.work_date >= CAST(:fromDate AS DATE))
                      AND (CAST(:toDate AS DATE) IS NULL OR o.work_date <= CAST(:toDate AS DATE))
                    """,
            nativeQuery = true
    )
    Page<OvertimeSummaryProjection> searchSummaries(
            @Param("decision") String decision,
            @Param("employeeId") Long employeeId,
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate,
            Pageable pageable
    );
}

