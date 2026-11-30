package com.kiefer.arzttermin.service.pvs;

import com.kiefer.arzttermin.domain.AppointmentType;
import com.kiefer.arzttermin.domain.Specialty;

import java.time.Instant;
import java.util.Objects;

/**
 * Minimal provider-neutral appointment representation.
 *
 * <p>No patient name, contact information or medical note is accepted. The external id
 * must be an opaque technical appointment identifier and is never rendered in the UI.</p>
 */
public record PvsAppointmentSnapshot(
        String externalAppointmentId,
        Instant startsAt,
        int durationMinutes,
        Specialty specialty,
        AppointmentType appointmentType,
        PvsAppointmentStatus status) {

    private static final int EXTERNAL_ID_MAX_LENGTH = 160;

    public PvsAppointmentSnapshot {
        externalAppointmentId = requireExternalId(externalAppointmentId);
        Objects.requireNonNull(startsAt, "startsAt");
        if (durationMinutes < 5 || durationMinutes > 240) {
            throw new IllegalArgumentException("durationMinutes must be between 5 and 240");
        }
        Objects.requireNonNull(specialty, "specialty");
        Objects.requireNonNull(appointmentType, "appointmentType");
        Objects.requireNonNull(status, "status");
    }

    private static String requireExternalId(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("externalAppointmentId must not be blank");
        }
        String normalized = value.trim();
        if (normalized.length() > EXTERNAL_ID_MAX_LENGTH) {
            throw new IllegalArgumentException(
                    "externalAppointmentId must not exceed " + EXTERNAL_ID_MAX_LENGTH + " characters");
        }
        return normalized;
    }
}
