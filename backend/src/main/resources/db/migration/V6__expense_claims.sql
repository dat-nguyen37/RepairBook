-- Lát cắt 4: Hoàn ứng chi tiêu có ảnh hóa đơn

CREATE SEQUENCE expense_claim_code_seq START WITH 1 INCREMENT BY 1;

CREATE TABLE expense_claims (
    id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    code              VARCHAR(30) NOT NULL UNIQUE,
    employee_id       BIGINT      NOT NULL REFERENCES employees (id) ON DELETE RESTRICT,
    ticket_id         BIGINT      REFERENCES tickets (id) ON DELETE RESTRICT,
    description       TEXT        NOT NULL,
    amount            BIGINT      NOT NULL CHECK (amount > 0),
    spent_on          DATE        NOT NULL,
    status            VARCHAR(20) NOT NULL CHECK (status IN ('SUBMITTED', 'APPROVED', 'REJECTED', 'CANCELLED')),
    source            VARCHAR(20) NOT NULL CHECK (source IN ('SELF', 'MANAGER')),
    submitted_by      BIGINT      NOT NULL,
    decided_by        BIGINT,
    decided_at        TIMESTAMPTZ,
    reject_reason     TEXT,
    payroll_period_id BIGINT,
    version           BIGINT      NOT NULL DEFAULT 0,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    created_by        BIGINT,
    updated_by        BIGINT,
    CONSTRAINT chk_expense_rejected_reason CHECK (status <> 'REJECTED' OR (reject_reason IS NOT NULL AND length(trim(reject_reason)) > 0)),
    CONSTRAINT chk_expense_approved_decider CHECK (status <> 'APPROVED' OR decided_by IS NOT NULL)
);

CREATE INDEX idx_expense_claims_status_created   ON expense_claims (status, created_at DESC);
CREATE INDEX idx_expense_claims_submitted_queue  ON expense_claims (created_at) WHERE status = 'SUBMITTED';
CREATE INDEX idx_expense_claims_employee_created ON expense_claims (employee_id, created_at DESC);
CREATE INDEX idx_expense_claims_payroll_period   ON expense_claims (payroll_period_id) WHERE payroll_period_id IS NOT NULL;
CREATE INDEX idx_expense_claims_ticket           ON expense_claims (ticket_id) WHERE ticket_id IS NOT NULL;

CREATE TABLE expense_attachments (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    claim_id      BIGINT       NOT NULL REFERENCES expense_claims (id) ON DELETE RESTRICT,
    storage_key   VARCHAR(255) NOT NULL,
    original_name VARCHAR(255) NOT NULL,
    content_type  VARCHAR(100) NOT NULL,
    size_bytes    BIGINT       NOT NULL CHECK (size_bytes > 0),
    thumbnail_key VARCHAR(255),
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_expense_attachments_claim ON expense_attachments (claim_id);
