package com.repairbook.expense.api;

import com.repairbook.expense.api.dto.ExpenseDetailResponse;
import com.repairbook.expense.api.dto.ExpenseSummaryResponse;
import com.repairbook.expense.application.ExpenseDetailView;
import com.repairbook.expense.application.ExpenseSummaryView;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface ExpenseClaimMapper {

    ExpenseSummaryResponse toSummaryResponse(ExpenseSummaryView view);

    @Mapping(target = "claim", source = "summary")
    ExpenseDetailResponse toDetailResponse(ExpenseDetailView view);

    ExpenseDetailResponse.AttachmentResponse toAttachmentResponse(ExpenseDetailView.AttachmentItem item);
}
