CREATE INDEX ix_user_session_audit_started_at_id
    ON user_session_audit (started_at DESC, id DESC);
