CREATE TABLE charges (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    contract_id   UUID          NOT NULL REFERENCES contracts (id),
    user_id       BIGINT        NOT NULL REFERENCES users (id),
    period        DATE          NOT NULL,
    amount        NUMERIC(12,2) NOT NULL,
    balance_after NUMERIC(12,2) NOT NULL,
    created_at    TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT chk_charges_amount CHECK (amount > 0),
    -- period is the first day of the billed month; one charge per contract per month
    CONSTRAINT uq_charges_contract_period UNIQUE (contract_id, period)
);

CREATE INDEX idx_charges_user_period ON charges (user_id, period DESC);
