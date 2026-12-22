package com.repairbook.ticket.api.dto;

import com.repairbook.ticket.domain.TicketItemType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

public record ReplaceTicketItemsRequest(
        @NotNull(message = "Danh sách dòng chi tiết không được null")
        List<@Valid TicketItemPayload> items,

        @Min(value = 0, message = "Giảm giá không được âm")
        Long discount,

        @DecimalMin(value = "0.00", message = "Thuế VAT không được âm")
        @DecimalMax(value = "100.00", message = "Thuế VAT tối đa 100%")
        BigDecimal vatRate
) {
    public record TicketItemPayload(
            @NotNull(message = "Thiếu loại dòng")
            TicketItemType itemType,

            Long partId,

            @NotBlank(message = "Tên hạng mục không được để trống")
            @Size(max = 200, message = "Tên hạng mục tối đa 200 ký tự")
            String name,

            @NotNull(message = "Thiếu số lượng")
            @DecimalMin(value = "0.01", message = "Số lượng phải lớn hơn 0")
            BigDecimal quantity,

            @NotNull(message = "Thiếu đơn giá")
            @Min(value = 0, message = "Đơn giá không được âm")
            Long unitPrice
    ) {}
}
