package com.repairbook.employee.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "employees")
public class Employee {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "code", nullable = false, unique = true, length = 32)
    private String code;

    @Column(name = "full_name", nullable = false, length = 150)
    private String fullName;

    @Column(name = "phone", length = 30)
    private String phone;

    @Column(name = "position", length = 100)
    private String position;

    @Enumerated(EnumType.STRING)
    @Column(name = "employment_type", nullable = false, length = 20)
    private EmploymentType employmentType;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private EmployeeStatus status;

    @Column(name = "hired_on")
    private LocalDate hiredOn;

    @Column(name = "left_on")
    private LocalDate leftOn;

    @Column(name = "note")
    private String note;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "created_by")
    private Long createdBy;

    @Column(name = "updated_by")
    private Long updatedBy;

    protected Employee() {
    }

    public Employee(
            String code,
            String fullName,
            String phone,
            String position,
            EmploymentType employmentType,
            LocalDate hiredOn,
            String note,
            Long actorId
    ) {
        Instant now = Instant.now();
        this.code = code;
        this.fullName = fullName;
        this.phone = phone;
        this.position = position;
        this.employmentType = employmentType;
        this.status = EmployeeStatus.ACTIVE;
        this.hiredOn = hiredOn;
        this.note = note;
        this.createdAt = now;
        this.updatedAt = now;
        this.createdBy = actorId;
        this.updatedBy = actorId;
    }

    public void updateProfile(
            String fullName,
            String phone,
            String position,
            EmploymentType employmentType,
            EmployeeStatus status,
            LocalDate hiredOn,
            LocalDate leftOn,
            String note,
            Long actorId
    ) {
        if (fullName != null) {
            this.fullName = fullName;
        }
        if (phone != null) {
            this.phone = phone;
        }
        if (position != null) {
            this.position = position;
        }
        if (employmentType != null) {
            this.employmentType = employmentType;
        }
        if (status != null) {
            this.status = status;
        }
        if (hiredOn != null) {
            this.hiredOn = hiredOn;
        }
        if (leftOn != null) {
            this.leftOn = leftOn;
        } else if (this.status == EmployeeStatus.ACTIVE) {
            this.leftOn = null;
        }
        if (note != null) {
            this.note = note;
        }
        this.updatedAt = Instant.now();
        this.updatedBy = actorId;
    }

    public Long getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public String getFullName() {
        return fullName;
    }

    public String getPhone() {
        return phone;
    }

    public String getPosition() {
        return position;
    }

    public EmploymentType getEmploymentType() {
        return employmentType;
    }

    public EmployeeStatus getStatus() {
        return status;
    }

    public LocalDate getHiredOn() {
        return hiredOn;
    }

    public LocalDate getLeftOn() {
        return leftOn;
    }

    public String getNote() {
        return note;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}

