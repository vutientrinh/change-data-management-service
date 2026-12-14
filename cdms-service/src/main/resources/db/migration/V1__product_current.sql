CREATE TABLE product_current (
    product_id   BIGINT       PRIMARY KEY,
    version      INTEGER      NOT NULL,
    content_hash CHAR(64)     NOT NULL,
    observed_at  TIMESTAMPTZ  NOT NULL,
    payload      JSONB        NOT NULL,
    last_source  VARCHAR(16)  NOT NULL,
    updated_at   TIMESTAMPTZ  NOT NULL DEFAULT now()
);
