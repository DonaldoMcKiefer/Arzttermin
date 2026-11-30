package com.kiefer.arzttermin.service.pvs;

import com.kiefer.arzttermin.domain.PvsIntegrationMode;
import com.kiefer.arzttermin.domain.PvsProvider;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PvsConnectorRegistryTest {

    @Test
    void resolvesConnectorByProviderAndMode() {
        PvsConnector connector = connector(
                PvsProvider.MEDATIXX_HEALTHHUB,
                PvsIntegrationMode.SIMULATION);
        PvsConnectorRegistry registry = new PvsConnectorRegistry(List.of(connector));

        assertThat(registry.require(
                PvsProvider.MEDATIXX_HEALTHHUB,
                PvsIntegrationMode.SIMULATION)).isSameAs(connector);
    }

    @Test
    void rejectsDuplicateAndMissingRegistrations() {
        PvsConnector first = connector(PvsProvider.TOMEDO_PRO, PvsIntegrationMode.LIVE);
        PvsConnector duplicate = connector(PvsProvider.TOMEDO_PRO, PvsIntegrationMode.LIVE);

        assertThatThrownBy(() -> new PvsConnectorRegistry(List.of(first, duplicate)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Multiple PVS connectors");

        PvsConnectorRegistry registry = new PvsConnectorRegistry(List.of(first));
        assertThatThrownBy(() -> registry.require(
                PvsProvider.MEDATIXX_HEALTHHUB,
                PvsIntegrationMode.LIVE))
                .isInstanceOf(PvsConnectorException.class)
                .hasMessageContaining("kein PVS-Connector");
    }

    @Test
    void legacyConnectorExceptionTextIsNeverExposed() {
        PvsConnectorException exception = new PvsConnectorException(
                "Bearer secret-token patient=Max Mustermann");

        assertThat(exception.safeMessage())
                .isEqualTo(PvsConnectorFailure.TECHNICAL_FAILURE.safeMessage())
                .doesNotContain("secret-token", "Mustermann");
    }

    private static PvsConnector connector(PvsProvider provider, PvsIntegrationMode mode) {
        PvsConnector connector = mock(PvsConnector.class);
        when(connector.provider()).thenReturn(provider);
        when(connector.mode()).thenReturn(mode);
        return connector;
    }
}
