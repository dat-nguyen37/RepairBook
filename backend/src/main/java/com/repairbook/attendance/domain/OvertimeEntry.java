package com.repairbook.attendance.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "overtime_entries")
public class OvertimeEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "attendance_id", nullable = false, unique = true)
    private Long attendanceId;

    @Column(name = "employee_id", nullable = false)
    private Long employeeId;

    @Column(name = "work_date", nullable = false)
    private LocalDate workDate;

    @Column(name = "minutes", nullable = false)
    private int minutes;

    @Enumerated(EnumType.STRING)
    @Column(name = "decision", nullable = false, length = 20)
    private OvertimeDecision decision;

    @Column(name = "multiplier", precision = 4, scale = 2)
    private BigDecimal multiplier;

    @Column(name = "decided_by")
    private Long decidedBy;

    @Column(name = "decided_at")
    private Instant decidedAt;

    @Column(name = "note")
    private String note;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected OvertimeEntry() {
    }

    public OvertimeEntry(Long attendanceId, Long employeeId, LocalDate workDate, int minutes) {
        Instant now = Instant.now();
        this.attendanceId = attendanceId;
        this.employeeId = employeeId;
        this.workDate = workDate;
        this.minutes = minutes;
        this.decision = OvertimeDecision.PENDING;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public void updateMinutes(int minutes) {
        this.minutes = minutes;
        this.updatedAt = Instant.now();
    }

    public void decide(OvertimeDecision decision, BigDecimal multiplier, Long actorId, String note) {
        Instant now = Instant.now();
        this.decision = decision;
        this.multiplier = decision == OvertimeDecision.PAID ? multiplier : null;
        this.decidedBy = actorId;
        this.decidedAt = now;
        this.note = note;
        this.updatedAt = now;
    }

    public Long getId() { return id; }
    public Long getAttendanceId() { return attendanceId; }
    public Long getEmployeeId() { return employeeId; }
    public LocalDate getWorkDate() { return workDate; }
    public int getMinutes() { return minutes; }
    public OvertimeDecision getDecision() { return decision; }
    public BigDecimal getMultiplier() { return multiplier; }
    public Long getDecidedBy() { return decidedBy; }
    public Instant getDecidedAt() { return decidedAt; }
    public String getNote() { return note; }
}

