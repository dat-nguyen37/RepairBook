package com.repairbook.expense.application;

import java.time.YearMonth;
import java.util.Optional;

/**
 * Cổng giao tiếp với module payroll (SOLID - Dependency Inversion).
 * Lát cắt 4 dùng bản mặc định (chưa có bảng payroll_periods); Lát cắt 5 sẽ thay bằng bản nối thật.
 */
public interface ExpensePayrollPort {

    /**
     * Tìm hoặc mở kỳ lương của tháng duyệt. Ném BusinessException (422) nếu kỳ lương tháng đó đã chốt (LOCKED/PAID).
     */
    Optional<Long> resolveOpenPayrollPeriodId(YearMonth approvalMonth);
}
