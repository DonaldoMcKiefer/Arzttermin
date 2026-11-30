package com.kiefer.arzttermin.service.pvs;

import com.kiefer.arzttermin.domain.Practice;
import com.kiefer.arzttermin.domain.PracticePvsIntegration;
import com.kiefer.arzttermin.domain.PvsIntegrationMode;
import com.kiefer.arzttermin.domain.PvsIntegrationStatus;
import com.kiefer.arzttermin.domain.PvsSyncRun;
import com.kiefer.arzttermin.domain.PvsSyncRunStatus;
import com.kiefer.arzttermin.domain.PvsSyncTrigger;
import com.kiefer.arzttermin.repository.PracticePvsIntegrationRepository;
import com.kiefer.arzttermin.repository.PvsSyncRunRepository;
import com.kiefer.arzttermin.service.PortalException;
import com.kiefer.arzttermin.service.pvs.dto.PvsSyncReceipt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * Owns the short database transactions surrounding a connector invocation.
 * The network call itself is deliberately performed by {@link PvsIntegrationService}
 * after the RUNNING audit row has committed.
 */
@Service
public class PvsSyncTransactionCoordinator {
    static final String STALE_RUN_MESSAGE =
            "Der vorherige PVS-Synchronisierungslauf wurde nach einem Timeout automatisch beendet.";
    private static final String SUPERSEDED_RUN_MESSAGE =
            "Der PVS-Synchronisierungslauf wurde durch einen neueren Lauf ersetzt.";

    private final PracticePvsIntegrationRepository integrations;
    private final PvsSyncRunRepository syncRuns;
    private final PvsAppointmentReconciler appointmentReconciler;
    private final PvsIntegrationProperties properties;
    private final Clock clock;

    public PvsSyncTransactionCoordinator(
            PracticePvsIntegrationRepository integrations,
            PvsSyncRunRepository syncRuns,
            PvsAppointmentReconciler appointmentReconciler,
            PvsIntegrationProperties properties,
            Clock clock) {
        this.integrations = integrations;
        this.syncRuns = syncRuns;
        this.appointmentReconciler = appointmentReconciler;
        this.properties = properties;
        this.clock = clock;
    }

    @Transactional
    public PreparedPvsSync prepareOwn(String practiceUsername, String actor) {
        PracticePvsIntegration integration = integrations
                .findByPractice_UsernameForUpdate(requireText(practiceUsername, "practiceUsername"))
                .orElseThrow(() -> new PortalException(
                        "Für diese Praxis wurde noch keine PVS-Schnittstelle beantragt."));
        return prepare(integration, actor);
    }

    @Transactional
    public PreparedPvsSync prepare(UUID integrationId, String actor) {
        PracticePvsIntegration integration = integrations
                .findByIdForUpdate(Objects.requireNonNull(integrationId, "integrationId"))
                .orElseThrow(() -> new PortalException("Die PVS-Integration wurde nicht gefunden."));
        return prepare(integration, actor);
    }

    @Transactional
    public PvsSyncReceipt complete(PreparedPvsSync prepared, PvsSyncResult result) {
        Objects.requireNonNull(prepared, "prepared");
        Objects.requireNonNull(result, "result");
        CompletionContext context = loadCompletionContext(prepared);
        if (context.run().getStatus() != PvsSyncRunStatus.RUNNING) {
            return toReceipt(context.run());
        }
        Instant completedAt = Instant.now(clock);
        if (!isCurrentRun(context)) {
            context.run().fail(SUPERSEDED_RUN_MESSAGE, completedAt);
            return toReceipt(context.run());
        }
        PvsSyncResult persistedResult = reconcileAppointments(
                prepared, context.integration(), result, completedAt);
        context.run().complete(
                persistedResult.discoveredCount(),
                persistedResult.importedCount(),
                persistedResult.updatedCount(),
                persistedResult.skippedCount(),
                persistedResult.conflictCount(),
                persistedResult.message(),
                completedAt);
        context.integration().recordSyncSuccess(completedAt, persistedResult.message());
        return toReceipt(context.run());
    }

    @Transactional
    public PvsSyncReceipt fail(PreparedPvsSync prepared, String safeMessage) {
        Objects.requireNonNull(prepared, "prepared");
        CompletionContext context = loadCompletionContext(prepared);
        if (context.run().getStatus() != PvsSyncRunStatus.RUNNING) {
            return toReceipt(context.run());
        }
        Instant completedAt = Instant.now(clock);
        if (!isCurrentRun(context)) {
            context.run().fail(SUPERSEDED_RUN_MESSAGE, completedAt);
            return toReceipt(context.run());
        }
        String message = normalizeSafeMessage(safeMessage);
        context.run().fail(message, completedAt);
        context.integration().recordSyncFailure(completedAt, message);
        return toReceipt(context.run());
    }

    private PreparedPvsSync prepare(PracticePvsIntegration integration, String actor) {
        if (integration.getStatus() != PvsIntegrationStatus.ACTIVE) {
            throw new PortalException(
                    "Nur eine vom Portal-Team aktivierte PVS-Integration kann synchronisieren.");
        }
        Instant startedAt = Instant.now(clock);
        boolean staleRunRecovered = recoverStaleRun(integration, startedAt);
        if (!staleRunRecovered && integration.getLastSyncStatus() == PvsSyncRunStatus.RUNNING) {
            throw new PortalException("Für diese Praxis läuft bereits eine PVS-Synchronisierung.");
        }
        String triggeredBy = requireText(actor, "actor");
        PvsIntegrationMode configuredMode = integration.getMode();

        PvsSyncTrigger trigger = integration.getLastSuccessfulSyncAt() == null
                ? PvsSyncTrigger.INITIAL_IMPORT
                : PvsSyncTrigger.MANUAL;
        Instant windowUntil = ZonedDateTime.ofInstant(startedAt, clock.getZone())
                .plusMonths(3)
                .toInstant();
        PvsSyncRun run = new PvsSyncRun(
                integration,
                trigger,
                triggeredBy,
                configuredMode,
                startedAt,
                windowUntil,
                startedAt);
        integration.markSyncStarted(startedAt);
        run = syncRuns.saveAndFlush(run);

        Practice practice = integration.getPractice();
        PvsSyncRequest request = new PvsSyncRequest(
                integration.getId(),
                practice.getId(),
                practice.getUsername(),
                integration.getExternalPracticeReference(),
                integration.getProvider(),
                configuredMode,
                trigger,
                startedAt,
                windowUntil,
                Duration.ofSeconds(properties.getRequestTimeoutSeconds()));
        return new PreparedPvsSync(integration.getId(), run.getId(), request);
    }

    private boolean recoverStaleRun(
            PracticePvsIntegration integration,
            Instant now) {
        if (integration.getLastSyncStatus() != PvsSyncRunStatus.RUNNING) {
            return false;
        }
        Instant lastStartedAt = integration.getLastSyncStartedAt();
        Instant staleAt = now.minus(Duration.ofMinutes(properties.getSyncTimeoutMinutes()));
        if (lastStartedAt == null || lastStartedAt.isAfter(staleAt)) {
            return false;
        }
        syncRuns.findFirstByIntegration_IdAndStatusOrderByStartedAtDesc(
                        integration.getId(), PvsSyncRunStatus.RUNNING)
                .ifPresent(run -> run.fail(STALE_RUN_MESSAGE, now));
        integration.recordSyncFailure(now, STALE_RUN_MESSAGE);
        // Release the partial unique index for RUNNING before Hibernate queues the
        // replacement insert. Otherwise insert-before-update ordering can still see
        // the stale row as RUNNING in PostgreSQL.
        syncRuns.flush();
        return true;
    }

    private PvsSyncResult reconcileAppointments(
            PreparedPvsSync prepared,
            PracticePvsIntegration integration,
            PvsSyncResult connectorResult,
            Instant importedAt) {
        if (connectorResult.appointments().isEmpty()) {
            return connectorResult;
        }
        PvsReconciliationResult reconciliation = appointmentReconciler.reconcile(
                integration.getPractice(),
                integration.getProvider(),
                prepared.request().fromInclusive(),
                prepared.request().untilExclusive(),
                connectorResult.appointments(),
                importedAt);
        return PvsSyncResult.reconciled(
                reconciliation.discoveredCount(),
                reconciliation.importedCount(),
                reconciliation.updatedCount(),
                reconciliation.skippedCount(),
                reconciliation.conflictCount(),
                connectorResult.message());
    }

    private CompletionContext loadCompletionContext(PreparedPvsSync prepared) {
        PracticePvsIntegration integration = integrations.findByIdForUpdate(prepared.integrationId())
                .orElseThrow(() -> new PortalException("Die PVS-Integration wurde nicht gefunden."));
        PvsSyncRun run = syncRuns.findByIdForUpdate(prepared.runId())
                .orElseThrow(() -> new PortalException("Der PVS-Synchronisierungslauf wurde nicht gefunden."));
        if (!prepared.integrationId().equals(run.getIntegration().getId())) {
            throw new IllegalStateException("Sync run belongs to a different integration");
        }
        return new CompletionContext(integration, run);
    }

    private static boolean isCurrentRun(CompletionContext context) {
        return context.integration().getLastSyncStatus() == PvsSyncRunStatus.RUNNING
                && Objects.equals(
                context.integration().getLastSyncStartedAt(),
                context.run().getStartedAt());
    }

    private static String normalizeSafeMessage(String value) {
        if (value == null || value.isBlank()) {
            return "Die PVS-Synchronisierung ist fehlgeschlagen.";
        }
        String normalized = value.replaceAll("[\\r\\n\\t]+", " ").trim();
        return normalized.length() <= 500 ? normalized : normalized.substring(0, 500);
    }

    private static String requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
        return value.trim();
    }

    private static PvsSyncReceipt toReceipt(PvsSyncRun run) {
        PracticePvsIntegration integration = run.getIntegration();
        return new PvsSyncReceipt(
                run.getId(),
                integration.getId(),
                integration.getProvider(),
                run.getMode(),
                run.getStatus(),
                run.getTrigger(),
                run.getWindowFrom(),
                run.getWindowUntil(),
                run.getDiscoveredCount(),
                run.getImportedCount(),
                run.getUpdatedCount(),
                run.getSkippedCount(),
                run.getConflictCount(),
                run.getMessage(),
                run.getStartedAt(),
                run.getCompletedAt());
    }

    private record CompletionContext(
            PracticePvsIntegration integration,
            PvsSyncRun run) {
    }
}
