package com.repairbook.ticket.infrastructure;

import com.repairbook.ticket.domain.TicketPayment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TicketPaymentRepository extends JpaRepository<TicketPayment, Long> {

    List<TicketPayment> findByTicketIdOrderByPaidAtDesc(Long ticketId);

    Optional<TicketPayment> findByIdAndTicketId(Long id, Long ticketId);
}
