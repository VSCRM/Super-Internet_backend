CREATE TABLE users (
    id                  BIGSERIAL PRIMARY KEY,
    email               VARCHAR(255)  NOT NULL,
    password_hash       VARCHAR(100),
    role                VARCHAR(16)   NOT NULL,
    google_id           VARCHAR(64),
    phone               VARCHAR(16),
    fio                 VARCHAR(255),
    name                VARCHAR(255),
    balance             NUMERIC(12,2) NOT NULL DEFAULT 0,
    last_payment_date   TIMESTAMPTZ,
    is_recurring        BOOLEAN       NOT NULL DEFAULT FALSE,
    unread_messages     INTEGER       NOT NULL DEFAULT 0,
    equipment_status    VARCHAR(16),
    connection_approved BOOLEAN       NOT NULL DEFAULT FALSE,
    created_at          TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT chk_users_role CHECK (role IN ('CLIENT', 'SUPPORT', 'ADMIN')),
    CONSTRAINT chk_users_equipment_status
        CHECK (equipment_status IS NULL OR equipment_status IN ('ONLINE', 'OFFLINE', 'PENDING')),
    CONSTRAINT chk_users_unread CHECK (unread_messages >= 0)
);

CREATE UNIQUE INDEX uq_users_email_lower ON users (lower(email));
CREATE UNIQUE INDEX uq_users_google_id ON users (google_id) WHERE google_id IS NOT NULL;
