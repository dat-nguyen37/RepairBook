package com.repairbook.employee.infrastructure;

import com.repairbook.employee.domain.PayRate;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PayRateRepository extends JpaRepository<PayRate, Long> {

    List<PayRate> findByEmployeeIdOrderByEffectiveFromDesc(Long employeeId);

    Optional<PayRate> findFirstByEmployeeIdAndEffectiveToIsNullOrderByEffectiveFromDesc(Long employeeId);
}

