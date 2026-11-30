CREATE TABLE practice_location (
    id UUID PRIMARY KEY,
    practice_id UUID NOT NULL,
    name VARCHAR(160) NOT NULL,
    street VARCHAR(180) NOT NULL,
    postal_code VARCHAR(10) NOT NULL,
    city VARCHAR(120) NOT NULL,
    latitude DOUBLE PRECISION NOT NULL,
    longitude DOUBLE PRECISION NOT NULL,
    primary_location BOOLEAN NOT NULL DEFAULT FALSE,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT fk_practice_location_practice
        FOREIGN KEY (practice_id) REFERENCES practice (id),
    CONSTRAINT ck_practice_location_latitude
        CHECK (latitude BETWEEN -90 AND 90),
    CONSTRAINT ck_practice_location_longitude
        CHECK (longitude BETWEEN -180 AND 180)
);

CREATE UNIQUE INDEX uk_practice_location_name_ci
    ON practice_location (practice_id, LOWER(name));
CREATE UNIQUE INDEX uk_practice_location_primary
    ON practice_location (practice_id)
    WHERE primary_location;
CREATE INDEX ix_practice_location_practice_active
    ON practice_location (practice_id, active, name);

CREATE TABLE practice_doctor (
    id UUID PRIMARY KEY,
    practice_id UUID NOT NULL,
    display_name VARCHAR(160) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT fk_practice_doctor_practice
        FOREIGN KEY (practice_id) REFERENCES practice (id)
);

CREATE UNIQUE INDEX uk_practice_doctor_name_ci
    ON practice_doctor (practice_id, LOWER(display_name));
CREATE INDEX ix_practice_doctor_practice_active
    ON practice_doctor (practice_id, active, display_name);

CREATE TABLE practice_room (
    id UUID PRIMARY KEY,
    practice_id UUID NOT NULL,
    location_id UUID NOT NULL,
    name VARCHAR(160) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT fk_practice_room_practice
        FOREIGN KEY (practice_id) REFERENCES practice (id),
    CONSTRAINT fk_practice_room_location
        FOREIGN KEY (location_id) REFERENCES practice_location (id)
);

CREATE UNIQUE INDEX uk_practice_room_location_name_ci
    ON practice_room (location_id, LOWER(name));
CREATE INDEX ix_practice_room_practice_active
    ON practice_room (practice_id, active, name);
CREATE INDEX ix_practice_room_location_active
    ON practice_room (location_id, active, name);

ALTER TABLE appointment_slot
    ADD COLUMN location_id UUID,
    ADD COLUMN doctor_id UUID,
    ADD COLUMN room_id UUID,
    ADD CONSTRAINT fk_appointment_slot_location
        FOREIGN KEY (location_id) REFERENCES practice_location (id),
    ADD CONSTRAINT fk_appointment_slot_doctor
        FOREIGN KEY (doctor_id) REFERENCES practice_doctor (id),
    ADD CONSTRAINT fk_appointment_slot_room
        FOREIGN KEY (room_id) REFERENCES practice_room (id);

ALTER TABLE practice_appointment
    ADD COLUMN location_id UUID,
    ADD COLUMN doctor_id UUID,
    ADD COLUMN room_id UUID,
    ADD CONSTRAINT fk_practice_appointment_location
        FOREIGN KEY (location_id) REFERENCES practice_location (id),
    ADD CONSTRAINT fk_practice_appointment_doctor
        FOREIGN KEY (doctor_id) REFERENCES practice_doctor (id),
    ADD CONSTRAINT fk_practice_appointment_room
        FOREIGN KEY (room_id) REFERENCES practice_room (id);

ALTER TABLE recurring_slot_quota
    ADD COLUMN location_id UUID,
    ADD COLUMN doctor_id UUID,
    ADD COLUMN room_id UUID,
    ADD CONSTRAINT fk_recurring_slot_quota_location
        FOREIGN KEY (location_id) REFERENCES practice_location (id),
    ADD CONSTRAINT fk_recurring_slot_quota_doctor
        FOREIGN KEY (doctor_id) REFERENCES practice_doctor (id),
    ADD CONSTRAINT fk_recurring_slot_quota_room
        FOREIGN KEY (room_id) REFERENCES practice_room (id);

CREATE INDEX ix_appointment_slot_doctor_time
    ON appointment_slot (doctor_id, start_at)
    WHERE doctor_id IS NOT NULL AND status <> 'CANCELLED';
CREATE INDEX ix_appointment_slot_room_time
    ON appointment_slot (room_id, start_at)
    WHERE room_id IS NOT NULL AND status <> 'CANCELLED';
CREATE INDEX ix_practice_appointment_doctor_time
    ON practice_appointment (doctor_id, starts_at)
    WHERE doctor_id IS NOT NULL AND status = 'SCHEDULED';
CREATE INDEX ix_practice_appointment_room_time
    ON practice_appointment (room_id, starts_at)
    WHERE room_id IS NOT NULL AND status = 'SCHEDULED';
CREATE INDEX ix_recurring_slot_quota_resources
    ON recurring_slot_quota (doctor_id, room_id, valid_from, valid_until)
    WHERE status = 'ACTIVE';
