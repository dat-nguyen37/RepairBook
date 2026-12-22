package com.repairbook.ticket.api.dto;

import com.repairbook.ticket.domain.TicketStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record TransitionTicketRequest(
        @NotNull(message = "Thiếu trạng thái đích")
        TicketStatus to,

        @Size(max = 1000, message = "Ghi chú tối đa 1000 ký tự")
        String note
) {
}
