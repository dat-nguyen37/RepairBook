package com.repairbook.ticket.api.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.time.LocalDate;

public record UpdateTicketRequest(
        @NotNull(message = "Thiếu version của phiếu để chống ghi đè đồng thời")
        Long version,

        @Size(min = 1, max = 60, message = "Loại thiết bị từ 1 đến 60 ký tự")
        String deviceType,

        @Size(max = 80, message = "Hãng thiết bị tối đa 80 ký tự")
        String deviceBrand,

        @Size(max = 80, message = "Model thiết bị tối đa 80 ký tự")
        String deviceModel,

        @Size(min = 1, max = 2000, message = "Mô tả lỗi từ 1 đến 2000 ký tự")
        String problemDescription,

        @Size(max = 500, message = "Địa chỉ sửa chữa tối đa 500 ký tự")
        String serviceAddress,

        Instant scheduledAt,
        LocalDate warrantyUntil
) {
}
