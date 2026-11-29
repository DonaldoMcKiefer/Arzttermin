package com.kiefer.arzttermin.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "practice_appointment")
public class PracticeAppointment {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "practice_id", nullable = false)
    private Practice practice;

    @Column(name = "patient_reference", nullable = false, length = 160)
    private String patientReference;

    @Enumerated(EnumType.STRING)
    @Column(name = "specialty", nullable = false, length = 50)
    private Specialty specialty;

    @Enumerated(EnumType.STRING)
    @Column(name = "appointment_type", nullable = false, length = 60)
    private AppointmentType appointmentType;

    @Column(name = "starts_at", nullable = false)
    private LocalDateTime startsAt;

    @Column(name = "duration_minutes", nullable = false)
    private int durationMinutes;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private PracticeAppointmentStatus status;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "released_slot_id", unique = true)
    private AppointmentSlot releasedSlot;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    protected PracticeAppointment() {
    }

    public PracticeAppointment(
            Practice practice,
            String patientReference,
            Specialty specialty,
            AppointmentType appointmentType,
            LocalDateTime startsAt,
            int durationMinutes,
            Instant createdAt) {
        this.practice = Objects.requireNonNull(practice, "practice");
        this.patientReference = requirePatientReference(patientReference);
        this.specialty = Objects.requireNonNull(specialty, "specialty");
        this.appointmentType = Objects.requireNonNull(appointmentType, "appointmentType");
        this.startsAt = Objects.requireNonNull(startsAt, "startsAt");
        this.durationMinutes = requireDuration(durationMinutes);
        this.status = PracticeAppointmentStatus.SCHEDULED;
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
    }

    public UUID getId() { return id; }
    public Practice getPractice() { return practice; }
    public String getPatientReference() { return patientReference; }
    public Specialty getSpecialty() { return specialty; }
    public AppointmentType getAppointmentType() { return appointmentType; }
    public LocalDateTime getStartsAt() { return startsAt; }
    public int getDurationMinutes() { return durationMinutes; }
    public PracticeAppointmentStatus getStatus() { return status; }
    public AppointmentSlot getReleasedSlot() { return releasedSlot; }
    public Instant getCreatedAt() { return createdAt; }
    public long getVersion() { return version; }

    public void update(
            String patientReference,
            Specialty specialty,
            AppointmentType appointmentType,
            LocalDateTime startsAt,
            int durationMinutes) {
        requireStatus(PracticeAppointmentStatus.SCHEDULED);
        this.patientReference = requirePatientReference(patientReference);
        this.specialty = Objects.requireNonNull(specialty, "specialty");
        this.appointmentType = Objects.requireNonNull(appointmentType, "appointmentType");
        this.startsAt = Objects.requireNonNull(startsAt, "startsAt");
        this.durationMinutes = requireDuration(durationMinutes);
    }

    public void cancel() {
        if (status == PracticeAppointmentStatus.CANCELLED) {
            return;
        }
        requireStatus(PracticeAppointmentStatus.SCHEDULED);
        status = PracticeAppointmentStatus.CANCELLED;
    }

    public void markReleased(AppointmentSlot slot) {
        requireStatus(PracticeAppointmentStatus.SCHEDULED);
        releasedSlot = Objects.requireNonNull(slot, "slot");
        status = PracticeAppointmentStatus.RELEASED;
    }

    private void requireStatus(PracticeAppointmentStatus expected) {
        if (status != expected) {
            throw new IllegalStateException("Expected practice appointment status " + expected + " but was " + status);
        }
    }

    private static String requirePatientReference(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("patientReference must not be blank");
        }
        String normalized = value.trim();
        if (normalized.length() > 160) {
            throw new IllegalArgumentException("patientReference must not exceed 160 characters");
        }
        return normalized;
    }

    private static int requireDuration(int value) {
        if (value < 5 || value > 240) {
            throw new IllegalArgumentException("durationMinutes must be between 5 and 240");
        }
        return value;
    }
}
