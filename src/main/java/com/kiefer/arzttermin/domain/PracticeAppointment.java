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

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.HexFormat;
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

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "location_id")
    private PracticeLocation location;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "doctor_id")
    private PracticeDoctor doctor;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "room_id")
    private PracticeRoom room;

    @Column(name = "patient_reference", nullable = false, length = 160)
    private String patientReference;

    @Enumerated(EnumType.STRING)
    @Column(name = "pvs_provider", length = 40)
    private PvsProvider pvsProvider;

    @Column(name = "pvs_external_appointment_id", length = 160)
    private String pvsExternalAppointmentId;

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
        this(practice, null, null, null, patientReference, specialty, appointmentType,
                startsAt, durationMinutes, createdAt);
    }

    public PracticeAppointment(
            Practice practice,
            PracticeLocation location,
            PracticeDoctor doctor,
            PracticeRoom room,
            String patientReference,
            Specialty specialty,
            AppointmentType appointmentType,
            LocalDateTime startsAt,
            int durationMinutes,
            Instant createdAt) {
        this.practice = Objects.requireNonNull(practice, "practice");
        assignResources(location, doctor, room);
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
    public PracticeLocation getLocation() { return location; }
    public PracticeDoctor getDoctor() { return doctor; }
    public PracticeRoom getRoom() { return room; }
    public String getPatientReference() { return patientReference; }
    public PvsProvider getPvsProvider() { return pvsProvider; }
    public String getPvsExternalAppointmentId() { return pvsExternalAppointmentId; }
    public Specialty getSpecialty() { return specialty; }
    public AppointmentType getAppointmentType() { return appointmentType; }
    public LocalDateTime getStartsAt() { return startsAt; }
    public int getDurationMinutes() { return durationMinutes; }
    public PracticeAppointmentStatus getStatus() { return status; }
    public AppointmentSlot getReleasedSlot() { return releasedSlot; }
    public Instant getCreatedAt() { return createdAt; }
    public long getVersion() { return version; }

    /**
     * Creates a locally persisted representation of an appointment owned by an external PVS.
     * No patient name or provider identifier is exposed as the visible patient reference.
     */
    public static PracticeAppointment importedFromPvs(
            Practice practice,
            PvsProvider provider,
            String externalAppointmentId,
            Specialty specialty,
            AppointmentType appointmentType,
            LocalDateTime startsAt,
            int durationMinutes,
            PracticeAppointmentStatus status,
            Instant createdAt) {
        PvsProvider normalizedProvider = Objects.requireNonNull(provider, "provider");
        String normalizedExternalId = requireExternalAppointmentId(externalAppointmentId);
        PracticeAppointment appointment = new PracticeAppointment(
                practice,
                pseudonymousReference(normalizedProvider, normalizedExternalId),
                specialty,
                appointmentType,
                startsAt,
                durationMinutes,
                createdAt);
        appointment.pvsProvider = normalizedProvider;
        appointment.pvsExternalAppointmentId = normalizedExternalId;
        appointment.status = requireImportStatus(status);
        return appointment;
    }

    public boolean isPvsImported() {
        return pvsProvider != null && pvsExternalAppointmentId != null;
    }

    /**
     * Applies the latest provider snapshot only to a PVS-owned appointment. A released
     * appointment represents a deliberate local workflow decision and is never overwritten.
     */
    public void applyPvsSnapshot(
            PvsProvider provider,
            String externalAppointmentId,
            Specialty specialty,
            AppointmentType appointmentType,
            LocalDateTime startsAt,
            int durationMinutes,
            PracticeAppointmentStatus status) {
        if (!isPvsImported()) {
            throw new IllegalStateException("Only a PVS-imported appointment can receive a PVS snapshot");
        }
        if (this.status == PracticeAppointmentStatus.RELEASED) {
            throw new IllegalStateException("A released appointment cannot be overwritten by a PVS snapshot");
        }
        PvsProvider normalizedProvider = Objects.requireNonNull(provider, "provider");
        String normalizedExternalId = requireExternalAppointmentId(externalAppointmentId);
        if (this.pvsProvider != normalizedProvider
                || !this.pvsExternalAppointmentId.equals(normalizedExternalId)) {
            throw new IllegalArgumentException("PVS appointment identity cannot be changed");
        }
        this.patientReference = pseudonymousReference(normalizedProvider, normalizedExternalId);
        this.specialty = Objects.requireNonNull(specialty, "specialty");
        this.appointmentType = Objects.requireNonNull(appointmentType, "appointmentType");
        this.startsAt = Objects.requireNonNull(startsAt, "startsAt");
        this.durationMinutes = requireDuration(durationMinutes);
        this.status = requireImportStatus(status);
    }

    public void update(
            String patientReference,
            Specialty specialty,
            AppointmentType appointmentType,
            LocalDateTime startsAt,
            int durationMinutes) {
        update(patientReference, specialty, appointmentType, startsAt, durationMinutes,
                location, doctor, room);
    }

    public void update(
            String patientReference,
            Specialty specialty,
            AppointmentType appointmentType,
            LocalDateTime startsAt,
            int durationMinutes,
            PracticeLocation location,
            PracticeDoctor doctor,
            PracticeRoom room) {
        requireStatus(PracticeAppointmentStatus.SCHEDULED);
        assignResources(location, doctor, room);
        this.patientReference = requirePatientReference(patientReference);
        this.specialty = Objects.requireNonNull(specialty, "specialty");
        this.appointmentType = Objects.requireNonNull(appointmentType, "appointmentType");
        this.startsAt = Objects.requireNonNull(startsAt, "startsAt");
        this.durationMinutes = requireDuration(durationMinutes);
    }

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

    private static PracticeAppointmentStatus requireImportStatus(PracticeAppointmentStatus value) {
        PracticeAppointmentStatus normalized = Objects.requireNonNull(value, "status");
        if (normalized == PracticeAppointmentStatus.RELEASED) {
            throw new IllegalArgumentException("A PVS snapshot cannot mark an appointment as released");
        }
        return normalized;
    }

    private static String requireExternalAppointmentId(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("externalAppointmentId must not be blank");
        }
        String normalized = value.trim();
        if (normalized.length() > 160) {
            throw new IllegalArgumentException("externalAppointmentId must not exceed 160 characters");
        }
        return normalized;
    }

    private static String pseudonymousReference(PvsProvider provider, String externalAppointmentId) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(
                    (provider.name() + ":" + externalAppointmentId).getBytes(StandardCharsets.UTF_8));
            return "PVS-" + HexFormat.of().withUpperCase().formatHex(digest, 0, 6);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available", exception);
        }
    }

    private void requireResourcePractice(Practice resourcePractice, String resourceName) {
        if (resourcePractice == null || practice == resourcePractice) return;
        if (practice.getId() == null || resourcePractice.getId() == null
                || !practice.getId().equals(resourcePractice.getId())) {
            throw new IllegalArgumentException(resourceName + " must belong to the appointment practice");
        }
    }

    private static boolean sameResource(UUID firstId, UUID secondId, Object first, Object second) {
        return first == second || firstId != null && firstId.equals(secondId);
    }
}
