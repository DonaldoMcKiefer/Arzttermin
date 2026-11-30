package com.kiefer.arzttermin.service.dto;

import com.kiefer.arzttermin.domain.AppointmentType;
import com.kiefer.arzttermin.domain.BillingType;
import com.kiefer.arzttermin.domain.Specialty;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

public record RecurringSlotQuotaCommand(
        UUID idempotencyKey,
        Specialty specialty,
        AppointmentType appointmentType,
        DayOfWeek weekday,
        LocalTime firstStartTime,
        int durationMinutes,
        int slotsPerOccurrence,
        LocalDate validFrom,
        LocalDate validUntil,
        Set<BillingType> acceptedBillingTypes,
        boolean acceptsNewPatients,
        String treatmentCostInformation,
        UUID locationId,
        UUID doctorId,
        UUID roomId
) {
    public RecurringSlotQuotaCommand(
            UUID idempotencyKey,
            Specialty specialty,
            AppointmentType appointmentType,
            DayOfWeek weekday,
            LocalTime firstStartTime,
            int durationMinutes,
            int slotsPerOccurrence,
            LocalDate validFrom,
            LocalDate validUntil,
            Set<BillingType> acceptedBillingTypes,
            boolean acceptsNewPatients,
            String treatmentCostInformation) {
        this(idempotencyKey, specialty, appointmentType, weekday, firstStartTime,
                durationMinutes, slotsPerOccurrence, validFrom, validUntil,
                acceptedBillingTypes, acceptsNewPatients, treatmentCostInformation,
                null, null, null);
    }

    public RecurringSlotQuotaCommand {
        Objects.requireNonNull(idempotencyKey, "idempotencyKey");
        Objects.requireNonNull(specialty, "specialty");
        Objects.requireNonNull(appointmentType, "appointmentType");
        Objects.requireNonNull(weekday, "weekday");
        Objects.requireNonNull(firstStartTime, "firstStartTime");
        firstStartTime = firstStartTime.withSecond(0).withNano(0);
        Objects.requireNonNull(validFrom, "validFrom");
        Objects.requireNonNull(validUntil, "validUntil");
        if (durationMinutes < 5 || durationMinutes > 240) {
            throw new IllegalArgumentException("Die Dauer muss zwischen 5 und 240 Minuten liegen.");
        }
        if (slotsPerOccurrence < 1 || slotsPerOccurrence > 20) {
            throw new IllegalArgumentException("Das Kontingent muss zwischen 1 und 20 Terminen liegen.");
        }
        if (validUntil.isBefore(validFrom)) {
            throw new IllegalArgumentException("Das Enddatum darf nicht vor dem Startdatum liegen.");
        }
        if (validUntil.isAfter(validFrom.plusMonths(3))) {
            throw new IllegalArgumentException("Ein Regelkontingent darf höchstens drei Monate umfassen.");
        }
        long endSecond = firstStartTime.toSecondOfDay()
                + (long) durationMinutes * 60 * slotsPerOccurrence;
        if (endSecond > 24L * 60 * 60) {
            throw new IllegalArgumentException("Das Tageskontingent darf nicht über Mitternacht hinausgehen.");
        }
        acceptedBillingTypes = acceptedBillingTypes == null
                ? Set.of()
                : Set.copyOf(acceptedBillingTypes);
        if (acceptedBillingTypes.isEmpty()) {
            throw new IllegalArgumentException("Mindestens eine Abrechnungsart ist erforderlich.");
        }
        treatmentCostInformation = treatmentCostInformation == null
                ? ""
                : treatmentCostInformation.trim();
        if (treatmentCostInformation.length() > 300) {
            throw new IllegalArgumentException(
                    "Der Hinweis zu Behandlungskosten darf höchstens 300 Zeichen lang sein.");
        }
    }
}
