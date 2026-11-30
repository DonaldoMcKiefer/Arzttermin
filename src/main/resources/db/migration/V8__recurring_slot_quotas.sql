CREATE TABLE recurring_slot_quota (
    id UUID PRIMARY KEY,
    practice_id UUID NOT NULL,
    idempotency_key UUID NOT NULL,
    specialty VARCHAR(50) NOT NULL,
    appointment_type VARCHAR(60) NOT NULL,
    weekday VARCHAR(10) NOT NULL,
    first_start_time TIME WITHOUT TIME ZONE NOT NULL,
    duration_minutes INTEGER NOT NULL,
    slots_per_occurrence INTEGER NOT NULL,
    valid_from DATE NOT NULL,
    valid_until DATE NOT NULL,
    accepts_new_patients BOOLEAN NOT NULL,
    treatment_cost_information VARCHAR(300) NOT NULL,
    status VARCHAR(20) NOT NULL,
    generated_slot_count INTEGER NOT NULL DEFAULT 0,
    skipped_slot_count INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT fk_recurring_slot_quota_practice
        FOREIGN KEY (practice_id) REFERENCES practice (id),
    CONSTRAINT uk_recurring_slot_quota_idempotency
        UNIQUE (practice_id, idempotency_key),
    CONSTRAINT ck_recurring_slot_quota_specialty CHECK (
        specialty IN (
            'DERMATOLOGY',
            'GENERAL_MEDICINE',
            'ORTHOPEDICS',
            'GYNECOLOGY',
            'OPHTHALMOLOGY',
            'ENT'
        )
    ),
    CONSTRAINT ck_recurring_slot_quota_appointment_type CHECK (
        appointment_type IN (
            'SKIN_CANCER_SCREENING',
            'CONSULTATION',
            'ACUTE',
            'CHECKUP',
            'FOLLOW_UP'
        )
    ),
    CONSTRAINT ck_recurring_slot_quota_weekday CHECK (
        weekday IN (
            'MONDAY',
            'TUESDAY',
            'WEDNESDAY',
            'THURSDAY',
            'FRIDAY',
            'SATURDAY',
            'SUNDAY'
        )
    ),
    CONSTRAINT ck_recurring_slot_quota_duration
        CHECK (duration_minutes BETWEEN 5 AND 240),
    CONSTRAINT ck_recurring_slot_quota_slots
        CHECK (slots_per_occurrence BETWEEN 1 AND 20),
    CONSTRAINT ck_recurring_slot_quota_dates CHECK (
        valid_until >= valid_from
        AND valid_until <= (valid_from + INTERVAL '3 months')::date
    ),
    CONSTRAINT ck_recurring_slot_quota_same_day CHECK (
        EXTRACT(EPOCH FROM first_start_time)
            + duration_minutes * slots_per_occurrence * 60 <= 86400
    ),
    CONSTRAINT ck_recurring_slot_quota_status
        CHECK (status IN ('ACTIVE', 'CANCELLED')),
    CONSTRAINT ck_recurring_slot_quota_counts CHECK (
        generated_slot_count >= 0 AND skipped_slot_count >= 0
    )
);

CREATE TABLE recurring_slot_quota_billing (
    recurring_quota_id UUID NOT NULL,
    billing_type VARCHAR(30) NOT NULL,
    PRIMARY KEY (recurring_quota_id, billing_type),
    CONSTRAINT fk_recurring_slot_quota_billing
        FOREIGN KEY (recurring_quota_id)
        REFERENCES recurring_slot_quota (id)
        ON DELETE CASCADE,
    CONSTRAINT ck_recurring_slot_quota_billing_type
        CHECK (billing_type IN ('STATUTORY', 'PRIVATE', 'SELF_PAY'))
);

ALTER TABLE appointment_slot
    ADD COLUMN recurring_quota_id UUID;

ALTER TABLE appointment_slot
    ADD CONSTRAINT fk_appointment_slot_recurring_quota
        FOREIGN KEY (recurring_quota_id) REFERENCES recurring_slot_quota (id);

CREATE UNIQUE INDEX uk_appointment_slot_recurring_quota_start
    ON appointment_slot (recurring_quota_id, start_at)
    WHERE recurring_quota_id IS NOT NULL;

CREATE INDEX ix_recurring_slot_quota_practice_created
    ON recurring_slot_quota (practice_id, created_at DESC);

CREATE INDEX ix_recurring_slot_quota_practice_validity
    ON recurring_slot_quota (practice_id, valid_from, valid_until);
