package com.repairbook.ticket.application;

import com.repairbook.ticket.domain.AssignmentRole;
import com.repairbook.ticket.domain.PaymentMethod;
import com.repairbook.ticket.domain.Ticket;
import com.repairbook.ticket.domain.TicketItem;
import com.repairbook.ticket.domain.TicketPayment;
import com.repairbook.ticket.domain.TicketStatus;
import com.repairbook.ticket.domain.TicketStatusHistory;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

public record TicketDetailView(
        Ticket ticket,
        String customerName,
        String customerPhone,
        List<AssignmentView> assignments,
        List<TicketItem> items,
        List<TicketPayment> payments,
        List<TicketStatusHistory> history,
        Set<TicketStatus> allowedNextStatuses
) {
    public record AssignmentView(
            Long id,
            Long employeeId,
            String employeeName,
            AssignmentRole role,
            BigDecimal commissionShare
    ) {}

    public record AssignmentInput(Long employeeId, AssignmentRole role, BigDecimal commissionShare) {}

    public record ItemInput(
            com.repairbook.ticket.domain.TicketItemType itemType,
            Long partId,
            String name,
            BigDecimal quantity,
            long unitPrice
    ) {}

    public record PaymentInput(long amount, PaymentMethod method, String note) {}
}
