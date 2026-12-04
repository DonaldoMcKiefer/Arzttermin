ALTER TABLE portal_user_account
    DROP CONSTRAINT ck_portal_user_account_role,
    ALTER COLUMN patient_profile_id DROP NOT NULL,
    ALTER COLUMN privacy_accepted_at DROP NOT NULL,
    ALTER COLUMN privacy_version DROP NOT NULL,
    ADD COLUMN login_version BIGINT NOT NULL DEFAULT 0,
    ADD CONSTRAINT ck_portal_user_account_role CHECK (
        (role = 'PATIENT' AND patient_profile_id IS NOT NULL)
        OR (role = 'PRACTICE' AND patient_profile_id IS NULL)
    ),
    ADD CONSTRAINT ck_portal_user_account_privacy CHECK (
        (privacy_version IS NULL AND privacy_accepted_at IS NULL AND role = 'PRACTICE' AND NOT enabled)
        OR (privacy_version IS NOT NULL AND privacy_accepted_at IS NOT NULL)
    );

CREATE TABLE practice_application (
    id UUID PRIMARY KEY,
    practice_name VARCHAR(180) NOT NULL,
    street VARCHAR(180) NOT NULL,
    postal_code VARCHAR(5) NOT NULL,
    city VARCHAR(120) NOT NULL,
    practice_phone VARCHAR(40) NOT NULL,
    applicant_name VARCHAR(160) NOT NULL,
    applicant_role VARCHAR(80) NOT NULL,
    email VARCHAR(100) NOT NULL,
    practice_fingerprint VARCHAR(64) NOT NULL,
    status VARCHAR(24) NOT NULL,
    submitted_at TIMESTAMP WITH TIME ZONE NOT NULL,
    privacy_version VARCHAR(40) NOT NULL,
    confirmation_hash VARCHAR(64) UNIQUE,
    confirmation_expires_at TIMESTAMP WITH TIME ZONE,
    confirmation_sent_at TIMESTAMP WITH TIME ZONE,
    email_confirmed_at TIMESTAMP WITH TIME ZONE,
    reviewed_at TIMESTAMP WITH TIME ZONE,
    reviewed_by VARCHAR(100),
    practice_id UUID UNIQUE REFERENCES practice (id) ON DELETE CASCADE,
    CONSTRAINT ck_practice_application_status CHECK (
        status IN ('EMAIL_UNCONFIRMED', 'PENDING_REVIEW', 'APPROVED', 'REJECTED')
    )
);

CREATE UNIQUE INDEX uk_practice_application_open_email
    ON practice_application (email) WHERE status IN ('EMAIL_UNCONFIRMED', 'PENDING_REVIEW');
CREATE UNIQUE INDEX uk_practice_application_approved_practice
    ON practice_application (practice_fingerprint) WHERE status = 'APPROVED';
CREATE INDEX ix_practice_application_queue ON practice_application (status, submitted_at);
CREATE INDEX ix_practice_application_email_fingerprint ON practice_application (email, practice_fingerprint);

CREATE TABLE practice_membership (
    id UUID PRIMARY KEY,
    practice_id UUID NOT NULL REFERENCES practice (id) ON DELETE CASCADE,
    account_id UUID NOT NULL UNIQUE REFERENCES portal_user_account (id) ON DELETE CASCADE,
    role VARCHAR(12) NOT NULL CHECK (role IN ('ADMIN', 'EMPLOYEE')),
    name VARCHAR(160) NOT NULL,
    invited_at TIMESTAMP WITH TIME ZONE NOT NULL,
    activated_at TIMESTAMP WITH TIME ZONE,
    revoked_at TIMESTAMP WITH TIME ZONE,
    invitation_hash VARCHAR(64) UNIQUE,
    invitation_expires_at TIMESTAMP WITH TIME ZONE
);

CREATE INDEX ix_practice_membership_practice ON practice_membership (practice_id, invited_at);
