CREATE TABLE portal_user_account (
    id UUID PRIMARY KEY,
    username VARCHAR(100) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    role VARCHAR(20) NOT NULL,
    enabled BOOLEAN NOT NULL,
    patient_profile_id UUID NOT NULL,
    privacy_accepted_at TIMESTAMP WITH TIME ZONE NOT NULL,
    privacy_version VARCHAR(40) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uk_portal_user_account_username UNIQUE (username),
    CONSTRAINT uk_portal_user_account_patient UNIQUE (patient_profile_id),
    CONSTRAINT fk_portal_user_account_patient
        FOREIGN KEY (patient_profile_id) REFERENCES patient_profile (id) ON DELETE CASCADE,
    CONSTRAINT ck_portal_user_account_username_normalized
        CHECK (username = lower(btrim(username))),
    CONSTRAINT ck_portal_user_account_role CHECK (role = 'PATIENT'),
    CONSTRAINT ck_portal_user_account_password_hash CHECK (length(password_hash) >= 50),
    CONSTRAINT ck_portal_user_account_privacy_version CHECK (length(btrim(privacy_version)) > 0)
);

CREATE INDEX ix_portal_user_account_created_at
    ON portal_user_account (created_at DESC);

CREATE UNIQUE INDEX uk_patient_profile_username_ignore_case
    ON patient_profile (lower(username));
