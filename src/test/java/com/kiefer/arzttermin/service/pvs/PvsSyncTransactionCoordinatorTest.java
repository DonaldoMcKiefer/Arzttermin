package com.kiefer.arzttermin.service.pvs;

import com.kiefer.arzttermin.domain.AppointmentType;
import com.kiefer.arzttermin.domain.Practice;
import com.kiefer.arzttermin.domain.PracticePvsIntegration;
import com.kiefer.arzttermin.domain.PvsIntegrationMode;
import com.kiefer.arzttermin.domain.PvsIntegrationStatus;
import com.kiefer.arzttermin.domain.PvsProvider;
import com.kiefer.arzttermin.domain.PvsSyncRun;
import com.kiefer.arzttermin.domain.PvsSyncRunStatus;
import com.kiefer.arzttermin.domain.PvsSyncTrigger;
import com.kiefer.arzttermin.domain.Specialty;
import com.kiefer.arzttermin.repository.PracticePvsIntegrationRepository;
import com.kiefer.arzttermin.repository.PvsSyncRunRepository;
import com.kiefer.arzttermin.service.PortalException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PvsSyncTransactionCoordinatorTest {
    private static final ZoneId ZONE = ZoneId.of("Europe/Zurich");
    private static final Instant NOW = Instant.parse("2026-11-30T23:30:00Z");

    @Mock
    private PracticePvsIntegrationRepository integrations;
    @Mock
    private PvsSyncRunRepository syncRuns;
    @Mock
    private PvsAppointmentReconciler appointmentReconciler;

    private PvsSyncTransactionCoordinator coordinator;
    private PvsIntegrationProperties properties;

    @BeforeEach
    void setUp() {
        properties = new PvsIntegrationProperties();
        coordinator = new PvsSyncTransactionCoordinator(
                integrations,
                syncRuns,
                appointmentReconciler,
                properties,
                Clock.fixed(NOW, ZONE));
    }

    @Test
    void preparesLockedInitialSyncForExactlyThreeCalendarMonths() {
        UUID integrationId = UUID.randomUUID();
        UUID practiceId = UUID.randomUUID();
        UUID runId = UUID.randomUUID();
        PracticePvsIntegration integration = org.mockito.Mockito.mock(PracticePvsIntegration.class);
        Practice practice = org.mockito.Mockito.mock(Practice.class);
        PvsSyncRun persistedRun = org.mockito.Mockito.mock(PvsSyncRun.class);
        when(integrations.findByIdForUpdate(integrationId)).thenReturn(Optional.of(integration));
        when(integration.getStatus()).thenReturn(PvsIntegrationStatus.ACTIVE);
        when(integration.isSyncEnabled()).thenReturn(true);
        when(integration.getMode()).thenReturn(PvsIntegrationMode.SIMULATION);
        when(integration.getProvider()).thenReturn(PvsProvider.MEDATIXX_HEALTHHUB);
        when(integration.getId()).thenReturn(integrationId);
        when(integration.getPractice()).thenReturn(practice);
        when(integration.getExternalPracticeReference()).thenReturn("DEMO-" + practiceId);
        when(practice.getId()).thenReturn(practiceId);
        when(practice.getUsername()).thenReturn("praxis.demo");
        when(persistedRun.getId()).thenReturn(runId);
        when(syncRuns.saveAndFlush(any(PvsSyncRun.class))).thenReturn(persistedRun);

        PreparedPvsSync prepared = coordinator.prepare(integrationId, "portal.mia");

        Instant expectedUntil = ZonedDateTime.ofInstant(NOW, ZONE).plusMonths(3).toInstant();
        assertThat(prepared.request().fromInclusive()).isEqualTo(NOW);
        assertThat(prepared.request().untilExclusive()).isEqualTo(expectedUntil);
        assertThat(prepared.request().trigger()).isEqualTo(PvsSyncTrigger.INITIAL_IMPORT);
        assertThat(prepared.request().mode()).isEqualTo(PvsIntegrationMode.SIMULATION);
        verify(integration).markSyncStarted(NOW);
        ArgumentCaptor<PvsSyncRun> runCaptor = ArgumentCaptor.forClass(PvsSyncRun.class);
        verify(syncRuns).saveAndFlush(runCaptor.capture());
        assertThat(runCaptor.getValue().getWindowUntil()).isEqualTo(expectedUntil);
    }

    @Test
    void refusesToStartSyncUntilIntegrationIsActive() {
        UUID integrationId = UUID.randomUUID();
        PracticePvsIntegration integration = org.mockito.Mockito.mock(PracticePvsIntegration.class);
        when(integrations.findByIdForUpdate(integrationId)).thenReturn(Optional.of(integration));
        when(integration.getStatus()).thenReturn(PvsIntegrationStatus.PENDING_APPROVAL);

        assertThatThrownBy(() -> coordinator.prepare(integrationId, "portal.mia"))
                .isInstanceOf(PortalException.class)
                .hasMessageContaining("aktivierte");
        verify(integration, never()).markSyncStarted(any());
        verifyNoInteractions(syncRuns);
    }

    @Test
    void failureCompletesBothRunAndIntegrationUsingLockedRows() {
        UUID integrationId = UUID.randomUUID();
        UUID runId = UUID.randomUUID();
        PracticePvsIntegration integration = org.mockito.Mockito.mock(PracticePvsIntegration.class);
        PvsSyncRun run = org.mockito.Mockito.mock(PvsSyncRun.class);
        PreparedPvsSync prepared = prepared(integrationId, runId);
        when(integrations.findByIdForUpdate(integrationId)).thenReturn(Optional.of(integration));
        when(syncRuns.findByIdForUpdate(runId)).thenReturn(Optional.of(run));
        when(run.getIntegration()).thenReturn(integration);
        when(integration.getId()).thenReturn(integrationId);
        when(integration.getProvider()).thenReturn(PvsProvider.TOMEDO_PRO);
        when(integration.getLastSyncStatus()).thenReturn(PvsSyncRunStatus.RUNNING);
        when(integration.getLastSyncStartedAt()).thenReturn(NOW);
        when(run.getMode()).thenReturn(PvsIntegrationMode.LIVE);
        when(run.getStatus()).thenReturn(PvsSyncRunStatus.RUNNING);
        when(run.getTrigger()).thenReturn(PvsSyncTrigger.MANUAL);
        when(run.getId()).thenReturn(runId);
        when(run.getStartedAt()).thenReturn(NOW);

        coordinator.fail(prepared, "  Gateway\nfehlt  ");

        verify(run).fail("Gateway fehlt", NOW);
        verify(integration).recordSyncFailure(NOW, "Gateway fehlt");
    }

    @Test
    void recoversStaleRunningAuditBeforeStartingReplacementRun() {
        UUID integrationId = UUID.randomUUID();
        UUID practiceId = UUID.randomUUID();
        UUID replacementRunId = UUID.randomUUID();
        Instant staleStartedAt = NOW.minusSeconds(11 * 60L);
        PracticePvsIntegration integration = org.mockito.Mockito.mock(PracticePvsIntegration.class);
        Practice practice = org.mockito.Mockito.mock(Practice.class);
        PvsSyncRun staleRun = org.mockito.Mockito.mock(PvsSyncRun.class);
        PvsSyncRun replacementRun = org.mockito.Mockito.mock(PvsSyncRun.class);
        when(integrations.findByIdForUpdate(integrationId)).thenReturn(Optional.of(integration));
        when(integration.getId()).thenReturn(integrationId);
        when(integration.getStatus()).thenReturn(PvsIntegrationStatus.ACTIVE);
        when(integration.getLastSyncStatus()).thenReturn(PvsSyncRunStatus.RUNNING);
        when(integration.getLastSyncStartedAt()).thenReturn(staleStartedAt);
        when(integration.isSyncEnabled()).thenReturn(true);
        when(integration.getMode()).thenReturn(PvsIntegrationMode.SIMULATION);
        when(integration.getProvider()).thenReturn(PvsProvider.TOMEDO_PRO);
        when(integration.getPractice()).thenReturn(practice);
        when(integration.getExternalPracticeReference()).thenReturn("DEMO-" + practiceId);
        when(practice.getId()).thenReturn(practiceId);
        when(practice.getUsername()).thenReturn("praxis.demo");
        when(syncRuns.findFirstByIntegration_IdAndStatusOrderByStartedAtDesc(
                integrationId, PvsSyncRunStatus.RUNNING)).thenReturn(Optional.of(staleRun));
        when(syncRuns.saveAndFlush(any(PvsSyncRun.class))).thenReturn(replacementRun);
        when(replacementRun.getId()).thenReturn(replacementRunId);

        PreparedPvsSync prepared = coordinator.prepare(integrationId, "portal.mia");

        assertThat(prepared.runId()).isEqualTo(replacementRunId);
        verify(staleRun).fail(PvsSyncTransactionCoordinator.STALE_RUN_MESSAGE, NOW);
        verify(integration).recordSyncFailure(
                NOW, PvsSyncTransactionCoordinator.STALE_RUN_MESSAGE);
        verify(integration).markSyncStarted(NOW);
    }

    @Test
    void doesNotRecoverRunningSyncBeforeConfiguredTimeout() {
        UUID integrationId = UUID.randomUUID();
        PracticePvsIntegration integration = org.mockito.Mockito.mock(PracticePvsIntegration.class);
        when(integrations.findByIdForUpdate(integrationId)).thenReturn(Optional.of(integration));
        when(integration.getStatus()).thenReturn(PvsIntegrationStatus.ACTIVE);
        when(integration.getLastSyncStatus()).thenReturn(PvsSyncRunStatus.RUNNING);
        when(integration.getLastSyncStartedAt()).thenReturn(NOW.minusSeconds(9 * 60L));

        assertThatThrownBy(() -> coordinator.prepare(integrationId, "portal.mia"))
                .isInstanceOf(PortalException.class)
                .hasMessageContaining("läuft bereits");
        verifyNoInteractions(syncRuns);
    }

    @Test
    void completionReconcilesSnapshotsAndAuditsEveryResultCounter() {
        UUID integrationId = UUID.randomUUID();
        UUID runId = UUID.randomUUID();
        PracticePvsIntegration integration = org.mockito.Mockito.mock(PracticePvsIntegration.class);
        Practice practice = org.mockito.Mockito.mock(Practice.class);
        PvsSyncRun run = org.mockito.Mockito.mock(PvsSyncRun.class);
        PreparedPvsSync prepared = prepared(integrationId, runId);
        List<PvsAppointmentSnapshot> snapshots = List.of(
                snapshot("external-1", 1),
                snapshot("external-2", 2),
                snapshot("external-3", 3));
        PvsSyncResult connectorResult = PvsSyncResult.providerBatch(snapshots, "safe result");
        PvsReconciliationResult reconciled = new PvsReconciliationResult(3, 1, 1, 1, 1);
        when(integrations.findByIdForUpdate(integrationId)).thenReturn(Optional.of(integration));
        when(syncRuns.findByIdForUpdate(runId)).thenReturn(Optional.of(run));
        when(run.getIntegration()).thenReturn(integration);
        when(run.getId()).thenReturn(runId);
        when(run.getStatus()).thenReturn(PvsSyncRunStatus.RUNNING);
        when(run.getStartedAt()).thenReturn(NOW);
        when(run.getMode()).thenReturn(PvsIntegrationMode.LIVE);
        when(run.getTrigger()).thenReturn(PvsSyncTrigger.MANUAL);
        when(run.getDiscoveredCount()).thenReturn(3);
        when(run.getImportedCount()).thenReturn(1);
        when(run.getUpdatedCount()).thenReturn(1);
        when(run.getSkippedCount()).thenReturn(1);
        when(run.getConflictCount()).thenReturn(1);
        when(integration.getId()).thenReturn(integrationId);
        when(integration.getProvider()).thenReturn(PvsProvider.TOMEDO_PRO);
        when(integration.getPractice()).thenReturn(practice);
        when(integration.getLastSyncStatus()).thenReturn(PvsSyncRunStatus.RUNNING);
        when(integration.getLastSyncStartedAt()).thenReturn(NOW);
        when(appointmentReconciler.reconcile(
                practice,
                PvsProvider.TOMEDO_PRO,
                prepared.request().fromInclusive(),
                prepared.request().untilExclusive(),
                snapshots,
                NOW)).thenReturn(reconciled);

        var receipt = coordinator.complete(prepared, connectorResult);

        verify(run).complete(3, 1, 1, 1, 1, "safe result", NOW);
        verify(integration).recordSyncSuccess(NOW, "safe result");
        assertThat(receipt.discoveredCount()).isEqualTo(3);
        assertThat(receipt.importedCount()).isEqualTo(1);
        assertThat(receipt.updatedCount()).isEqualTo(1);
        assertThat(receipt.skippedCount()).isEqualTo(1);
        assertThat(receipt.conflictCount()).isEqualTo(1);
    }

    @Test
    void lateSupersededResultCannotImportAppointmentsOrOverwriteCurrentRun() {
        UUID integrationId = UUID.randomUUID();
        UUID runId = UUID.randomUUID();
        PracticePvsIntegration integration = org.mockito.Mockito.mock(PracticePvsIntegration.class);
        PvsSyncRun run = org.mockito.Mockito.mock(PvsSyncRun.class);
        PreparedPvsSync prepared = prepared(integrationId, runId);
        when(integrations.findByIdForUpdate(integrationId)).thenReturn(Optional.of(integration));
        when(syncRuns.findByIdForUpdate(runId)).thenReturn(Optional.of(run));
        when(run.getIntegration()).thenReturn(integration);
        when(run.getStatus()).thenReturn(PvsSyncRunStatus.RUNNING);
        when(run.getStartedAt()).thenReturn(NOW.minusSeconds(60));
        when(integration.getId()).thenReturn(integrationId);
        when(integration.getLastSyncStatus()).thenReturn(PvsSyncRunStatus.RUNNING);
        when(integration.getLastSyncStartedAt()).thenReturn(NOW);
        PvsSyncResult lateResult = PvsSyncResult.providerBatch(
                List.of(snapshot("late-external", 1)),
                "must not be imported");

        coordinator.complete(prepared, lateResult);

        verify(run).fail(any(String.class), eq(NOW));
        verifyNoInteractions(appointmentReconciler);
        verify(integration, never()).recordSyncSuccess(any(), any());
    }

    private static PreparedPvsSync prepared(UUID integrationId, UUID runId) {
        return new PreparedPvsSync(
                integrationId,
                runId,
                new PvsSyncRequest(
                        integrationId,
                        UUID.randomUUID(),
                        "praxis.demo",
                        "external-1",
                        PvsProvider.TOMEDO_PRO,
                        PvsIntegrationMode.LIVE,
                        PvsSyncTrigger.MANUAL,
                        NOW,
                        NOW.plusSeconds(3600)));
    }

    private static PvsAppointmentSnapshot snapshot(String externalId, long hoursFromNow) {
        return new PvsAppointmentSnapshot(
                externalId,
                NOW.plusSeconds(hoursFromNow * 3600),
                30,
                Specialty.GENERAL_MEDICINE,
                AppointmentType.CONSULTATION,
                PvsAppointmentStatus.SCHEDULED);
    }
}
