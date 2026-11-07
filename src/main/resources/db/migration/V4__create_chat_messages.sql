CREATE TABLE chat_messages (
    id           BIGSERIAL PRIMARY KEY,
    client_id    BIGINT        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    sender_role  VARCHAR(16)   NOT NULL,
    sender_id    BIGINT        REFERENCES users (id) ON DELETE SET NULL,
    body         VARCHAR(2000) NOT NULL,
    sent_at      TIMESTAMPTZ   NOT NULL DEFAULT now(),
    is_read      BOOLEAN       NOT NULL DEFAULT FALSE,
    CONSTRAINT chk_chat_sender_role CHECK (sender_role IN ('CLIENT', 'SUPPORT'))
);

CREATE INDEX idx_chat_client_sent ON chat_messages (client_id, sent_at);
