package com.repairbook.expense.infrastructure;

import com.repairbook.expense.application.ExpensePayrollPort;
import org.springframework.stereotype.Component;

import java.time.YearMonth;
import java.util.Optional;

@Component
public class DefaultExpensePayrollPort implements ExpensePayrollPort {

    @Override
    public Optional<Long> resolveOpenPayrollPeriodId(YearMonth approvalMonth) {
        return Optional.empty();
    }
}
