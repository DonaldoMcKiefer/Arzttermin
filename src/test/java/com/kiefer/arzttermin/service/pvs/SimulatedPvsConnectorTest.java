package com.kiefer.arzttermin.service.pvs;

import com.kiefer.arzttermin.domain.PvsIntegrationMode;
import com.kiefer.arzttermin.domain.PvsProvider;
import com.kiefer.arzttermin.domain.PvsSyncTrigger;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class SimulatedPvsConnectorTest {

    @Test
    void simulationReturnsDeterministicNormalizedAppointmentsInsideTheRequestedWindow() {
        UUID integrationId = UUID.randomUUID();
        Instant from = Instant.parse("2026-11-30T10:00:00Z");
        PvsSyncRequest request = new PvsSyncRequest(
                integrationId,
                UUID.randomUUID(),
                "praxis.demo",
                "DEMO-practice",
                PvsProvider.MEDATIXX_HEALTHHUB,
                PvsIntegrationMode.SIMULATION,
                PvsSyncTrigger.INITIAL_IMPORT,
                from,
                from.plus(Duration.ofDays(90)));
        SimulatedMedatixxHealthHubConnector connector =
                new SimulatedMedatixxHealthHubConnector();

        PvsSyncResult first = connector.synchronize(request);
        PvsSyncResult repeated = connector.synchronize(request);

        assertThat(first.appointments()).isEqualTo(repeated.appointments());
        assertThat(first.appointments()).hasSize(first.discoveredCount()).isNotEmpty();
        assertThat(first.appointments()).allSatisfy(snapshot -> {
            assertThat(snapshot.externalAppointmentId()).startsWith("SIM-" + integrationId);
            assertThat(snapshot.startsAt()).isAfterOrEqualTo(request.fromInclusive());
            assertThat(snapshot.startsAt()).isBefore(request.untilExclusive());
            assertThat(snapshot.status()).isEqualTo(PvsAppointmentStatus.SCHEDULED);
        });
    }

    @Test
    void laterSimulationContainsAnExplicitCancellationForReconciliation() {
        Instant from = Instant.parse("2026-11-30T10:00:00Z");
        PvsSyncRequest request = new PvsSyncRequest(
                UUID.randomUUID(), UUID.randomUUID(), "praxis.demo", "DEMO-practice",
                PvsProvider.TOMEDO_PRO, PvsIntegrationMode.SIMULATION,
                PvsSyncTrigger.MANUAL, from, from.plus(Duration.ofDays(90)));

        PvsSyncResult result = new SimulatedTomedoProConnector().synchronize(request);

        assertThat(result.appointments().getFirst().status())
                .isEqualTo(PvsAppointmentStatus.CANCELLED);
    }
}
