package com.repairbook.ticket.api.dto;

import com.repairbook.ticket.domain.PaymentMethod;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreatePaymentRequest(
        @NotNull(message = "Thiếu số tiền thu")
        @Min(value = 1, message = "Số tiền thu phải lớn hơn 0 đồng")
        Long amount,

        @NotNull(message = "Thiếu phương thức thanh toán")
        PaymentMethod method,

        @Size(max = 500, message = "Ghi chú tối đa 500 ký tự")
        String note
) {
    public record CancelPaymentRequest(
            @NotBlank(message = "Hủy khoản thu bắt buộc phải nhập lý do")
            @Size(max = 500, message = "Lý do tối đa 500 ký tự")
            String reason
    ) {}
}
