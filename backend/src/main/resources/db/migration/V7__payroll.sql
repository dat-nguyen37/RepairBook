-- Lát cắt 5: Bảng lương, kỳ lương, điều chỉnh và phiếu lương snapshot

CREATE TABLE payroll_periods (
    id                   BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    year                 INT           NOT NULL CHECK (year >= 2020 AND year <= 2100),
    month                INT           NOT NULL CHECK (month BETWEEN 1 AND 12),
    status               VARCHAR(20)   NOT NULL CHECK (status IN ('OPEN', 'LOCKED', 'PAID')),
    standard_workdays    NUMERIC(4, 1) NOT NULL CHECK (standard_workdays > 0),
    standard_hours       NUMERIC(4, 1) NOT NULL DEFAULT 8.0 CHECK (standard_hours > 0),
    extra_day_multiplier NUMERIC(4, 2) NOT NULL DEFAULT 1.00 CHECK (extra_day_multiplier > 0),
    locked_at            TIMESTAMPTZ,
    locked_by            BIGINT,
    paid_at              TIMESTAMPTZ,
    paid_by              BIGINT,
    created_at           TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    updated_at           TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    created_by           BIGINT,
    updated_by           BIGINT,
    CONSTRAINT uq_payroll_periods_year_month UNIQUE (year, month)
);

CREATE TABLE payroll_period_employees (
    period_id                  BIGINT        NOT NULL REFERENCES payroll_periods (id) ON DELETE CASCADE,
    employee_id                BIGINT        NOT NULL REFERENCES employees (id) ON DELETE RESTRICT,
    standard_workdays_override NUMERIC(4, 1) CHECK (standard_workdays_override IS NULL OR standard_workdays_override > 0),
    PRIMARY KEY (period_id, employee_id)
);

CREATE TABLE payroll_adjustments (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    period_id   BIGINT      NOT NULL REFERENCES payroll_periods (id) ON DELETE RESTRICT,
    employee_id BIGINT      NOT NULL REFERENCES employees (id) ON DELETE RESTRICT,
    type        VARCHAR(20) NOT NULL CHECK (type IN ('BONUS', 'PENALTY', 'ADVANCE')),
    amount      BIGINT      NOT NULL CHECK (amount > 0),
    reason      TEXT        NOT NULL,
    created_by  BIGINT,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_payroll_adjustments_period_employee ON payroll_adjustments (period_id, employee_id);

CREATE TABLE payslips (
    id                    BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    period_id             BIGINT        NOT NULL REFERENCES payroll_periods (id) ON DELETE RESTRICT,
    employee_id           BIGINT        NOT NULL REFERENCES employees (id) ON DELETE RESTRICT,
    pay_type              VARCHAR(20)   NOT NULL CHECK (pay_type IN ('MONTHLY', 'DAILY', 'HOURLY')),
    rate_amount           BIGINT        NOT NULL CHECK (rate_amount >= 0),
    standard_workdays     NUMERIC(4, 1) NOT NULL CHECK (standard_workdays > 0),
    regular_minutes       INT           NOT NULL DEFAULT 0 CHECK (regular_minutes >= 0),
    paid_overtime_minutes INT           NOT NULL DEFAULT 0 CHECK (paid_overtime_minutes >= 0),
    gross_amount          BIGINT        NOT NULL DEFAULT 0,
    deduction_amount      BIGINT        NOT NULL DEFAULT 0,
    net_amount            BIGINT        NOT NULL DEFAULT 0,
    status                VARCHAR(20)   NOT NULL CHECK (status IN ('LOCKED', 'PAID')),
    created_at            TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_payslips_period_employee UNIQUE (period_id, employee_id)
);

CREATE INDEX idx_payslips_employee_period ON payslips (employee_id, period_id DESC);

CREATE TABLE payslip_lines (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    payslip_id  BIGINT      NOT NULL REFERENCES payslips (id) ON DELETE CASCADE,
    line_type   VARCHAR(20) NOT NULL CHECK (line_type IN ('BASE', 'EXTRA_DAYS', 'OVERTIME', 'COMMISSION', 'BONUS', 'PENALTY', 'ADVANCE', 'REIMBURSEMENT')),
    description TEXT        NOT NULL,
    quantity    NUMERIC(10, 3),
    unit_amount BIGINT,
    amount      BIGINT      NOT NULL,
    ref_type    VARCHAR(40),
    ref_id      BIGINT
);

CREATE INDEX idx_payslip_lines_payslip ON payslip_lines (payslip_id);
CREATE INDEX idx_payslip_lines_ref     ON payslip_lines (ref_type, ref_id) WHERE ref_type IS NOT NULL;

ALTER TABLE expense_claims
    ADD CONSTRAINT fk_expense_claims_payroll_period
        FOREIGN KEY (payroll_period_id) REFERENCES payroll_periods (id) ON DELETE RESTRICT;
