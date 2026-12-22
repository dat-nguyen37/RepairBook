-- Lát cắt 3: Chấm công và giờ làm thêm

CREATE TABLE attendance_records (
    id               BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    employee_id      BIGINT      NOT NULL REFERENCES employees (id) ON DELETE RESTRICT,
    work_date        DATE        NOT NULL,
    day_type         VARCHAR(20) NOT NULL CHECK (day_type IN ('WORK', 'LEAVE_PAID', 'LEAVE_UNPAID', 'ABSENT', 'HOLIDAY')),
    check_in_at      TIMESTAMPTZ,
    check_out_at     TIMESTAMPTZ,
    break_minutes    INT         NOT NULL DEFAULT 0 CHECK (break_minutes >= 0),
    worked_minutes   INT         NOT NULL DEFAULT 0 CHECK (worked_minutes >= 0),
    regular_minutes  INT         NOT NULL DEFAULT 0 CHECK (regular_minutes >= 0),
    overtime_minutes INT         NOT NULL DEFAULT 0 CHECK (overtime_minutes >= 0),
    source           VARCHAR(20) NOT NULL CHECK (source IN ('SELF', 'MANAGER', 'REQUEST')),
    status           VARCHAR(20) NOT NULL CHECK (status IN ('CONFIRMED', 'PENDING', 'REJECTED')),
    request_reason   TEXT,
    decided_by       BIGINT,
    decided_at       TIMESTAMPTZ,
    note             TEXT,
    version          BIGINT      NOT NULL DEFAULT 0,
    created_at       TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at       TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    created_by       BIGINT,
    updated_by       BIGINT,
    CONSTRAINT uq_attendance_employee_work_date UNIQUE (employee_id, work_date),
    CONSTRAINT chk_attendance_check_out CHECK (check_out_at IS NULL OR check_in_at IS NULL OR check_out_at > check_in_at)
);

CREATE INDEX idx_attendance_work_date_employee ON attendance_records (work_date, employee_id);
CREATE INDEX idx_attendance_pending            ON attendance_records (status, work_date) WHERE status = 'PENDING';

CREATE TABLE overtime_entries (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    attendance_id BIGINT        NOT NULL UNIQUE REFERENCES attendance_records (id) ON DELETE RESTRICT,
    employee_id   BIGINT        NOT NULL REFERENCES employees (id) ON DELETE RESTRICT,
    work_date     DATE          NOT NULL,
    minutes       INT           NOT NULL CHECK (minutes > 0),
    decision      VARCHAR(20)   NOT NULL CHECK (decision IN ('PENDING', 'PAID', 'UNPAID')),
    multiplier    NUMERIC(4, 2),
    decided_by    BIGINT,
    decided_at    TIMESTAMPTZ,
    note          TEXT,
    created_at    TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    updated_at    TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_overtime_paid_multiplier CHECK (decision <> 'PAID' OR (multiplier IS NOT NULL AND multiplier > 0))
);

CREATE INDEX idx_overtime_pending       ON overtime_entries (decision, work_date) WHERE decision = 'PENDING';
CREATE INDEX idx_overtime_employee_date ON overtime_entries (employee_id, work_date);

