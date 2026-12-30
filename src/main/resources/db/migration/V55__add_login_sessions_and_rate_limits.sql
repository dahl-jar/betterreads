SET LOCAL lock_timeout = '5s';

CREATE TABLE rate_limit_bucket (
    bucket_key       TEXT CONSTRAINT rate_limit_bucket_pkey PRIMARY KEY,
    taken_at_ns      NUMERIC NOT NULL,
    debt             NUMERIC NOT NULL,
    debt_divisor     NUMERIC NOT NULL,
    refill_tokens    BIGINT NOT NULL,
    refill_period_ns BIGINT NOT NULL,
    full_at_ns       NUMERIC GENERATED ALWAYS AS (
        taken_at_ns + DIV(debt * refill_period_ns + debt_divisor * refill_tokens - 1, debt_divisor * refill_tokens)
    ) STORED NOT NULL,
    CONSTRAINT chk_rate_limit_bucket_debt CHECK (debt > 0),
    CONSTRAINT chk_rate_limit_bucket_debt_divisor CHECK (debt_divisor > 0),
    CONSTRAINT chk_rate_limit_bucket_refill CHECK (refill_tokens > 0),
    CONSTRAINT chk_rate_limit_bucket_period CHECK (refill_period_ns > 0)
);

CREATE INDEX idx_rate_limit_bucket_full
    ON rate_limit_bucket (full_at_ns, bucket_key);

TRUNCATE refresh_token;

ALTER TABLE refresh_token
    ADD COLUMN session_id UUID NOT NULL DEFAULT gen_random_uuid(),
    ADD COLUMN session_expires_at TIMESTAMPTZ;

CREATE INDEX idx_refresh_token_session_id_user_id
    ON refresh_token (session_id, user_id)
    WHERE revoked_at IS NULL AND replaced_by IS NULL;

ALTER TABLE refresh_token
    ADD CONSTRAINT chk_refresh_token_session_expiry
        CHECK (expires_at <= session_expires_at);

CREATE INDEX idx_refresh_token_replaced_by
    ON refresh_token (replaced_by)
    WHERE replaced_by IS NOT NULL;

CREATE INDEX idx_refresh_token_user
    ON refresh_token (user_id);

ALTER TABLE refresh_token
    DROP CONSTRAINT refresh_token_replaced_by_fkey;

ALTER TABLE refresh_token
    ADD CONSTRAINT refresh_token_replaced_by_fkey
        FOREIGN KEY (replaced_by) REFERENCES refresh_token(refresh_token_id) ON DELETE NO ACTION;
