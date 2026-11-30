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
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Non-secret configuration and approval state of a practice's PVS integration.
 * Provider credentials deliberately live outside this entity and its database table.
 */
@Entity
@Table(name = "practice_pvs_integration")
public class PracticePvsIntegration {

    private static final int ACTOR_MAX_LENGTH = 100;
    private static final int EXTERNAL_REFERENCE_MAX_LENGTH = 160;
    private static final int SYNC_MESSAGE_MAX_LENGTH = 500;

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "practice_id", nullable = false, unique = true, updatable = false)
    private Practice practice;

    @Enumerated(EnumType.STRING)
    @Column(name = "provider", nullable = false, length = 40)
    private PvsProvider provider;

    @Enumerated(EnumType.STRING)
    @Column(name = "mode", nullable = false, length = 20)
    private PvsIntegrationMode mode;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private PvsIntegrationStatus status;

    @Column(name = "external_practice_reference", length = EXTERNAL_REFERENCE_MAX_LENGTH)
    private String externalPracticeReference;

    @Column(name = "requested_at", nullable = false)
    private Instant requestedAt;

    @Column(name = "requested_by", nullable = false, length = ACTOR_MAX_LENGTH)
    private String requestedBy;

    @Column(name = "activated_at")
    private Instant activatedAt;

    @Column(name = "activated_by", length = ACTOR_MAX_LENGTH)
    private String activatedBy;

    @Column(name = "suspended_at")
    private Instant suspendedAt;

    @Column(name = "suspended_by", length = ACTOR_MAX_LENGTH)
    private String suspendedBy;

    @Column(name = "mode_changed_at")
    private Instant modeChangedAt;

    @Column(name = "mode_changed_by", length = ACTOR_MAX_LENGTH)
    private String modeChangedBy;

    @Column(name = "last_sync_started_at")
    private Instant lastSyncStartedAt;

    @Column(name = "last_sync_completed_at")
    private Instant lastSyncCompletedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "last_sync_status", length = 20)
    private PvsSyncRunStatus lastSyncStatus;

    @Column(name = "last_sync_message", length = SYNC_MESSAGE_MAX_LENGTH)
    private String lastSyncMessage;

    @Column(name = "last_successful_sync_at")
    private Instant lastSuccessfulSyncAt;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    protected PracticePvsIntegration() {
    }

    public PracticePvsIntegration(
            Practice practice,
            PvsProvider provider,
            PvsIntegrationMode mode,
            String externalPracticeReference,
            String requestedBy,
            Instant requestedAt) {
        this.practice = Objects.requireNonNull(practice, "practice");
        this.provider = Objects.requireNonNull(provider, "provider");
        this.mode = Objects.requireNonNull(mode, "mode");
        this.externalPracticeReference = normalizeOptional(
                externalPracticeReference, "externalPracticeReference", EXTERNAL_REFERENCE_MAX_LENGTH);
        this.requestedBy = requireText(requestedBy, "requestedBy", ACTOR_MAX_LENGTH);
        this.requestedAt = Objects.requireNonNull(requestedAt, "requestedAt");
        this.status = PvsIntegrationStatus.PENDING_APPROVAL;
    }

    public UUID getId() {
        return id;
    }

    public Practice getPractice() {
        return practice;
    }

    public PvsProvider getProvider() {
        return provider;
    }

    public PvsIntegrationMode getMode() {
        return mode;
    }

    public PvsIntegrationStatus getStatus() {
        return status;
    }

    public String getExternalPracticeReference() {
        return externalPracticeReference;
    }

    public String getExternalRef() {
        return externalPracticeReference;
    }

    public Instant getRequestedAt() {
        return requestedAt;
    }

    public String getRequestedBy() {
        return requestedBy;
    }

    public Instant getActivatedAt() {
        return activatedAt;
    }

    public String getActivatedBy() {
        return activatedBy;
    }

    public Instant getSuspendedAt() {
        return suspendedAt;
    }

    public String getSuspendedBy() {
        return suspendedBy;
    }

    public Instant getModeChangedAt() {
        return modeChangedAt;
    }

    public String getModeChangedBy() {
        return modeChangedBy;
    }

    public Instant getLastSyncStartedAt() {
        return lastSyncStartedAt;
    }

    public Instant getLastSyncCompletedAt() {
        return lastSyncCompletedAt;
    }

    public Instant getLastSyncAt() {
        return lastSyncCompletedAt;
    }

    public PvsSyncRunStatus getLastSyncStatus() {
        return lastSyncStatus;
    }

    public String getLastSyncMessage() {
        return lastSyncMessage;
    }

    public Instant getLastSuccessfulSyncAt() {
        return lastSuccessfulSyncAt;
    }

    public long getVersion() {
        return version;
    }

    public boolean isSyncEnabled() {
        return status == PvsIntegrationStatus.ACTIVE;
    }

    /**
     * Updates a request while it is awaiting its first approval. Once an integration has
     * ever been activated, provider and external practice identity remain immutable.
     */
    public boolean changePendingRequest(
            PvsProvider provider,
            PvsIntegrationMode mode,
            String externalPracticeReference,
            String requestedBy,
            Instant requestedAt) {
        requireNeverActivatedPendingRequest();
        PvsProvider normalizedProvider = Objects.requireNonNull(provider, "provider");
        if (this.provider != normalizedProvider) {
            throw new IllegalStateException("The requested provider cannot be changed");
        }
        PvsIntegrationMode normalizedMode = Objects.requireNonNull(mode, "mode");
        String normalizedExternalReference = normalizeOptional(
                externalPracticeReference, "externalPracticeReference", EXTERNAL_REFERENCE_MAX_LENGTH);
        String normalizedRequestedBy = requireText(requestedBy, "requestedBy", ACTOR_MAX_LENGTH);
        Instant normalizedRequestedAt = Objects.requireNonNull(requestedAt, "requestedAt");
        if (this.mode == normalizedMode
                && Objects.equals(this.externalPracticeReference, normalizedExternalReference)) {
            return false;
        }
        this.mode = normalizedMode;
        this.externalPracticeReference = normalizedExternalReference;
        this.requestedBy = normalizedRequestedBy;
        this.requestedAt = normalizedRequestedAt;
        return true;
    }

    /**
     * Grants the one-time initial approval. Replaying the activation of an already active
     * integration is an idempotent no-op and cannot rewrite the original audit metadata.
     *
     * @return {@code true} only when the first activation was applied
     */
    public boolean activate(String actor, Instant activatedAt, PvsIntegrationMode mode) {
        return activate(actor, activatedAt, mode, externalPracticeReference);
    }

    public boolean activate(
            String actor,
            Instant activatedAt,
            PvsIntegrationMode mode,
            String externalPracticeReference) {
        Objects.requireNonNull(mode, "mode");
        if (status == PvsIntegrationStatus.ACTIVE && this.activatedAt != null) {
            return false;
        }
        if (this.activatedAt != null) {
            throw new IllegalStateException("Integration was already initially activated; use resume instead");
        }
        if (status != PvsIntegrationStatus.PENDING_APPROVAL) {
            throw new IllegalStateException("Only a pending integration can be initially activated");
        }
        String normalizedActor = requireText(actor, "actor", ACTOR_MAX_LENGTH);
        Instant normalizedActivatedAt = Objects.requireNonNull(activatedAt, "activatedAt");
        String normalizedExternalReference = resolveExternalPracticeReference(
                mode, externalPracticeReference);
        this.mode = mode;
        this.externalPracticeReference = normalizedExternalReference;
        this.status = PvsIntegrationStatus.ACTIVE;
        this.activatedBy = normalizedActor;
        this.activatedAt = normalizedActivatedAt;
        this.modeChangedBy = normalizedActor;
        this.modeChangedAt = normalizedActivatedAt;
        return true;
    }

    public void switchMode(PvsIntegrationMode mode, String actor, Instant changedAt) {
        switchMode(mode, externalPracticeReference, actor, changedAt);
    }

    public void switchMode(
            PvsIntegrationMode mode,
            String externalPracticeReference,
            String actor,
            Instant changedAt) {
        requireInitiallyActivated();
        PvsIntegrationMode normalizedMode = Objects.requireNonNull(mode, "mode");
        String normalizedActor = requireText(actor, "actor", ACTOR_MAX_LENGTH);
        Instant normalizedChangedAt = Objects.requireNonNull(changedAt, "changedAt");
        String normalizedExternalReference = resolveExternalPracticeReference(
                normalizedMode, externalPracticeReference);
        if (this.mode == normalizedMode
                && Objects.equals(this.externalPracticeReference, normalizedExternalReference)) {
            return;
        }
        this.mode = normalizedMode;
        this.externalPracticeReference = normalizedExternalReference;
        this.modeChangedBy = normalizedActor;
        this.modeChangedAt = normalizedChangedAt;
    }

    public void suspend(String actor, Instant suspendedAt) {
        requireInitiallyActivated();
        if (status == PvsIntegrationStatus.SUSPENDED) {
            return;
        }
        if (status != PvsIntegrationStatus.ACTIVE) {
            throw new IllegalStateException("Only an active integration can be suspended");
        }
        this.status = PvsIntegrationStatus.SUSPENDED;
        this.suspendedBy = requireText(actor, "actor", ACTOR_MAX_LENGTH);
        this.suspendedAt = Objects.requireNonNull(suspendedAt, "suspendedAt");
    }

    public void resume(String actor, Instant resumedAt) {
        requireInitiallyActivated();
        if (status == PvsIntegrationStatus.ACTIVE) {
            return;
        }
        if (status != PvsIntegrationStatus.SUSPENDED) {
            throw new IllegalStateException("Only a suspended integration can be resumed");
        }
        requireText(actor, "actor", ACTOR_MAX_LENGTH);
        Objects.requireNonNull(resumedAt, "resumedAt");
        this.status = PvsIntegrationStatus.ACTIVE;
        this.suspendedBy = null;
        this.suspendedAt = null;
    }

    public void markSyncStarted(Instant startedAt) {
        requireSyncEnabled();
        Instant normalizedStartedAt = Objects.requireNonNull(startedAt, "startedAt");
        if (lastSyncStatus == PvsSyncRunStatus.RUNNING) {
            throw new IllegalStateException("A sync is already marked as running");
        }
        this.lastSyncStartedAt = normalizedStartedAt;
        this.lastSyncCompletedAt = null;
        this.lastSyncStatus = PvsSyncRunStatus.RUNNING;
        this.lastSyncMessage = null;
    }

    public void recordSyncSuccess(Instant completedAt, String message) {
        finishSync(PvsSyncRunStatus.SUCCEEDED, completedAt, message);
        this.lastSuccessfulSyncAt = this.lastSyncCompletedAt;
    }

    public void recordSyncFailure(Instant completedAt, String message) {
        finishSync(PvsSyncRunStatus.FAILED, completedAt, message);
    }

    private void finishSync(PvsSyncRunStatus completedStatus, Instant completedAt, String message) {
        if (lastSyncStatus != PvsSyncRunStatus.RUNNING || lastSyncStartedAt == null) {
            throw new IllegalStateException("No running sync can be completed");
        }
        Instant normalizedCompletedAt = Objects.requireNonNull(completedAt, "completedAt");
        if (normalizedCompletedAt.isBefore(lastSyncStartedAt)) {
            throw new IllegalArgumentException("completedAt must not be before lastSyncStartedAt");
        }
        this.lastSyncCompletedAt = normalizedCompletedAt;
        this.lastSyncStatus = completedStatus;
        this.lastSyncMessage = normalizeOptional(message, "message", SYNC_MESSAGE_MAX_LENGTH);
    }

    private void requireNeverActivatedPendingRequest() {
        if (status != PvsIntegrationStatus.PENDING_APPROVAL || activatedAt != null) {
            throw new IllegalStateException("An activated integration request cannot be changed");
        }
    }

    private void requireInitiallyActivated() {
        if (activatedAt == null) {
            throw new IllegalStateException("Integration has not been initially activated");
        }
    }

    private void requireSyncEnabled() {
        if (!isSyncEnabled()) {
            throw new IllegalStateException("Only an active integration can synchronize");
        }
    }

    private String resolveExternalPracticeReference(
            PvsIntegrationMode mode, String externalPracticeReference) {
        if (mode == PvsIntegrationMode.SIMULATION) {
            if (practice.getId() == null) {
                throw new IllegalStateException(
                        "A persisted practice is required to derive the simulation reference");
            }
            return "DEMO-" + practice.getId();
        }
        String normalized = normalizeOptional(
                externalPracticeReference, "externalPracticeReference", EXTERNAL_REFERENCE_MAX_LENGTH);
        if (normalized == null || normalized.startsWith("DEMO-")) {
            throw new IllegalArgumentException(
                    "A non-demo externalPracticeReference is required for LIVE mode");
        }
        return normalized;
    }

    static String requireText(String value, String field, int maxLength) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
        String normalized = value.trim();
        if (normalized.length() > maxLength) {
            throw new IllegalArgumentException(field + " must not exceed " + maxLength + " characters");
        }
        return normalized;
    }

    static String normalizeOptional(String value, String field, int maxLength) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String normalized = value.trim();
        if (normalized.length() > maxLength) {
            throw new IllegalArgumentException(field + " must not exceed " + maxLength + " characters");
        }
        return normalized;
    }

    @Override
    public boolean equals(Object other) {
        return this == other || other instanceof PracticePvsIntegration that
                && id != null && Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}
