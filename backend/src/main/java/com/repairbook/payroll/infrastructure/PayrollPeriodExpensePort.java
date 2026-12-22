package com.repairbook.payroll.infrastructure;

import com.repairbook.common.error.BusinessException;
import com.repairbook.expense.application.ExpensePayrollPort;
import com.repairbook.payroll.domain.PayrollPeriod;
import com.repairbook.payroll.domain.PayrollPeriodStatus;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.Optional;

/**
 * Cài đặt thật của ExpensePayrollPort khi module payroll hoạt động (Lát cắt 5):
 * - Nếu kỳ lương tháng duyệt đã LOCKED/PAID -> chặn 422 PAYROLL_PERIOD_LOCKED.
 * - Nếu chưa có kỳ lương tháng duyệt -> tự mở kỳ OPEN với công chuẩn mặc định 26.
 */
@Component
@Primary
public class PayrollPeriodExpensePort implements ExpensePayrollPort {

    private final PayrollPeriodRepository periodRepository;

    public PayrollPeriodExpensePort(PayrollPeriodRepository periodRepository) {
        this.periodRepository = periodRepository;
    }

    @Override
    public Optional<Long> resolveOpenPayrollPeriodId(YearMonth approvalMonth) {
        PayrollPeriod period = periodRepository.findByYearAndMonth(approvalMonth.getYear(), approvalMonth.getMonthValue())
                .orElseGet(() -> periodRepository.saveAndFlush(new PayrollPeriod(
                        approvalMonth.getYear(),
                        approvalMonth.getMonthValue(),
                        BigDecimal.valueOf(26.0),
                        BigDecimal.valueOf(8.0),
                        BigDecimal.ONE,
                        null
                )));

        if (period.getStatus() != PayrollPeriodStatus.OPEN) {
            throw new BusinessException(
                    "PAYROLL_PERIOD_LOCKED",
                    "Kỳ lương tháng " + approvalMonth.getMonthValue() + "/" + approvalMonth.getYear()
                            + " đã chốt nên không thể duyệt hoàn ứng vào kỳ này.",
                    HttpStatus.UNPROCESSABLE_ENTITY
            );
        }
        return Optional.of(period.getId());
    }
}
