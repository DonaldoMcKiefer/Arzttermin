package com.kiefer.arzttermin.service.dto;

import com.kiefer.arzttermin.domain.AppointmentType;
import com.kiefer.arzttermin.domain.Specialty;

import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

public record PracticeAppointmentCommand(
        String patientReference,
        Specialty specialty,
        AppointmentType appointmentType,
        LocalDateTime startsAt,
        int durationMinutes,
        UUID locationId,
        UUID doctorId,
        UUID roomId
) {
    public PracticeAppointmentCommand(
            String patientReference,
            Specialty specialty,
            AppointmentType appointmentType,
            LocalDateTime startsAt,
            int durationMinutes) {
        this(patientReference, specialty, appointmentType, startsAt, durationMinutes,
                null, null, null);
    }

    public PracticeAppointmentCommand {
        patientReference = patientReference == null ? "" : patientReference.trim();
        if (patientReference.isBlank()) {
            throw new IllegalArgumentException("Die Patientenreferenz darf nicht leer sein.");
        }
        if (patientReference.length() > 160) {
            throw new IllegalArgumentException("Die Patientenreferenz darf höchstens 160 Zeichen lang sein.");
        }
        Objects.requireNonNull(specialty, "specialty");
        Objects.requireNonNull(appointmentType, "appointmentType");
        Objects.requireNonNull(startsAt, "startsAt");
        if (durationMinutes < 5 || durationMinutes > 240) {
            throw new IllegalArgumentException("Die Dauer muss zwischen 5 und 240 Minuten liegen.");
        }
    }
}
