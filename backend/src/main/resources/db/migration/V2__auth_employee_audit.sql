-- Lát cắt 1: Tài khoản, nhân viên, lịch sử mức lương và nhật ký hoạt động

CREATE TABLE employees (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    code            VARCHAR(32)  NOT NULL UNIQUE,
    full_name       VARCHAR(150) NOT NULL,
    phone           VARCHAR(30),
    position        VARCHAR(100),
    employment_type VARCHAR(20)  NOT NULL CHECK (employment_type IN ('OFFICIAL', 'SEASONAL')),
    status          VARCHAR(20)  NOT NULL CHECK (status IN ('ACTIVE', 'INACTIVE')),
    hired_on        DATE,
    left_on         DATE,
    note            TEXT,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    created_by      BIGINT,
    updated_by      BIGINT,
    CONSTRAINT chk_employees_dates CHECK (left_on IS NULL OR hired_on IS NULL OR left_on >= hired_on)
);

CREATE INDEX idx_employees_status_full_name ON employees (status, full_name);
CREATE INDEX idx_employees_full_name_trgm   ON employees USING gin (full_name gin_trgm_ops);
CREATE INDEX idx_employees_phone_trgm       ON employees USING gin (phone gin_trgm_ops);

CREATE TABLE users (
    id                 BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    username           VARCHAR(64)  NOT NULL,
    password_hash      VARCHAR(255) NOT NULL,
    role               VARCHAR(20)  NOT NULL CHECK (role IN ('OWNER', 'MANAGER', 'EMPLOYEE')),
    status             VARCHAR(20)  NOT NULL CHECK (status IN ('ACTIVE', 'LOCKED')),
    employee_id        BIGINT       REFERENCES employees (id) ON DELETE RESTRICT,
    failed_login_count INT          NOT NULL DEFAULT 0 CHECK (failed_login_count >= 0),
    locked_until       TIMESTAMPTZ,
    last_login_at      TIMESTAMPTZ,
    created_at         TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at         TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    created_by         BIGINT,
    updated_by         BIGINT
);

CREATE UNIQUE INDEX uq_users_username_lower ON users (lower(username));
CREATE UNIQUE INDEX uq_users_employee_id    ON users (employee_id) WHERE employee_id IS NOT NULL;

CREATE TABLE refresh_tokens (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id     BIGINT      NOT NULL REFERENCES users (id) ON DELETE RESTRICT,
    token_hash  VARCHAR(64) NOT NULL UNIQUE,
    expires_at  TIMESTAMPTZ NOT NULL,
    revoked_at  TIMESTAMPTZ,
    replaced_by BIGINT      REFERENCES refresh_tokens (id) ON DELETE RESTRICT,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_refresh_tokens_active_user ON refresh_tokens (user_id) WHERE revoked_at IS NULL;

CREATE TABLE pay_rates (
    id             BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    employee_id    BIGINT      NOT NULL REFERENCES employees (id) ON DELETE RESTRICT,
    pay_type       VARCHAR(20) NOT NULL CHECK (pay_type IN ('MONTHLY', 'DAILY', 'HOURLY')),
    amount         BIGINT      NOT NULL CHECK (amount > 0),
    effective_from DATE        NOT NULL,
    effective_to   DATE,
    created_at     TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    created_by     BIGINT,
    CONSTRAINT chk_pay_rates_dates CHECK (effective_to IS NULL OR effective_to >= effective_from),
    CONSTRAINT excl_pay_rates_no_overlap EXCLUDE USING gist (
        employee_id WITH =,
        daterange(effective_from, effective_to, '[]') WITH &&
    )
);

CREATE INDEX idx_pay_rates_employee_effective ON pay_rates (employee_id, effective_from DESC);

CREATE TABLE audit_logs (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    actor_id    BIGINT,
    action      VARCHAR(64) NOT NULL,
    entity_type VARCHAR(64) NOT NULL,
    entity_id   BIGINT,
    before_json JSONB,
    after_json  JSONB,
    reason      TEXT,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_audit_logs_entity  ON audit_logs (entity_type, entity_id, created_at DESC);
CREATE INDEX idx_audit_logs_actor   ON audit_logs (actor_id, created_at DESC);
CREATE INDEX idx_audit_logs_created ON audit_logs (created_at DESC, id DESC);

