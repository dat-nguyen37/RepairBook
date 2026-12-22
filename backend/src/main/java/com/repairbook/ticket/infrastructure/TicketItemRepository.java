package com.repairbook.ticket.infrastructure;

import com.repairbook.ticket.domain.TicketItem;
import com.repairbook.ticket.domain.TicketItemType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TicketItemRepository extends JpaRepository<TicketItem, Long> {

    List<TicketItem> findByTicketIdOrderByIdAsc(Long ticketId);

    void deleteByTicketId(Long ticketId);

    void deleteByTicketIdAndItemType(Long ticketId, TicketItemType itemType);
}
