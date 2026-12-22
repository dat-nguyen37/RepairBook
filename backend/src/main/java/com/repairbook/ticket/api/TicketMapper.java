package com.repairbook.ticket.api;

import com.repairbook.ticket.api.dto.TicketDetailResponse;
import com.repairbook.ticket.api.dto.TicketSummaryResponse;
import com.repairbook.ticket.application.TicketDetailView;
import com.repairbook.ticket.application.TicketSummaryView;
import com.repairbook.ticket.domain.TicketItem;
import com.repairbook.ticket.domain.TicketPayment;
import com.repairbook.ticket.domain.TicketStatusHistory;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface TicketMapper {

    TicketSummaryResponse toSummaryResponse(TicketSummaryView view);

    TicketDetailResponse.AssignmentDto toAssignmentDto(TicketDetailView.AssignmentView view);

    TicketDetailResponse.ItemDto toItemDto(TicketItem item);

    TicketDetailResponse.PaymentDto toPaymentDto(TicketPayment payment);

    TicketDetailResponse.HistoryDto toHistoryDto(TicketStatusHistory history);

    default TicketDetailResponse toDetailResponse(TicketDetailView view) {
        var t = view.ticket();
        return new TicketDetailResponse(
                t.getId(),
                t.getCode(),
                t.getCustomerId(),
                view.customerName(),
                view.customerPhone(),
                t.getDeviceType(),
                t.getDeviceBrand(),
                t.getDeviceModel(),
                t.getProblemDescription(),
                t.getServiceAddress(),
                t.getStatus(),
                t.getScheduledAt(),
                t.getCompletedAt(),
                t.getLaborTotal(),
                t.getPartsTotal(),
                t.getDiscount(),
                t.getVatRate(),
                t.getVatAmount(),
                t.getTotalAmount(),
                t.getPaidAmount(),
                t.debtAmount(),
                t.getWarrantyUntil(),
                t.getVersion(),
                t.getCreatedAt(),
                t.getUpdatedAt(),
                view.assignments().stream().map(this::toAssignmentDto).toList(),
                view.items().stream().map(this::toItemDto).toList(),
                view.payments().stream().map(this::toPaymentDto).toList(),
                view.history().stream().map(this::toHistoryDto).toList(),
                view.allowedNextStatuses()
        );
    }
}
