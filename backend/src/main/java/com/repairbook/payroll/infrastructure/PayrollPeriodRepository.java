package com.repairbook.payroll.infrastructure;

import com.repairbook.payroll.domain.PayrollPeriod;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface PayrollPeriodRepository extends JpaRepository<PayrollPeriod, Long> {

    Optional<PayrollPeriod> findByYearAndMonth(int year, int month);

    Page<PayrollPeriod> findAllByOrderByYearDescMonthDesc(Pageable pageable);

    @Query(value = "SELECT pg_advisory_xact_lock(:lockKey)", nativeQuery = true)
    void acquireAdvisoryLock(@Param("lockKey") long lockKey);
}
