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
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "pvs_sync_run")
public class PvsSyncRun {

    private static final int ACTOR_MAX_LENGTH = 100;
    private static final int MESSAGE_MAX_LENGTH = 500;

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "integration_id", nullable = false, updatable = false)
    private PracticePvsIntegration integration;

    @Enumerated(EnumType.STRING)
    @Column(name = "trigger_type", nullable = false, updatable = false, length = 30)
    private PvsSyncTrigger trigger;

    @Enumerated(EnumType.STRING)
    @Column(name = "mode", nullable = false, updatable = false, length = 20)
    private PvsIntegrationMode mode;

    @Column(name = "triggered_by", nullable = false, updatable = false, length = ACTOR_MAX_LENGTH)
    private String triggeredBy;

    @Column(name = "range_from", nullable = false, updatable = false)
    private Instant rangeFrom;

    @Column(name = "range_until", nullable = false, updatable = false)
    private Instant rangeUntil;

    @Column(name = "started_at", nullable = false, updatable = false)
    private Instant startedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private PvsSyncRunStatus status;

    @Column(name = "discovered_count", nullable = false)
    private int discoveredCount;

    @Column(name = "imported_count", nullable = false)
    private int importedCount;

    @Column(name = "updated_count", nullable = false)
    private int updatedCount;

    @Column(name = "skipped_count", nullable = false)
    private int skippedCount;

    @Column(name = "conflict_count", nullable = false)
    private int conflictCount;

    @Column(name = "message", length = MESSAGE_MAX_LENGTH)
    private String message;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    protected PvsSyncRun() {
    }

    public PvsSyncRun(
            PracticePvsIntegration integration,
            PvsSyncTrigger trigger,
            String triggeredBy,
            PvsIntegrationMode mode,
            Instant rangeFrom,
            Instant rangeUntil,
            Instant startedAt) {
        this.integration = Objects.requireNonNull(integration, "integration");
        if (!integration.isSyncEnabled()) {
            throw new IllegalStateException("Only an active integration can start a sync run");
        }
        this.trigger = Objects.requireNonNull(trigger, "trigger");
        this.triggeredBy = PracticePvsIntegration.requireText(
                triggeredBy, "triggeredBy", ACTOR_MAX_LENGTH);
        this.mode = Objects.requireNonNull(mode, "mode");
        this.rangeFrom = Objects.requireNonNull(rangeFrom, "rangeFrom");
        this.rangeUntil = Objects.requireNonNull(rangeUntil, "rangeUntil");
        if (!this.rangeUntil.isAfter(this.rangeFrom)) {
            throw new IllegalArgumentException("rangeUntil must be after rangeFrom");
        }
        this.startedAt = Objects.requireNonNull(startedAt, "startedAt");
        this.status = PvsSyncRunStatus.RUNNING;
    }

    public UUID getId() {
        return id;
    }

    public PracticePvsIntegration getIntegration() {
        return integration;
    }

    public PvsSyncTrigger getTrigger() {
        return trigger;
    }

    public PvsIntegrationMode getMode() {
        return mode;
    }

    public String getTriggeredBy() {
        return triggeredBy;
    }

    public Instant getRangeFrom() {
        return rangeFrom;
    }

    public Instant getWindowFrom() {
        return rangeFrom;
    }

    public Instant getRangeUntil() {
        return rangeUntil;
    }

    public Instant getWindowUntil() {
        return rangeUntil;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    public PvsSyncRunStatus getStatus() {
        return status;
    }

    public int getDiscoveredCount() {
        return discoveredCount;
    }

    public int getImportedCount() {
        return importedCount;
    }

    public int getUpdatedCount() {
        return updatedCount;
    }

    public int getSkippedCount() {
        return skippedCount;
    }

    public int getConflictCount() {
        return conflictCount;
    }

    public String getMessage() {
        return message;
    }

    public long getVersion() {
        return version;
    }

    public void complete(
            int discoveredCount,
            int importedCount,
            int updatedCount,
            int skippedCount,
            int conflictCount,
            String message,
            Instant completedAt) {
        requireRunning();
        int normalizedDiscoveredCount = requireNonNegative(discoveredCount, "discoveredCount");
        int normalizedImportedCount = requireNonNegative(importedCount, "importedCount");
        int normalizedUpdatedCount = requireNonNegative(updatedCount, "updatedCount");
        int normalizedSkippedCount = requireNonNegative(skippedCount, "skippedCount");
        int normalizedConflictCount = requireNonNegative(conflictCount, "conflictCount");
        if ((long) normalizedImportedCount + normalizedUpdatedCount + normalizedSkippedCount
                > normalizedDiscoveredCount) {
            throw new IllegalArgumentException(
                    "importedCount + updatedCount + skippedCount must not exceed discoveredCount");
        }
        if (normalizedConflictCount > normalizedSkippedCount) {
            throw new IllegalArgumentException("conflictCount must not exceed skippedCount");
        }
        String normalizedMessage = PracticePvsIntegration.normalizeOptional(
                message, "message", MESSAGE_MAX_LENGTH);
        Instant normalizedCompletedAt = requireCompletionTime(completedAt);
        this.discoveredCount = normalizedDiscoveredCount;
        this.importedCount = normalizedImportedCount;
        this.updatedCount = normalizedUpdatedCount;
        this.skippedCount = normalizedSkippedCount;
        this.conflictCount = normalizedConflictCount;
        this.message = normalizedMessage;
        this.completedAt = normalizedCompletedAt;
        this.status = PvsSyncRunStatus.SUCCEEDED;
    }

    public void complete(
            int discoveredCount,
            int importedCount,
            int updatedCount,
            int skippedCount,
            String message,
            Instant completedAt) {
        complete(discoveredCount, importedCount, updatedCount, skippedCount, 0, message, completedAt);
    }

    public void fail(String message, Instant completedAt) {
        requireRunning();
        this.message = PracticePvsIntegration.normalizeOptional(message, "message", MESSAGE_MAX_LENGTH);
        this.completedAt = requireCompletionTime(completedAt);
        this.status = PvsSyncRunStatus.FAILED;
    }

    private void requireRunning() {
        if (status != PvsSyncRunStatus.RUNNING) {
            throw new IllegalStateException("A completed sync run cannot be changed");
        }
    }

    private Instant requireCompletionTime(Instant value) {
        Instant normalized = Objects.requireNonNull(value, "completedAt");
        if (normalized.isBefore(startedAt)) {
            throw new IllegalArgumentException("completedAt must not be before startedAt");
        }
        return normalized;
    }

    private static int requireNonNegative(int value, String field) {
        if (value < 0) {
            throw new IllegalArgumentException(field + " must not be negative");
        }
        return value;
    }

    @Override
    public boolean equals(Object other) {
        return this == other || other instanceof PvsSyncRun that
                && id != null && Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}
