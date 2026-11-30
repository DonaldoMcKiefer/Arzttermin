CREATE TABLE practice_pvs_integration (
    id UUID PRIMARY KEY,
    practice_id UUID NOT NULL,
    provider VARCHAR(40) NOT NULL,
    mode VARCHAR(20) NOT NULL,
    status VARCHAR(30) NOT NULL,
    external_practice_reference VARCHAR(160),
    requested_at TIMESTAMP WITH TIME ZONE NOT NULL,
    requested_by VARCHAR(100) NOT NULL,
    activated_at TIMESTAMP WITH TIME ZONE,
    activated_by VARCHAR(100),
    suspended_at TIMESTAMP WITH TIME ZONE,
    suspended_by VARCHAR(100),
    mode_changed_at TIMESTAMP WITH TIME ZONE,
    mode_changed_by VARCHAR(100),
    last_sync_started_at TIMESTAMP WITH TIME ZONE,
    last_sync_completed_at TIMESTAMP WITH TIME ZONE,
    last_sync_status VARCHAR(20),
    last_sync_message VARCHAR(500),
    last_successful_sync_at TIMESTAMP WITH TIME ZONE,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT fk_practice_pvs_integration_practice
        FOREIGN KEY (practice_id) REFERENCES practice (id),
    CONSTRAINT uk_practice_pvs_integration_practice UNIQUE (practice_id),
    CONSTRAINT ck_practice_pvs_integration_provider
        CHECK (provider IN ('MEDATIXX_HEALTHHUB', 'TOMEDO_PRO')),
    CONSTRAINT ck_practice_pvs_integration_mode
        CHECK (mode IN ('SIMULATION', 'LIVE')),
    CONSTRAINT ck_practice_pvs_integration_status
        CHECK (status IN ('PENDING_APPROVAL', 'ACTIVE', 'SUSPENDED')),
    CONSTRAINT ck_practice_pvs_integration_activation
        CHECK (
            (status = 'PENDING_APPROVAL' AND activated_at IS NULL AND activated_by IS NULL)
            OR
            (status IN ('ACTIVE', 'SUSPENDED') AND activated_at IS NOT NULL AND activated_by IS NOT NULL)
        ),
    CONSTRAINT ck_practice_pvs_integration_suspension
        CHECK (
            (status = 'SUSPENDED' AND suspended_at IS NOT NULL AND suspended_by IS NOT NULL)
            OR
            (status <> 'SUSPENDED' AND suspended_at IS NULL AND suspended_by IS NULL)
        ),
    CONSTRAINT ck_practice_pvs_integration_external_reference
        CHECK (
            status = 'PENDING_APPROVAL'
            OR (mode = 'SIMULATION' AND external_practice_reference = 'DEMO-' || practice_id::text)
            OR (mode = 'LIVE'
                AND NULLIF(BTRIM(external_practice_reference), '') IS NOT NULL
                AND external_practice_reference NOT LIKE 'DEMO-%')
        ),
    CONSTRAINT ck_practice_pvs_integration_last_sync_status
        CHECK (last_sync_status IS NULL OR last_sync_status IN ('RUNNING', 'SUCCEEDED', 'FAILED')),
    CONSTRAINT ck_practice_pvs_integration_last_sync_state
        CHECK (
            (last_sync_status IS NULL AND last_sync_started_at IS NULL AND last_sync_completed_at IS NULL)
            OR
            (last_sync_status = 'RUNNING' AND last_sync_started_at IS NOT NULL AND last_sync_completed_at IS NULL)
            OR
            (last_sync_status IN ('SUCCEEDED', 'FAILED')
                AND last_sync_started_at IS NOT NULL
                AND last_sync_completed_at IS NOT NULL
                AND last_sync_completed_at >= last_sync_started_at)
        ),
    CONSTRAINT ck_practice_pvs_integration_last_success
        CHECK (last_successful_sync_at IS NULL OR last_sync_started_at IS NOT NULL)
);

CREATE INDEX ix_practice_pvs_integration_status_requested
    ON practice_pvs_integration (status, requested_at, id);
CREATE INDEX ix_practice_pvs_integration_active_mode_sync
    ON practice_pvs_integration (mode, last_sync_started_at)
    WHERE status = 'ACTIVE';
CREATE UNIQUE INDEX uk_practice_pvs_integration_live_external_reference
    ON practice_pvs_integration (provider, external_practice_reference)
    WHERE mode = 'LIVE' AND external_practice_reference IS NOT NULL;

CREATE TABLE pvs_sync_run (
    id UUID PRIMARY KEY,
    integration_id UUID NOT NULL,
    trigger_type VARCHAR(30) NOT NULL,
    mode VARCHAR(20) NOT NULL,
    triggered_by VARCHAR(100) NOT NULL,
    range_from TIMESTAMP WITH TIME ZONE NOT NULL,
    range_until TIMESTAMP WITH TIME ZONE NOT NULL,
    started_at TIMESTAMP WITH TIME ZONE NOT NULL,
    completed_at TIMESTAMP WITH TIME ZONE,
    status VARCHAR(20) NOT NULL,
    discovered_count INTEGER NOT NULL DEFAULT 0,
    imported_count INTEGER NOT NULL DEFAULT 0,
    updated_count INTEGER NOT NULL DEFAULT 0,
    skipped_count INTEGER NOT NULL DEFAULT 0,
    conflict_count INTEGER NOT NULL DEFAULT 0,
    message VARCHAR(500),
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT fk_pvs_sync_run_integration
        FOREIGN KEY (integration_id) REFERENCES practice_pvs_integration (id),
    CONSTRAINT ck_pvs_sync_run_trigger
        CHECK (trigger_type IN ('INITIAL_IMPORT', 'MANUAL', 'SCHEDULED')),
    CONSTRAINT ck_pvs_sync_run_mode
        CHECK (mode IN ('SIMULATION', 'LIVE')),
    CONSTRAINT ck_pvs_sync_run_status
        CHECK (status IN ('RUNNING', 'SUCCEEDED', 'FAILED')),
    CONSTRAINT ck_pvs_sync_run_range
        CHECK (range_until > range_from),
    CONSTRAINT ck_pvs_sync_run_completion
        CHECK (
            (status = 'RUNNING' AND completed_at IS NULL)
            OR
            (status IN ('SUCCEEDED', 'FAILED') AND completed_at IS NOT NULL AND completed_at >= started_at)
        ),
    CONSTRAINT ck_pvs_sync_run_counts
        CHECK (
            discovered_count >= 0
            AND imported_count >= 0
            AND updated_count >= 0
            AND skipped_count >= 0
            AND conflict_count >= 0
            AND imported_count + updated_count + skipped_count <= discovered_count
            AND conflict_count <= skipped_count
        )
);

CREATE UNIQUE INDEX uk_pvs_sync_run_single_running
    ON pvs_sync_run (integration_id)
    WHERE status = 'RUNNING';
CREATE INDEX ix_pvs_sync_run_integration_started
    ON pvs_sync_run (integration_id, started_at DESC, id DESC);
CREATE INDEX ix_pvs_sync_run_status_started
    ON pvs_sync_run (status, started_at);

ALTER TABLE practice_appointment
    ADD COLUMN pvs_provider VARCHAR(40),
    ADD COLUMN pvs_external_appointment_id VARCHAR(160),
    ADD CONSTRAINT ck_practice_appointment_pvs_identity CHECK (
        (pvs_provider IS NULL AND pvs_external_appointment_id IS NULL)
        OR
        (pvs_provider IS NOT NULL
            AND NULLIF(BTRIM(pvs_external_appointment_id), '') IS NOT NULL)
    ),
    ADD CONSTRAINT ck_practice_appointment_pvs_provider CHECK (
        pvs_provider IS NULL
        OR pvs_provider IN ('MEDATIXX_HEALTHHUB', 'TOMEDO_PRO')
    );

CREATE UNIQUE INDEX uk_practice_appointment_pvs_identity
    ON practice_appointment (practice_id, pvs_provider, pvs_external_appointment_id)
    WHERE pvs_provider IS NOT NULL AND pvs_external_appointment_id IS NOT NULL;
