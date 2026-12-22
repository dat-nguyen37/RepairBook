package com.repairbook.ticket.domain;

import com.repairbook.common.money.Money;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;

@Entity
@Table(name = "ticket_items")
public class TicketItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "ticket_id", nullable = false)
    private Long ticketId;

    @Enumerated(EnumType.STRING)
    @Column(name = "item_type", nullable = false, length = 20)
    private TicketItemType itemType;

    @Column(name = "part_id")
    private Long partId;

    @Column(name = "name", nullable = false, length = 200)
    private String name;

    @Column(name = "quantity", nullable = false, precision = 10, scale = 2)
    private BigDecimal quantity;

    @Column(name = "unit_price", nullable = false)
    private long unitPrice;

    @Column(name = "amount", nullable = false)
    private long amount;

    protected TicketItem() {
    }

    public TicketItem(
            Long ticketId,
            TicketItemType itemType,
            Long partId,
            String name,
            BigDecimal quantity,
            long unitPrice
    ) {
        this.ticketId = ticketId;
        this.itemType = itemType;
        this.partId = partId;
        this.name = name;
        this.quantity = quantity;
        this.unitPrice = unitPrice;
        this.amount = Money.of(unitPrice).multiply(quantity).amount();
    }

    public Long getId() { return id; }
    public Long getTicketId() { return ticketId; }
    public TicketItemType getItemType() { return itemType; }
    public Long getPartId() { return partId; }
    public String getName() { return name; }
    public BigDecimal getQuantity() { return quantity; }
    public long getUnitPrice() { return unitPrice; }
    public long getAmount() { return amount; }
}
