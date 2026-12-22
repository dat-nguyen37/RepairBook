package com.repairbook.payroll.infrastructure;

import com.repairbook.payroll.domain.PayrollPeriodEmployee;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PayrollPeriodEmployeeRepository
        extends JpaRepository<PayrollPeriodEmployee, PayrollPeriodEmployee.Id> {

    List<PayrollPeriodEmployee> findByIdPeriodId(Long periodId);
}
