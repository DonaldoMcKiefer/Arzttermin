package com.kiefer.arzttermin.domain;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PvsIntegrationTest {

    private static final Instant REQUESTED_AT = Instant.parse("2026-11-30T09:00:00Z");
    private static final Instant ACTIVATED_AT = Instant.parse("2026-11-30T10:00:00Z");

    @Test
    void firstActivationIsRecordedAndRetryIsIdempotent() {
        PracticePvsIntegration integration = pendingIntegration();

        boolean firstActivation = integration.activate(
                "staff.admin", ACTIVATED_AT, PvsIntegrationMode.LIVE, "LIVE-4711");
        boolean retry = integration.activate(
                "another.admin", ACTIVATED_AT.plusSeconds(60), PvsIntegrationMode.SIMULATION, null);

        assertThat(firstActivation).isTrue();
        assertThat(retry).isFalse();
        assertThat(integration.getStatus()).isEqualTo(PvsIntegrationStatus.ACTIVE);
        assertThat(integration.getMode()).isEqualTo(PvsIntegrationMode.LIVE);
        assertThat(integration.getActivatedAt()).isEqualTo(ACTIVATED_AT);
        assertThat(integration.getActivatedBy()).isEqualTo("staff.admin");
        assertThat(integration.getExternalPracticeReference()).isEqualTo("LIVE-4711");
    }

    @Test
    void requestDetailsMayChangeBeforeActivationButProviderNeverCan() {
        PracticePvsIntegration integration = pendingIntegration();
        integration.changePendingRequest(
                PvsProvider.MEDATIXX_HEALTHHUB,
                PvsIntegrationMode.LIVE,
                "MEDATIXX-4711",
                "praxis.demo",
                REQUESTED_AT.plusSeconds(60));

        assertThatThrownBy(() -> integration.changePendingRequest(
                PvsProvider.TOMEDO_PRO,
                PvsIntegrationMode.LIVE,
                null,
                "praxis.demo",
                REQUESTED_AT.plusSeconds(120)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("provider cannot be changed");

        assertThat(integration.getExternalPracticeReference()).isEqualTo("MEDATIXX-4711");

        integration.activate("staff.admin", ACTIVATED_AT, PvsIntegrationMode.SIMULATION);

        assertThat(integration.getProvider()).isEqualTo(PvsProvider.MEDATIXX_HEALTHHUB);
        assertThat(integration.getExternalPracticeReference())
                .isEqualTo("DEMO-b5dce87d-00d5-4b6c-a0c5-7ed6e7988b4d");
        assertThatThrownBy(() -> integration.changePendingRequest(
                PvsProvider.MEDATIXX_HEALTHHUB,
                PvsIntegrationMode.LIVE,
                null,
                "praxis.demo",
                ACTIVATED_AT.plusSeconds(1)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("cannot be changed");
    }

    @Test
    void suspendAndResumeKeepInitialApprovalAuditAndBlockSyncWhileSuspended() {
        PracticePvsIntegration integration = activeIntegration();
        integration.suspend("staff.admin", ACTIVATED_AT.plusSeconds(60));

        assertThat(integration.getStatus()).isEqualTo(PvsIntegrationStatus.SUSPENDED);
        assertThatThrownBy(() -> integration.markSyncStarted(ACTIVATED_AT.plusSeconds(90)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("active integration");

        integration.resume("staff.second", ACTIVATED_AT.plusSeconds(120));

        assertThat(integration.getStatus()).isEqualTo(PvsIntegrationStatus.ACTIVE);
        assertThat(integration.getActivatedAt()).isEqualTo(ACTIVATED_AT);
        assertThat(integration.getActivatedBy()).isEqualTo("staff.admin");
    }

    @Test
    void syncRunCapturesModeWindowCountersAndCannotBeCompletedTwice() {
        PracticePvsIntegration integration = activeIntegration();
        Instant from = Instant.parse("2026-12-01T00:00:00Z");
        Instant until = Instant.parse("2027-03-01T00:00:00Z");
        Instant startedAt = ACTIVATED_AT.plusSeconds(60);
        PvsSyncRun run = new PvsSyncRun(
                integration,
                PvsSyncTrigger.INITIAL_IMPORT,
                "staff.admin",
                PvsIntegrationMode.SIMULATION,
                from,
                until,
                startedAt);

        run.complete(120, 70, 25, 20, 5, "Simulation erfolgreich", startedAt.plusSeconds(5));

        assertThat(run.getStatus()).isEqualTo(PvsSyncRunStatus.SUCCEEDED);
        assertThat(run.getDiscoveredCount()).isEqualTo(120);
        assertThat(run.getImportedCount()).isEqualTo(70);
        assertThat(run.getConflictCount()).isEqualTo(5);
        assertThatThrownBy(() -> run.fail("too late", startedAt.plusSeconds(6)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("cannot be changed");
    }

    @Test
    void integrationTracksLastSyncWithoutLosingLastSuccessfulTimestampOnFailure() {
        PracticePvsIntegration integration = activeIntegration();
        Instant firstStart = ACTIVATED_AT.plusSeconds(60);
        Instant firstEnd = firstStart.plusSeconds(5);

        integration.markSyncStarted(firstStart);
        integration.recordSyncSuccess(firstEnd, "OK");
        integration.markSyncStarted(firstEnd.plusSeconds(60));
        integration.recordSyncFailure(firstEnd.plusSeconds(65), "Timeout");

        assertThat(integration.getLastSyncStatus()).isEqualTo(PvsSyncRunStatus.FAILED);
        assertThat(integration.getLastSyncMessage()).isEqualTo("Timeout");
        assertThat(integration.getLastSuccessfulSyncAt()).isEqualTo(firstEnd);
    }

    @Test
    void runRejectsInvalidRangesAndNegativeCounters() {
        PracticePvsIntegration integration = activeIntegration();

        assertThatThrownBy(() -> new PvsSyncRun(
                integration,
                PvsSyncTrigger.MANUAL,
                "staff.admin",
                PvsIntegrationMode.SIMULATION,
                ACTIVATED_AT,
                ACTIVATED_AT,
                ACTIVATED_AT))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("rangeUntil");

        PvsSyncRun run = new PvsSyncRun(
                integration,
                PvsSyncTrigger.MANUAL,
                "staff.admin",
                PvsIntegrationMode.SIMULATION,
                ACTIVATED_AT,
                ACTIVATED_AT.plusSeconds(3600),
                ACTIVATED_AT);
        assertThatThrownBy(() -> run.complete(-1, 0, 0, 0, 0, null, ACTIVATED_AT))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("discoveredCount");
    }

    private static PracticePvsIntegration pendingIntegration() {
        return new PracticePvsIntegration(
                practice(),
                PvsProvider.MEDATIXX_HEALTHHUB,
                PvsIntegrationMode.SIMULATION,
                null,
                "praxis.demo",
                REQUESTED_AT);
    }

    private static PracticePvsIntegration activeIntegration() {
        PracticePvsIntegration integration = pendingIntegration();
        integration.activate("staff.admin", ACTIVATED_AT, PvsIntegrationMode.SIMULATION);
        return integration;
    }

    private static Practice practice() {
        Practice practice = new Practice(
                "praxis.demo",
                "Praxis Demo",
                "Testweg 1",
                "10115",
                "Berlin",
                "+49 30 000000",
                52.52,
                13.4);
        ReflectionTestUtils.setField(
                practice, "id", UUID.fromString("b5dce87d-00d5-4b6c-a0c5-7ed6e7988b4d"));
        return practice;
    }
}
