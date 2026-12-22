package com.repairbook.payroll.infrastructure;

import com.repairbook.payroll.domain.Payslip;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PayslipRepository extends JpaRepository<Payslip, Long> {

    List<Payslip> findByPeriodIdOrderByEmployeeIdAsc(Long periodId);

    Optional<Payslip> findByPeriodIdAndEmployeeId(Long periodId, Long employeeId);

    List<Payslip> findByEmployeeIdOrderByPeriodIdDesc(Long employeeId);

    void deleteByPeriodId(Long periodId);
}
