package com.repairbook.expense.infrastructure;

import com.repairbook.expense.domain.ExpenseAttachment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ExpenseAttachmentRepository extends JpaRepository<ExpenseAttachment, Long> {

    List<ExpenseAttachment> findByClaimIdOrderByIdAsc(Long claimId);

    Optional<ExpenseAttachment> findByIdAndClaimId(Long id, Long claimId);
}
