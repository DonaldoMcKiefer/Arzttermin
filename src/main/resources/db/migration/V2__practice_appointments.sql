CREATE TABLE practice_appointment (
    id UUID PRIMARY KEY,
    practice_id UUID NOT NULL,
    patient_reference VARCHAR(160) NOT NULL,
    specialty VARCHAR(50) NOT NULL,
    appointment_type VARCHAR(60) NOT NULL,
    starts_at TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    duration_minutes INTEGER NOT NULL,
    status VARCHAR(30) NOT NULL,
    released_slot_id UUID,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT fk_practice_appointment_practice
        FOREIGN KEY (practice_id) REFERENCES practice (id),
    CONSTRAINT fk_practice_appointment_released_slot
        FOREIGN KEY (released_slot_id) REFERENCES appointment_slot (id),
    CONSTRAINT uk_practice_appointment_released_slot UNIQUE (released_slot_id),
    CONSTRAINT ck_practice_appointment_duration CHECK (duration_minutes BETWEEN 5 AND 240),
    CONSTRAINT ck_practice_appointment_status CHECK (status IN ('SCHEDULED', 'CANCELLED', 'RELEASED')),
    CONSTRAINT ck_practice_appointment_release_consistency CHECK (
        (status = 'RELEASED' AND released_slot_id IS NOT NULL)
        OR (status IN ('SCHEDULED', 'CANCELLED') AND released_slot_id IS NULL)
    )
);

CREATE INDEX ix_practice_appointment_practice_start
    ON practice_appointment (practice_id, starts_at ASC);
