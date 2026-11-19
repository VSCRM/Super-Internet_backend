CREATE TABLE payments (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id        BIGINT        NOT NULL REFERENCES users (id),
    amount         NUMERIC(12,2) NOT NULL,
    balance_after  NUMERIC(12,2) NOT NULL,
    gateway        VARCHAR(16)   NOT NULL,
    transaction_id VARCHAR(64)   NOT NULL UNIQUE,
    created_at     TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT chk_payments_amount  CHECK (amount > 0),
    CONSTRAINT chk_payments_gateway CHECK (gateway IN ('MOCK', 'PRIVATBANK'))
);

CREATE INDEX idx_payments_user_created ON payments (user_id, created_at DESC);

-- The balance can never go negative, even if application code is wrong
ALTER TABLE users ADD CONSTRAINT chk_users_balance CHECK (balance >= 0);
