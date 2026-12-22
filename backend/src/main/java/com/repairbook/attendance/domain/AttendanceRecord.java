package com.repairbook.attendance.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "attendance_records")
public class AttendanceRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "employee_id", nullable = false)
    private Long employeeId;

    @Column(name = "work_date", nullable = false)
    private LocalDate workDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "day_type", nullable = false, length = 20)
    private DayType dayType;

    @Column(name = "check_in_at")
    private Instant checkInAt;

    @Column(name = "check_out_at")
    private Instant checkOutAt;

    @Column(name = "break_minutes", nullable = false)
    private int breakMinutes;

    @Column(name = "worked_minutes", nullable = false)
    private int workedMinutes;

    @Column(name = "regular_minutes", nullable = false)
    private int regularMinutes;

    @Column(name = "overtime_minutes", nullable = false)
    private int overtimeMinutes;

    @Enumerated(EnumType.STRING)
    @Column(name = "source", nullable = false, length = 20)
    private AttendanceSource source;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private AttendanceStatus status;

    @Column(name = "request_reason")
    private String requestReason;

    @Column(name = "decided_by")
    private Long decidedBy;

    @Column(name = "decided_at")
    private Instant decidedAt;

    @Column(name = "note")
    private String note;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "created_by")
    private Long createdBy;

    @Column(name = "updated_by")
    private Long updatedBy;

    protected AttendanceRecord() {
    }

    public AttendanceRecord(
            Long employeeId,
            LocalDate workDate,
            DayType dayType,
            Instant checkInAt,
            Instant checkOutAt,
            int breakMinutes,
            AttendanceSource source,
            AttendanceStatus status,
            String requestReason,
            String note,
            Long actorId
    ) {
        Instant now = Instant.now();
        this.employeeId = employeeId;
        this.workDate = workDate;
        this.dayType = dayType;
        this.checkInAt = checkInAt;
        this.checkOutAt = checkOutAt;
        this.breakMinutes = breakMinutes;
        this.source = source;
        this.status = status;
        this.requestReason = requestReason;
        this.note = note;
        this.createdAt = now;
        this.updatedAt = now;
        this.createdBy = actorId;
        this.updatedBy = actorId;
        recalculate();
    }

    public void checkOut(Instant serverCheckOutAt, int breakMinutes, Long actorId) {
        this.checkOutAt = serverCheckOutAt;
        this.breakMinutes = breakMinutes;
        this.updatedAt = serverCheckOutAt;
        this.updatedBy = actorId;
        recalculate();
    }

    public void updateByManager(
            DayType dayType,
            Instant checkInAt,
            Instant checkOutAt,
            int breakMinutes,
            String note,
            Long actorId
    ) {
        Instant now = Instant.now();
        this.dayType = dayType;
        this.checkInAt = checkInAt;
        this.checkOutAt = checkOutAt;
        this.breakMinutes = breakMinutes;
        this.status = AttendanceStatus.CONFIRMED;
        this.note = note;
        this.decidedBy = actorId;
        this.decidedAt = now;
        this.updatedAt = now;
        this.updatedBy = actorId;
        recalculate();
    }

    public void approve(Long actorId, String note) {
        Instant now = Instant.now();
        this.status = AttendanceStatus.CONFIRMED;
        this.decidedBy = actorId;
        this.decidedAt = now;
        if (note != null) {
            this.note = note;
        }
        this.updatedAt = now;
        this.updatedBy = actorId;
        recalculate();
    }

    public void reject(Long actorId, String reason) {
        Instant now = Instant.now();
        this.status = AttendanceStatus.REJECTED;
        this.decidedBy = actorId;
        this.decidedAt = now;
        this.note = reason;
        this.updatedAt = now;
        this.updatedBy = actorId;
    }

    public void recalculate() {
        var calc = AttendanceTimeCalculator.calculate(dayType, checkInAt, checkOutAt, breakMinutes);
        this.workedMinutes = calc.workedMinutes();
        this.regularMinutes = calc.regularMinutes();
        this.overtimeMinutes = calc.overtimeMinutes();
    }

    public Long getId() { return id; }
    public Long getEmployeeId() { return employeeId; }
    public LocalDate getWorkDate() { return workDate; }
    public DayType getDayType() { return dayType; }
    public Instant getCheckInAt() { return checkInAt; }
    public Instant getCheckOutAt() { return checkOutAt; }
    public int getBreakMinutes() { return breakMinutes; }
    public int getWorkedMinutes() { return workedMinutes; }
    public int getRegularMinutes() { return regularMinutes; }
    public int getOvertimeMinutes() { return overtimeMinutes; }
    public AttendanceSource getSource() { return source; }
    public AttendanceStatus getStatus() { return status; }
    public String getRequestReason() { return requestReason; }
    public Long getDecidedBy() { return decidedBy; }
    public Instant getDecidedAt() { return decidedAt; }
    public String getNote() { return note; }
    public long getVersion() { return version; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}

