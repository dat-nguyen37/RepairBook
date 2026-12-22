-- Lát cắt 2: Khách hàng và phiếu sửa chữa

CREATE TABLE customers (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name       VARCHAR(150) NOT NULL,
    phone      VARCHAR(30),
    address    TEXT,
    note       TEXT,
    status     VARCHAR(20)  NOT NULL CHECK (status IN ('ACTIVE', 'INACTIVE')),
    created_at TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    created_by BIGINT,
    updated_by BIGINT
);

CREATE INDEX idx_customers_phone     ON customers (phone);
CREATE INDEX idx_customers_name_trgm ON customers USING gin (name gin_trgm_ops);
CREATE INDEX idx_customers_phone_trgm ON customers USING gin (phone gin_trgm_ops);

CREATE SEQUENCE ticket_code_seq START WITH 1 INCREMENT BY 1;

CREATE TABLE tickets (
    id                  BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    code                VARCHAR(32)  NOT NULL UNIQUE,
    customer_id         BIGINT       NOT NULL REFERENCES customers (id) ON DELETE RESTRICT,
    device_type         VARCHAR(60)  NOT NULL,
    device_brand        VARCHAR(80),
    device_model        VARCHAR(80),
    problem_description TEXT         NOT NULL,
    service_address     TEXT,
    status              VARCHAR(20)  NOT NULL CHECK (status IN ('NEW', 'ASSIGNED', 'IN_PROGRESS', 'COMPLETED', 'CLOSED', 'CANCELLED')),
    scheduled_at        TIMESTAMPTZ,
    completed_at        TIMESTAMPTZ,
    labor_total         BIGINT       NOT NULL DEFAULT 0 CHECK (labor_total >= 0),
    parts_total         BIGINT       NOT NULL DEFAULT 0 CHECK (parts_total >= 0),
    discount            BIGINT       NOT NULL DEFAULT 0 CHECK (discount >= 0),
    total_amount        BIGINT       NOT NULL DEFAULT 0 CHECK (total_amount >= 0),
    paid_amount         BIGINT       NOT NULL DEFAULT 0 CHECK (paid_amount >= 0),
    warranty_until      DATE,
    version             BIGINT       NOT NULL DEFAULT 0,
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    created_by          BIGINT,
    updated_by          BIGINT
);

CREATE INDEX idx_tickets_status_created     ON tickets (status, created_at DESC);
CREATE INDEX idx_tickets_customer_created   ON tickets (customer_id, created_at DESC);
CREATE INDEX idx_tickets_created            ON tickets (created_at DESC);
CREATE INDEX idx_tickets_completed_at       ON tickets (completed_at) WHERE status IN ('COMPLETED', 'CLOSED');
CREATE INDEX idx_tickets_warranty_until     ON tickets (warranty_until) WHERE warranty_until IS NOT NULL;
CREATE INDEX idx_tickets_debt_partial       ON tickets ((total_amount - paid_amount))
    WHERE status IN ('COMPLETED', 'CLOSED') AND total_amount > paid_amount;

CREATE TABLE ticket_assignments (
    id               BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    ticket_id        BIGINT        NOT NULL REFERENCES tickets (id) ON DELETE RESTRICT,
    employee_id      BIGINT        NOT NULL REFERENCES employees (id) ON DELETE RESTRICT,
    role             VARCHAR(20)   NOT NULL CHECK (role IN ('LEAD', 'HELPER')),
    commission_share NUMERIC(5, 2) NOT NULL DEFAULT 100.00 CHECK (commission_share >= 0 AND commission_share <= 100)
);

CREATE UNIQUE INDEX uq_ticket_assignments_ticket_employee ON ticket_assignments (ticket_id, employee_id);
CREATE INDEX idx_ticket_assignments_employee_ticket       ON ticket_assignments (employee_id, ticket_id);

CREATE TABLE ticket_items (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    ticket_id  BIGINT         NOT NULL REFERENCES tickets (id) ON DELETE RESTRICT,
    item_type  VARCHAR(20)    NOT NULL CHECK (item_type IN ('LABOR', 'PART')),
    part_id    BIGINT,
    name       VARCHAR(200)   NOT NULL,
    quantity   NUMERIC(10, 2) NOT NULL CHECK (quantity > 0),
    unit_price BIGINT         NOT NULL CHECK (unit_price >= 0),
    amount     BIGINT         NOT NULL CHECK (amount >= 0)
);

CREATE INDEX idx_ticket_items_ticket ON ticket_items (ticket_id);

CREATE TABLE ticket_payments (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    ticket_id     BIGINT      NOT NULL REFERENCES tickets (id) ON DELETE RESTRICT,
    amount        BIGINT      NOT NULL CHECK (amount > 0),
    method        VARCHAR(20) NOT NULL CHECK (method IN ('CASH', 'TRANSFER')),
    paid_at       TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    received_by   BIGINT      NOT NULL,
    note          TEXT,
    cancelled_at  TIMESTAMPTZ,
    cancel_reason TEXT
);

CREATE INDEX idx_ticket_payments_ticket  ON ticket_payments (ticket_id);
CREATE INDEX idx_ticket_payments_paid_at ON ticket_payments (paid_at DESC);

CREATE TABLE ticket_status_history (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    ticket_id   BIGINT      NOT NULL REFERENCES tickets (id) ON DELETE RESTRICT,
    from_status VARCHAR(20),
    to_status   VARCHAR(20) NOT NULL CHECK (to_status IN ('NEW', 'ASSIGNED', 'IN_PROGRESS', 'COMPLETED', 'CLOSED', 'CANCELLED')),
    changed_by  BIGINT      NOT NULL,
    changed_at  TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    note        TEXT
);

CREATE INDEX idx_ticket_status_history_ticket ON ticket_status_history (ticket_id, changed_at);
