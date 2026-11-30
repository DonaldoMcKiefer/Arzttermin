package com.kiefer.arzttermin.domain;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Collections;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

@Entity
@Table(name = "recurring_slot_quota")
public class RecurringSlotQuota {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "practice_id", nullable = false)
    private Practice practice;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "location_id")
    private PracticeLocation location;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "doctor_id")
    private PracticeDoctor doctor;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "room_id")
    private PracticeRoom room;

    @Column(name = "idempotency_key", nullable = false, updatable = false)
    private UUID idempotencyKey;

    @Enumerated(EnumType.STRING)
    @Column(name = "specialty", nullable = false, length = 50)
    private Specialty specialty;

    @Enumerated(EnumType.STRING)
    @Column(name = "appointment_type", nullable = false, length = 60)
    private AppointmentType appointmentType;

    @Enumerated(EnumType.STRING)
    @Column(name = "weekday", nullable = false, length = 10)
    private DayOfWeek weekday;

    @Column(name = "first_start_time", nullable = false)
    private LocalTime firstStartTime;

    @Column(name = "duration_minutes", nullable = false)
    private int durationMinutes;

    @Column(name = "slots_per_occurrence", nullable = false)
    private int slotsPerOccurrence;

    @Column(name = "valid_from", nullable = false)
    private LocalDate validFrom;

    @Column(name = "valid_until", nullable = false)
    private LocalDate validUntil;

    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "recurring_slot_quota_billing",
            joinColumns = @JoinColumn(name = "recurring_quota_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "billing_type", nullable = false, length = 30)
    private Set<BillingType> acceptedBillingTypes = new HashSet<>();

    @Column(name = "accepts_new_patients", nullable = false)
    private boolean acceptsNewPatients;

    @Column(name = "treatment_cost_information", nullable = false, length = 300)
    private String treatmentCostInformation;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private RecurringSlotQuotaStatus status;

    @Column(name = "generated_slot_count", nullable = false)
    private int generatedSlotCount;

    @Column(name = "skipped_slot_count", nullable = false)
    private int skippedSlotCount;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    protected RecurringSlotQuota() {
    }

    public RecurringSlotQuota(
            Practice practice,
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
            Instant createdAt) {
        this(practice, null, null, null, idempotencyKey, specialty, appointmentType, weekday,
                firstStartTime, durationMinutes, slotsPerOccurrence, validFrom, validUntil,
                acceptedBillingTypes, acceptsNewPatients, treatmentCostInformation, createdAt);
    }

    public RecurringSlotQuota(
            Practice practice,
            PracticeLocation location,
            PracticeDoctor doctor,
            PracticeRoom room,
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
            Instant createdAt) {
        this.practice = Objects.requireNonNull(practice, "practice");
        assignResources(location, doctor, room);
        this.idempotencyKey = Objects.requireNonNull(idempotencyKey, "idempotencyKey");
        this.specialty = Objects.requireNonNull(specialty, "specialty");
        this.appointmentType = Objects.requireNonNull(appointmentType, "appointmentType");
        this.weekday = Objects.requireNonNull(weekday, "weekday");
        this.firstStartTime = Objects.requireNonNull(firstStartTime, "firstStartTime").withNano(0);
        this.durationMinutes = requireRange(durationMinutes, 5, 240, "durationMinutes");
        this.slotsPerOccurrence = requireRange(slotsPerOccurrence, 1, 20, "slotsPerOccurrence");
        this.validFrom = Objects.requireNonNull(validFrom, "validFrom");
        this.validUntil = requireDateRange(validFrom, validUntil);
        replaceBillingTypes(acceptedBillingTypes);
        this.acceptsNewPatients = acceptsNewPatients;
        this.treatmentCostInformation = requireText(
                treatmentCostInformation, "treatmentCostInformation", 300);
        requireSameDayWindow(this.firstStartTime, durationMinutes, slotsPerOccurrence);
        this.status = RecurringSlotQuotaStatus.ACTIVE;
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
    }

    public UUID getId() { return id; }
    public Practice getPractice() { return practice; }
    public PracticeLocation getLocation() { return location; }
    public PracticeDoctor getDoctor() { return doctor; }
    public PracticeRoom getRoom() { return room; }
    public UUID getIdempotencyKey() { return idempotencyKey; }
    public Specialty getSpecialty() { return specialty; }
    public AppointmentType getAppointmentType() { return appointmentType; }
    public DayOfWeek getWeekday() { return weekday; }
    public LocalTime getFirstStartTime() { return firstStartTime; }
    public int getDurationMinutes() { return durationMinutes; }
    public int getSlotsPerOccurrence() { return slotsPerOccurrence; }
    public LocalDate getValidFrom() { return validFrom; }
    public LocalDate getValidUntil() { return validUntil; }
    public Set<BillingType> getAcceptedBillingTypes() {
        return Collections.unmodifiableSet(acceptedBillingTypes);
    }
    public boolean isAcceptsNewPatients() { return acceptsNewPatients; }
    public String getTreatmentCostInformation() { return treatmentCostInformation; }
    public RecurringSlotQuotaStatus getStatus() { return status; }
    public int getGeneratedSlotCount() { return generatedSlotCount; }
    public int getSkippedSlotCount() { return skippedSlotCount; }
    public Instant getCreatedAt() { return createdAt; }
    public long getVersion() { return version; }

    public void assignResources(
            PracticeLocation location,
            PracticeDoctor doctor,
            PracticeRoom room) {
        PracticeLocation effectiveLocation = location;
        if (room != null && effectiveLocation == null) {
            effectiveLocation = room.getLocation();
        }
        requireResourcePractice(effectiveLocation == null ? null : effectiveLocation.getPractice(), "location");
        requireResourcePractice(doctor == null ? null : doctor.getPractice(), "doctor");
        requireResourcePractice(room == null ? null : room.getPractice(), "room");
        if (room != null && effectiveLocation != null
                && !sameResource(effectiveLocation.getId(), room.getLocation().getId(),
                effectiveLocation, room.getLocation())) {
            throw new IllegalArgumentException("room must belong to the selected location");
        }
        this.location = effectiveLocation;
        this.doctor = doctor;
        this.room = room;
    }

    public void markGenerated(int generatedSlotCount, int skippedSlotCount) {
        if (generatedSlotCount < 0 || skippedSlotCount < 0) {
            throw new IllegalArgumentException("slot counts must not be negative");
        }
        this.generatedSlotCount = generatedSlotCount;
        this.skippedSlotCount = skippedSlotCount;
    }

    public void cancel() {
        status = RecurringSlotQuotaStatus.CANCELLED;
    }

    private void replaceBillingTypes(Set<BillingType> billingTypes) {
        if (billingTypes == null || billingTypes.isEmpty()) {
            throw new IllegalArgumentException("At least one billing type is required");
        }
        acceptedBillingTypes.clear();
        billingTypes.stream()
                .map(type -> Objects.requireNonNull(type, "billingType"))
                .forEach(acceptedBillingTypes::add);
    }

    private static LocalDate requireDateRange(LocalDate validFrom, LocalDate validUntil) {
        Objects.requireNonNull(validUntil, "validUntil");
        if (validUntil.isBefore(validFrom)) {
            throw new IllegalArgumentException("validUntil must not be before validFrom");
        }
        if (validUntil.isAfter(validFrom.plusMonths(3))) {
            throw new IllegalArgumentException("validUntil must not be more than three months after validFrom");
        }
        return validUntil;
    }

    private static void requireSameDayWindow(
            LocalTime firstStartTime, int durationMinutes, int slotsPerOccurrence) {
        long endSecond = firstStartTime.toSecondOfDay()
                + (long) durationMinutes * slotsPerOccurrence * 60;
        if (endSecond > 24L * 60 * 60) {
            throw new IllegalArgumentException("The recurring slot block must end on the same day");
        }
    }

    private static int requireRange(int value, int minimum, int maximum, String field) {
        if (value < minimum || value > maximum) {
            throw new IllegalArgumentException(
                    field + " must be between " + minimum + " and " + maximum);
        }
        return value;
    }

    private static String requireText(String value, String field, int maximumLength) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
        String normalized = value.trim();
        if (normalized.length() > maximumLength) {
            throw new IllegalArgumentException(field + " must not exceed " + maximumLength + " characters");
        }
        return normalized;
    }

    private void requireResourcePractice(Practice resourcePractice, String resourceName) {
        if (resourcePractice == null || practice == resourcePractice) return;
        if (practice.getId() == null || resourcePractice.getId() == null
                || !practice.getId().equals(resourcePractice.getId())) {
            throw new IllegalArgumentException(resourceName + " must belong to the recurring quota practice");
        }
    }

    private static boolean sameResource(UUID firstId, UUID secondId, Object first, Object second) {
        return first == second || firstId != null && firstId.equals(secondId);
    }
}
