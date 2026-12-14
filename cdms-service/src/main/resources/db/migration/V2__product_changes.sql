CREATE TABLE product_changes (
    id           BIGSERIAL    PRIMARY KEY,
    product_id   BIGINT       NOT NULL,
    version      INTEGER      NOT NULL,
    change_type  VARCHAR(16)  NOT NULL,
    source       VARCHAR(16)  NOT NULL,
    content_hash CHAR(64)     NOT NULL,
    observed_at  TIMESTAMPTZ  NOT NULL,
    payload      JSONB        NOT NULL,
    received_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uq_product_changes_version UNIQUE (product_id, version)
);

CREATE INDEX idx_product_changes_received_at ON product_changes (received_at);
