package com.repairbook.payroll.infrastructure;

import com.repairbook.payroll.domain.PayrollAdjustment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PayrollAdjustmentRepository extends JpaRepository<PayrollAdjustment, Long> {

    List<PayrollAdjustment> findByPeriodIdOrderByIdAsc(Long periodId);

    List<PayrollAdjustment> findByPeriodIdAndEmployeeIdOrderByIdAsc(Long periodId, Long employeeId);
}
