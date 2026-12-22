package com.repairbook.ticket.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.time.LocalDate;

public record CreateTicketRequest(
        @NotNull(message = "Vui lòng chọn khách hàng")
        Long customerId,

        @NotBlank(message = "Loại thiết bị không được để trống")
        @Size(max = 60, message = "Loại thiết bị tối đa 60 ký tự")
        String deviceType,

        @Size(max = 80, message = "Hãng thiết bị tối đa 80 ký tự")
        String deviceBrand,

        @Size(max = 80, message = "Model thiết bị tối đa 80 ký tự")
        String deviceModel,

        @NotBlank(message = "Mô tả lỗi không được để trống")
        @Size(max = 2000, message = "Mô tả lỗi tối đa 2000 ký tự")
        String problemDescription,

        @Size(max = 500, message = "Địa chỉ sửa chữa tối đa 500 ký tự")
        String serviceAddress,

        Instant scheduledAt,
        LocalDate warrantyUntil
) {
}
