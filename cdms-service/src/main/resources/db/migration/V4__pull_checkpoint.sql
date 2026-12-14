CREATE TABLE pull_checkpoint (
    id SMALLINT PRIMARY KEY CHECK(id = 1),
    next_page_index INTEGER NOT NULL DEFAULT 0,
    run_started_at TIMESTAMPTZ,
    last_completed_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

INSERT INTO pull_checkpoint(id) VALUES (1);