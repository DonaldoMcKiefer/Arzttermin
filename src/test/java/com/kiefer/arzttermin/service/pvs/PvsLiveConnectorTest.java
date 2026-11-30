package com.kiefer.arzttermin.service.pvs;

import com.kiefer.arzttermin.domain.PvsIntegrationMode;
import com.kiefer.arzttermin.domain.PvsProvider;
import com.kiefer.arzttermin.domain.PvsSyncTrigger;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class PvsLiveConnectorTest {

    @Test
    void medatixxRequiresBothGlobalAndProviderConfiguration() {
        PvsIntegrationProperties properties = liveProperties();
        MedatixxHealthHubGateway gateway = mock(MedatixxHealthHubGateway.class);
        MedatixxHealthHubLiveConnector connector =
                new MedatixxHealthHubLiveConnector(properties, gateway);
        PvsSyncRequest request = request(PvsProvider.MEDATIXX_HEALTHHUB, "tenant-42");

        assertThatThrownBy(() -> connector.synchronize(request))
                .isInstanceOf(PvsConnectorException.class)
                .hasMessageContaining("nicht freigeschaltet");
        verifyNoInteractions(gateway);

        properties.setMedatixxHealthhubEnabled(true);
        when(gateway.isConfigured()).thenReturn(false);
        assertThatThrownBy(() -> connector.synchronize(request))
                .isInstanceOf(PvsConnectorException.class)
                .hasMessageContaining("nicht konfiguriert");
    }

    @Test
    void medatixxDelegatesToConfiguredGatewayWithoutCredentialsInRequest() {
        PvsIntegrationProperties properties = liveProperties();
        properties.setMedatixxHealthhubEnabled(true);
        MedatixxHealthHubGateway gateway = mock(MedatixxHealthHubGateway.class);
        when(gateway.isConfigured()).thenReturn(true);
        PvsSyncRequest request = request(PvsProvider.MEDATIXX_HEALTHHUB, "tenant-42");
        PvsSyncResult expected = new PvsSyncResult(7, 5, 1, 1, "Synchronisiert");
        when(gateway.synchronize(request)).thenReturn(expected);

        PvsSyncResult result = new MedatixxHealthHubLiveConnector(properties, gateway)
                .synchronize(request);

        assertThat(result.discoveredCount()).isEqualTo(expected.discoveredCount());
        assertThat(result.importedCount()).isEqualTo(expected.importedCount());
        assertThat(result.message()).isEqualTo(
                "Live-Synchronisierung über medatixx HealthHub abgeschlossen.");
        verify(gateway).synchronize(request);
    }

    @Test
    void liveConnectorRejectsDemoReferenceBeforeCallingGateway() {
        PvsIntegrationProperties properties = liveProperties();
        properties.setMedatixxHealthhubEnabled(true);
        MedatixxHealthHubGateway gateway = mock(MedatixxHealthHubGateway.class);
        MedatixxHealthHubLiveConnector connector =
                new MedatixxHealthHubLiveConnector(properties, gateway);

        assertThatThrownBy(() -> connector.synchronize(
                request(PvsProvider.MEDATIXX_HEALTHHUB, "DEMO-123")))
                .isInstanceOf(PvsConnectorException.class)
                .hasMessageContaining("Praxisreferenz");
        verifyNoInteractions(gateway);
    }

    @Test
    void gatewayExceptionDetailsAreDiscardedAtTrustBoundary() {
        PvsIntegrationProperties properties = liveProperties();
        properties.setMedatixxHealthhubEnabled(true);
        MedatixxHealthHubGateway gateway = mock(MedatixxHealthHubGateway.class);
        when(gateway.isConfigured()).thenReturn(true);
        PvsSyncRequest request = request(PvsProvider.MEDATIXX_HEALTHHUB, "tenant-42");
        when(gateway.synchronize(request))
                .thenThrow(new IllegalStateException("Bearer secret-token patient=Max"));

        assertThatThrownBy(() -> new MedatixxHealthHubLiveConnector(properties, gateway)
                .synchronize(request))
                .isInstanceOf(PvsConnectorException.class)
                .hasMessage(PvsConnectorFailure.GATEWAY_REQUEST_FAILED.safeMessage())
                .hasMessageNotContaining("secret-token")
                .hasMessageNotContaining("Max");
    }

    @Test
    void tomedoUsesDeploymentGatewayWhenConfigured() {
        PvsIntegrationProperties properties = liveProperties();
        properties.setTomedoProEnabled(true);
        TomedoProGateway gateway = mock(TomedoProGateway.class);
        when(gateway.isConfigured()).thenReturn(true);
        PvsSyncRequest request = request(PvsProvider.TOMEDO_PRO, "practice-a");
        PvsSyncResult expected = new PvsSyncResult(2, 2, 0, 0, null);
        when(gateway.synchronize(request)).thenReturn(expected);

        PvsSyncResult result = new TomedoProLiveConnector(properties, gateway).synchronize(request);
        assertThat(result.discoveredCount()).isEqualTo(2);
        assertThat(result.message()).isEqualTo(
                "Live-Synchronisierung über tomedo Pro abgeschlossen.");
    }

    private static PvsIntegrationProperties liveProperties() {
        PvsIntegrationProperties properties = new PvsIntegrationProperties();
        properties.setLiveEnabled(true);
        return properties;
    }

    private static PvsSyncRequest request(PvsProvider provider, String reference) {
        Instant from = Instant.parse("2026-11-30T10:00:00Z");
        return new PvsSyncRequest(
                UUID.randomUUID(),
                UUID.randomUUID(),
                "praxis.demo",
                reference,
                provider,
                PvsIntegrationMode.LIVE,
                PvsSyncTrigger.INITIAL_IMPORT,
                from,
                from.plusSeconds(3600));
    }
}
