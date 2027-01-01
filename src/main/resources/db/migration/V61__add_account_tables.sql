SET LOCAL lock_timeout = '5s';

CREATE TABLE outbox (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    kind TEXT NOT NULL,
    recipient TEXT NOT NULL,
    sealed_token BYTEA,
    expires_at TIMESTAMPTZ NOT NULL,
    attempt_count BIGINT NOT NULL DEFAULT 0,
    next_attempt_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT chk_outbox_kind CHECK (kind <> ''),
    CONSTRAINT chk_outbox_recipient CHECK (recipient <> ''),
    CONSTRAINT chk_outbox_sealed_token CHECK (sealed_token IS NULL OR octet_length(sealed_token) > 0)
);
CREATE INDEX idx_outbox_due ON outbox (next_attempt_at, id);
CREATE INDEX idx_outbox_recipient_kind ON outbox (recipient, kind);

CREATE TABLE verification_token (
    token_hash TEXT PRIMARY KEY,
    email VARCHAR(255) NOT NULL,
    issued_at TIMESTAMPTZ NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    attempts INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT chk_verification_token_expires_after_issued CHECK (expires_at > issued_at),
    CONSTRAINT chk_verification_token_attempts CHECK (attempts >= 0)
);

CREATE INDEX idx_verification_token_email_issued ON verification_token (email, issued_at);
CREATE INDEX idx_verification_token_expires ON verification_token (expires_at, token_hash);

CREATE TABLE password_reset_token (
    token_hash TEXT PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES app_user (user_id) ON DELETE CASCADE,
    mail_id BIGINT,
    issued_at TIMESTAMPTZ NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    attempts INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT chk_password_reset_token_expires_after_issued CHECK (expires_at > issued_at),
    CONSTRAINT chk_password_reset_token_attempts CHECK (attempts >= 0)
);

CREATE INDEX idx_password_reset_token_user_issued ON password_reset_token (user_id, issued_at);
CREATE INDEX idx_password_reset_token_expires ON password_reset_token (expires_at, token_hash);

GRANT SELECT, INSERT, UPDATE, DELETE
    ON verification_token, password_reset_token, outbox TO betterreads_app;
GRANT USAGE, SELECT, UPDATE ON SEQUENCE outbox_id_seq TO betterreads_app;

ALTER TABLE app_user ADD CONSTRAINT chk_app_user_email_lower
    CHECK (email = lower(email)) NOT VALID;
ALTER TABLE app_user VALIDATE CONSTRAINT chk_app_user_email_lower;

CREATE FUNCTION stamp_user_update() RETURNS TRIGGER AS $$
BEGIN
    NEW.updated_at := statement_timestamp();
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER app_user_updated_at
    BEFORE UPDATE ON app_user
    FOR EACH ROW EXECUTE FUNCTION stamp_user_update();
