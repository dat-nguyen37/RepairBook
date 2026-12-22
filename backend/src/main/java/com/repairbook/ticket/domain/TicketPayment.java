package com.repairbook.ticket.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "ticket_payments")
public class TicketPayment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "ticket_id", nullable = false)
    private Long ticketId;

    @Column(name = "amount", nullable = false)
    private long amount;

    @Enumerated(EnumType.STRING)
    @Column(name = "method", nullable = false, length = 20)
    private PaymentMethod method;

    @Column(name = "paid_at", nullable = false)
    private Instant paidAt;

    @Column(name = "received_by", nullable = false)
    private Long receivedBy;

    @Column(name = "note")
    private String note;

    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    @Column(name = "cancel_reason")
    private String cancelReason;

    protected TicketPayment() {
    }

    public TicketPayment(Long ticketId, long amount, PaymentMethod method, Long receivedBy, String note) {
        this.ticketId = ticketId;
        this.amount = amount;
        this.method = method;
        this.paidAt = Instant.now();
        this.receivedBy = receivedBy;
        this.note = note;
    }

    public boolean isCancelled() {
        return cancelledAt != null;
    }

    public void cancel(String reason) {
        this.cancelledAt = Instant.now();
        this.cancelReason = reason;
    }

    public Long getId() { return id; }
    public Long getTicketId() { return ticketId; }
    public long getAmount() { return amount; }
    public PaymentMethod getMethod() { return method; }
    public Instant getPaidAt() { return paidAt; }
    public Long getReceivedBy() { return receivedBy; }
    public String getNote() { return note; }
    public Instant getCancelledAt() { return cancelledAt; }
    public String getCancelReason() { return cancelReason; }
}
