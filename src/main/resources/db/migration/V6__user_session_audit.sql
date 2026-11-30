CREATE TABLE user_session_audit (
    id UUID PRIMARY KEY,
    username VARCHAR(100),
    started_at TIMESTAMP WITH TIME ZONE NOT NULL,
    authenticated_at TIMESTAMP WITH TIME ZONE,
    last_seen_at TIMESTAMP WITH TIME ZONE NOT NULL,
    ended_at TIMESTAMP WITH TIME ZONE,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT ck_user_session_audit_identity CHECK (
        (username IS NULL AND authenticated_at IS NULL)
        OR (username IS NOT NULL AND authenticated_at IS NOT NULL)
    ),
    CONSTRAINT ck_user_session_audit_timeline CHECK (
        last_seen_at >= started_at
        AND (
            authenticated_at IS NULL
            OR (authenticated_at >= started_at AND authenticated_at <= last_seen_at)
        )
        AND (ended_at IS NULL OR ended_at >= last_seen_at)
    )
);

CREATE INDEX ix_user_session_audit_username_started_at
    ON user_session_audit (username, started_at DESC)
    WHERE username IS NOT NULL;

CREATE INDEX ix_user_session_audit_open_started_at
    ON user_session_audit (started_at DESC)
    WHERE ended_at IS NULL;
