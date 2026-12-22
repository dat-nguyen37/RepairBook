package com.repairbook.ticket.api.dto;

import com.repairbook.ticket.domain.AssignmentRole;
import com.repairbook.ticket.domain.PaymentMethod;
import com.repairbook.ticket.domain.TicketItemType;
import com.repairbook.ticket.domain.TicketStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

public record TicketDetailResponse(
        Long id,
        String code,
        Long customerId,
        String customerName,
        String customerPhone,
        String deviceType,
        String deviceBrand,
        String deviceModel,
        String problemDescription,
        String serviceAddress,
        TicketStatus status,
        Instant scheduledAt,
        Instant completedAt,
        long laborTotal,
        long partsTotal,
        long discount,
        BigDecimal vatRate,
        long vatAmount,
        long totalAmount,
        long paidAmount,
        long debtAmount,
        LocalDate warrantyUntil,
        long version,
        Instant createdAt,
        Instant updatedAt,
        List<AssignmentDto> assignments,
        List<ItemDto> items,
        List<PaymentDto> payments,
        List<HistoryDto> history,
        Set<TicketStatus> allowedNextStatuses
) {
    public record AssignmentDto(
            Long id,
            Long employeeId,
            String employeeName,
            AssignmentRole role,
            BigDecimal commissionShare
    ) {}

    public record ItemDto(
            Long id,
            TicketItemType itemType,
            Long partId,
            String name,
            BigDecimal quantity,
            long unitPrice,
            long amount
    ) {}

    public record PaymentDto(
            Long id,
            long amount,
            PaymentMethod method,
            Instant paidAt,
            Long receivedBy,
            String note,
            Instant cancelledAt,
            String cancelReason
    ) {}

    public record HistoryDto(
            Long id,
            TicketStatus fromStatus,
            TicketStatus toStatus,
            Long changedBy,
            Instant changedAt,
            String note
    ) {}
}
