-- Reason shown when an order is cancelled (e.g. payment declined)
ALTER TABLE orders ADD COLUMN cancel_reason VARCHAR(255);

-- Idempotency for payment.completed / payment.failed events
CREATE TABLE processed_events (
    event_id     UUID PRIMARY KEY,
    processed_at TIMESTAMPTZ NOT NULL
);
