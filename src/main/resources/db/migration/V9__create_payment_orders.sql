-- One row per Privat24 (LiqPay) payment that the client has started. The row is created before the client is sent
-- to the bank, and the balance is credited only when the bank confirms the payment on the server callback.
CREATE TABLE payment_orders (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id    BIGINT        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    amount     NUMERIC(12,2) NOT NULL,
    recurring  BOOLEAN,
    status     VARCHAR(16)   NOT NULL DEFAULT 'PENDING',
    created_at TIMESTAMPTZ   NOT NULL DEFAULT now(),
    paid_at    TIMESTAMPTZ,
    CONSTRAINT chk_payment_orders_amount CHECK (amount > 0),
    CONSTRAINT chk_payment_orders_status CHECK (status IN ('PENDING', 'PAID', 'FAILED'))
);

CREATE INDEX idx_payment_orders_user ON payment_orders (user_id);
