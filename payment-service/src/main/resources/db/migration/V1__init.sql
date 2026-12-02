CREATE TABLE payments (
    id             UUID PRIMARY KEY,
    order_id       UUID          NOT NULL UNIQUE,
    amount         NUMERIC(12,2) NOT NULL,
    status         VARCHAR(20)   NOT NULL,
    failure_reason VARCHAR(255),
    created_at     TIMESTAMPTZ   NOT NULL
);

-- Idempotency: one row per order.created event already handled
CREATE TABLE processed_events (
    event_id     UUID PRIMARY KEY,
    processed_at TIMESTAMPTZ NOT NULL
);

-- Transactional outbox for payment.completed / payment.failed
CREATE TABLE outbox_events (
    id           UUID PRIMARY KEY,
    aggregate_id UUID         NOT NULL,
    event_type   VARCHAR(100) NOT NULL,
    payload      TEXT         NOT NULL,
    created_at   TIMESTAMPTZ  NOT NULL,
    published    BOOLEAN      NOT NULL DEFAULT FALSE,
    published_at TIMESTAMPTZ
);

CREATE INDEX idx_outbox_unpublished ON outbox_events (created_at) WHERE published = FALSE;
