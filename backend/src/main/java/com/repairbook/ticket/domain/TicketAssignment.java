package com.repairbook.ticket.domain;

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
@Table(name = "ticket_assignments")
public class TicketAssignment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "ticket_id", nullable = false)
    private Long ticketId;

    @Column(name = "employee_id", nullable = false)
    private Long employeeId;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 20)
    private AssignmentRole role;

    @Column(name = "commission_share", nullable = false, precision = 5, scale = 2)
    private BigDecimal commissionShare;

    protected TicketAssignment() {
    }

    public TicketAssignment(Long ticketId, Long employeeId, AssignmentRole role, BigDecimal commissionShare) {
        this.ticketId = ticketId;
        this.employeeId = employeeId;
        this.role = role;
        this.commissionShare = commissionShare;
    }

    public Long getId() { return id; }
    public Long getTicketId() { return ticketId; }
    public Long getEmployeeId() { return employeeId; }
    public AssignmentRole getRole() { return role; }
    public BigDecimal getCommissionShare() { return commissionShare; }
}
