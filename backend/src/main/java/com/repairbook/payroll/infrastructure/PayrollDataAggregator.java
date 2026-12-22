package com.repairbook.payroll.infrastructure;

import com.repairbook.employee.domain.PayType;
import com.repairbook.payroll.domain.PayrollCalculator;
import com.repairbook.payroll.domain.strategy.PayStrategy;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Tổng hợp dữ liệu chấm công, giờ làm thêm, mức lương và hoàn ứng bằng SQL thuần (JdbcTemplate)
 * để tránh N+1 và tuân thủ ranh giới module (không phụ thuộc repository của module khác).
 */
@Repository
public class PayrollDataAggregator {

    private final JdbcTemplate jdbcTemplate;

    public PayrollDataAggregator(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public record EmployeeRateRow(
            Long employeeId,
            String employeeCode,
            String employeeName,
            PayType payType,
            long rateAmount
    ) {
    }

    public record AttendanceAgg(int workRegularMinutes, int paidLeaveOrHolidayDays) {
    }

    public List<EmployeeRateRow> findEmployeesWithEffectiveRate(LocalDate periodEnd) {
        String sql = """
                SELECT e.id        AS employee_id,
                       e.code      AS employee_code,
                       e.full_name AS employee_name,
                       pr.pay_type AS pay_type,
                       pr.amount   AS rate_amount
                FROM employees e
                JOIN LATERAL (
                    SELECT r.pay_type, r.amount
                    FROM pay_rates r
                    WHERE r.employee_id = e.id
                      AND r.effective_from <= ?
                      AND (r.effective_to IS NULL OR r.effective_to >= ?)
                    ORDER BY r.effective_from DESC
                    LIMIT 1
                ) pr ON TRUE
                WHERE e.status = 'ACTIVE'
                ORDER BY e.code ASC
                """;
        Date end = Date.valueOf(periodEnd);
        return jdbcTemplate.query(sql, (rs, rowNum) -> new EmployeeRateRow(
                rs.getLong("employee_id"),
                rs.getString("employee_code"),
                rs.getString("employee_name"),
                PayType.valueOf(rs.getString("pay_type")),
                rs.getLong("rate_amount")
        ), end, end);
    }

    public Map<Long, String[]> findEmployeeBriefsByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Map.of();
        }
        String placeholders = String.join(",", ids.stream().map(id -> "?").toList());
        String sql = "SELECT id, code, full_name FROM employees WHERE id IN (" + placeholders + ")";
        Map<Long, String[]> map = new HashMap<>();
        jdbcTemplate.query(sql, rs -> {
            map.put(rs.getLong("id"), new String[]{rs.getString("code"), rs.getString("full_name")});
        }, ids.toArray());
        return map;
    }

    public Map<Long, AttendanceAgg> aggregateConfirmedAttendance(LocalDate from, LocalDate to) {
        String sql = """
                SELECT employee_id,
                       COALESCE(SUM(regular_minutes) FILTER (WHERE day_type = 'WORK'), 0) AS work_regular_minutes,
                       COALESCE(COUNT(*) FILTER (WHERE day_type IN ('LEAVE_PAID', 'HOLIDAY')), 0) AS paid_leave_days
                FROM attendance_records
                WHERE status = 'CONFIRMED'
                  AND work_date >= ?
                  AND work_date <= ?
                GROUP BY employee_id
                """;
        Map<Long, AttendanceAgg> result = new HashMap<>();
        jdbcTemplate.query(sql, rs -> {
            result.put(
                    rs.getLong("employee_id"),
                    new AttendanceAgg(rs.getInt("work_regular_minutes"), rs.getInt("paid_leave_days"))
            );
        }, Date.valueOf(from), Date.valueOf(to));
        return result;
    }

    public Map<Long, List<PayStrategy.OvertimeSlice>> aggregatePaidOvertime(LocalDate from, LocalDate to) {
        String sql = """
                SELECT employee_id,
                       multiplier,
                       COALESCE(SUM(minutes), 0) AS total_minutes
                FROM overtime_entries
                WHERE decision = 'PAID'
                  AND work_date >= ?
                  AND work_date <= ?
                GROUP BY employee_id, multiplier
                ORDER BY employee_id, multiplier
                """;
        Map<Long, List<PayStrategy.OvertimeSlice>> result = new HashMap<>();
        jdbcTemplate.query(sql, rs -> {
            long empId = rs.getLong("employee_id");
            BigDecimal multiplier = rs.getBigDecimal("multiplier");
            int minutes = rs.getInt("total_minutes");
            result.computeIfAbsent(empId, k -> new ArrayList<>())
                    .add(new PayStrategy.OvertimeSlice(minutes, multiplier));
        }, Date.valueOf(from), Date.valueOf(to));
        return result;
    }

    public long countPendingOvertime(LocalDate from, LocalDate to) {
        String sql = """
                SELECT COUNT(*)
                FROM overtime_entries
                WHERE decision = 'PENDING'
                  AND work_date >= ?
                  AND work_date <= ?
                """;
        Long count = jdbcTemplate.queryForObject(sql, Long.class, Date.valueOf(from), Date.valueOf(to));
        return count != null ? count : 0L;
    }

    public Map<Long, List<PayrollCalculator.ReimbursementInput>> findApprovedReimbursements(
            Long periodId,
            LocalDate from,
            LocalDate to
    ) {
        String sql = """
                SELECT id, employee_id, code, description, amount
                FROM expense_claims
                WHERE status = 'APPROVED'
                  AND (payroll_period_id = ?
                       OR (payroll_period_id IS NULL AND spent_on >= ? AND spent_on <= ?))
                ORDER BY id ASC
                """;
        Map<Long, List<PayrollCalculator.ReimbursementInput>> result = new HashMap<>();
        jdbcTemplate.query(sql, rs -> {
            long empId = rs.getLong("employee_id");
            result.computeIfAbsent(empId, k -> new ArrayList<>())
                    .add(new PayrollCalculator.ReimbursementInput(
                            rs.getLong("id"),
                            rs.getString("code"),
                            rs.getString("description"),
                            rs.getLong("amount")
                    ));
        }, periodId, Date.valueOf(from), Date.valueOf(to));
        return result;
    }

    public void attachUnlinkedApprovedExpensesToPeriod(Long periodId, LocalDate from, LocalDate to) {
        String sql = """
                UPDATE expense_claims
                SET payroll_period_id = ?, updated_at = NOW()
                WHERE status = 'APPROVED'
                  AND payroll_period_id IS NULL
                  AND spent_on >= ?
                  AND spent_on <= ?
                """;
        jdbcTemplate.update(sql, periodId, Date.valueOf(from), Date.valueOf(to));
    }
}
