package com.repairbook.expense.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class ExpenseActionRequests {

    private ExpenseActionRequests() {
    }

    public record ApproveExpenseRequest(Long version) {
    }

    public record RejectExpenseRequest(
            @NotBlank(message = "Từ chối bắt buộc phải nhập lý do")
            @Size(max = 500, message = "Lý do tối đa 500 ký tự")
            String reason,
            Long version
    ) {
    }

    public record CancelExpenseRequest(Long version) {
    }
}
