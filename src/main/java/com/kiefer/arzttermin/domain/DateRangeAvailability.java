package com.kiefer.arzttermin.domain;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
import java.util.Set;

/**
 * A recurring daily time window within an inclusive date range.
 */
public record DateRangeAvailability(
        LocalDate dateFrom,
        LocalDate dateTo,
        Set<DayOfWeek> weekdays,
        LocalTime timeFrom,
        LocalTime timeTo
) {
    public static final int MAX_DAYS = 90;

    public DateRangeAvailability {
        Objects.requireNonNull(dateFrom, "dateFrom");
        Objects.requireNonNull(dateTo, "dateTo");
        Objects.requireNonNull(timeFrom, "timeFrom");
        Objects.requireNonNull(timeTo, "timeTo");
        Set<DayOfWeek> selectedWeekdays = weekdays == null ? Set.of() : Set.copyOf(weekdays);
        if (dateTo.isBefore(dateFrom)) {
            throw new IllegalArgumentException("Das Enddatum darf nicht vor dem Startdatum liegen.");
        }
        long daysInclusive = ChronoUnit.DAYS.between(dateFrom, dateTo) + 1;
        if (daysInclusive > MAX_DAYS) {
            throw new IllegalArgumentException("Der gewünschte Zeitraum darf höchstens 90 Tage umfassen.");
        }
        if (selectedWeekdays.isEmpty()) {
            throw new IllegalArgumentException("Mindestens ein Wochentag ist erforderlich.");
        }
        boolean selectedWeekdayOccurs = dateFrom.datesUntil(dateTo.plusDays(1))
                .anyMatch(date -> selectedWeekdays.contains(date.getDayOfWeek()));
        if (!selectedWeekdayOccurs) {
            throw new IllegalArgumentException("Keiner der gewählten Wochentage liegt im gewünschten Zeitraum.");
        }
        if (!timeTo.isAfter(timeFrom)) {
            throw new IllegalArgumentException("Die Bis-Uhrzeit muss nach der Von-Uhrzeit liegen.");
        }
        weekdays = selectedWeekdays;
    }

    public boolean contains(LocalDateTime appointmentStart, LocalDateTime appointmentEnd) {
        if (appointmentStart == null || appointmentEnd == null
                || !appointmentEnd.isAfter(appointmentStart)
                || !appointmentStart.toLocalDate().equals(appointmentEnd.toLocalDate())) {
            return false;
        }
        LocalDate date = appointmentStart.toLocalDate();
        return !date.isBefore(dateFrom)
                && !date.isAfter(dateTo)
                && weekdays.contains(date.getDayOfWeek())
                && !appointmentStart.toLocalTime().isBefore(timeFrom)
                && !appointmentEnd.toLocalTime().isAfter(timeTo);
    }
}
