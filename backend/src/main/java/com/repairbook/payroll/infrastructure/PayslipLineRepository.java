package com.repairbook.payroll.infrastructure;

import com.repairbook.payroll.domain.PayslipLine;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface PayslipLineRepository extends JpaRepository<PayslipLine, Long> {

    List<PayslipLine> findByPayslipIdOrderByIdAsc(Long payslipId);

    List<PayslipLine> findByPayslipIdInOrderByIdAsc(Collection<Long> payslipIds);
}
