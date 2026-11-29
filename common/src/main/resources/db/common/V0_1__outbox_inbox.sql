-- Shared by every service (Flyway location classpath:db/common).

CREATE TABLE outbox_event (
    id           UUID PRIMARY KEY,
    seq          BIGSERIAL    NOT NULL,
    tenant_id    UUID         NOT NULL,
    topic        VARCHAR(200) NOT NULL,
    message_key  VARCHAR(200) NOT NULL,
    event_type   VARCHAR(200) NOT NULL,
    payload      JSONB        NOT NULL,
    created_at   TIMESTAMPTZ  NOT NULL,
    published_at TIMESTAMPTZ,
    attempts     INT          NOT NULL DEFAULT 0,
    last_error   TEXT
);

CREATE UNIQUE INDEX ux_outbox_event_seq ON outbox_event (seq);
CREATE INDEX ix_outbox_event_pending ON outbox_event (seq) WHERE published_at IS NULL;
CREATE INDEX ix_outbox_event_published ON outbox_event (published_at) WHERE published_at IS NOT NULL;

CREATE TABLE inbox_message (
    consumer     VARCHAR(200) NOT NULL,
    event_id     UUID         NOT NULL,
    tenant_id    UUID         NOT NULL,
    event_type   VARCHAR(200) NOT NULL,
    processed_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    PRIMARY KEY (consumer, event_id)
);
