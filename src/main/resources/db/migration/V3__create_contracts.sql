CREATE TABLE contracts (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id       BIGINT       NOT NULL UNIQUE REFERENCES users (id) ON DELETE CASCADE,
    fio           VARCHAR(255) NOT NULL,
    phone         VARCHAR(16)  NOT NULL,
    email         VARCHAR(255) NOT NULL,
    address       VARCHAR(500) NOT NULL,
    service_type  VARCHAR(16)  NOT NULL,
    equipment_id  VARCHAR(32)  NOT NULL UNIQUE,
    status        VARCHAR(16)  NOT NULL DEFAULT 'PENDING',
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT chk_contracts_service CHECK (service_type IN ('INTERNET', 'INTERNET_TV')),
    CONSTRAINT chk_contracts_status  CHECK (status IN ('PENDING', 'ACTIVE', 'DEBT'))
);
