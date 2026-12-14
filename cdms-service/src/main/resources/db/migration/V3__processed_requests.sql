CREATE TABLE processed_requests (
    request_key  VARCHAR(128) PRIMARY KEY,
    request_type VARCHAR(16)  NOT NULL,
    processed_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);
