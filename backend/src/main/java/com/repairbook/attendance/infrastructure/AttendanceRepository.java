package com.repairbook.attendance.infrastructure;

import com.repairbook.attendance.domain.AttendanceRecord;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface AttendanceRepository extends JpaRepository<AttendanceRecord, Long> {

    Optional<AttendanceRecord> findByEmployeeIdAndWorkDate(Long employeeId, LocalDate workDate);

    List<AttendanceRecord> findByEmployeeIdAndWorkDateBetweenOrderByWorkDateAsc(
            Long employeeId,
            LocalDate from,
            LocalDate to
    );

    @Query(
            value = """
                    SELECT a.id               AS id,
                           a.employee_id      AS employeeId,
                           e.code             AS employeeCode,
                           e.full_name        AS employeeName,
                           a.work_date        AS workDate,
                           a.day_type         AS dayType,
                           a.check_in_at      AS checkInAt,
                           a.check_out_at     AS checkOutAt,
                           a.break_minutes    AS breakMinutes,
                           a.worked_minutes   AS workedMinutes,
                           a.regular_minutes  AS regularMinutes,
                           a.overtime_minutes AS overtimeMinutes,
                           a.source           AS source,
                           a.status           AS status,
                           a.request_reason   AS requestReason,
                           a.note             AS note,
                           a.version          AS version
                    FROM attendance_records a
                    JOIN employees e ON e.id = a.employee_id
                    WHERE (CAST(:fromDate AS DATE) IS NULL OR a.work_date >= CAST(:fromDate AS DATE))
                      AND (CAST(:toDate AS DATE) IS NULL OR a.work_date <= CAST(:toDate AS DATE))
                      AND (:employeeId IS NULL OR a.employee_id = :employeeId)
                      AND (:status IS NULL OR a.status = :status)
                    """,
            countQuery = """
                    SELECT COUNT(*)
                    FROM attendance_records a
                    WHERE (CAST(:fromDate AS DATE) IS NULL OR a.work_date >= CAST(:fromDate AS DATE))
                      AND (CAST(:toDate AS DATE) IS NULL OR a.work_date <= CAST(:toDate AS DATE))
                      AND (:employeeId IS NULL OR a.employee_id = :employeeId)
                      AND (:status IS NULL OR a.status = :status)
                    """,
            nativeQuery = true
    )
    Page<AttendanceSummaryProjection> searchSummaries(
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate,
            @Param("employeeId") Long employeeId,
            @Param("status") String status,
            Pageable pageable
    );
}

