package com.repairbook.ticket.infrastructure;

import com.repairbook.ticket.domain.TicketAssignment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TicketAssignmentRepository extends JpaRepository<TicketAssignment, Long> {

    List<TicketAssignment> findByTicketIdOrderByIdAsc(Long ticketId);

    boolean existsByTicketIdAndEmployeeId(Long ticketId, Long employeeId);

    void deleteByTicketId(Long ticketId);
}
