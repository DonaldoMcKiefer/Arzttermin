package com.kiefer.arzttermin.service.pvs;

import com.kiefer.arzttermin.domain.PvsIntegrationMode;
import com.kiefer.arzttermin.domain.PvsProvider;
import org.springframework.stereotype.Component;

import java.util.Objects;

@Component
public class MedatixxHealthHubLiveConnector implements PvsConnector {
    private final PvsIntegrationProperties properties;
    private final MedatixxHealthHubGateway gateway;

    public MedatixxHealthHubLiveConnector(
            PvsIntegrationProperties properties,
            MedatixxHealthHubGateway gateway) {
        this.properties = properties;
        this.gateway = gateway;
    }

    @Override
    public PvsProvider provider() {
        return PvsProvider.MEDATIXX_HEALTHHUB;
    }

    @Override
    public PvsIntegrationMode mode() {
        return PvsIntegrationMode.LIVE;
    }

    @Override
    public PvsSyncResult synchronize(PvsSyncRequest request) {
        validateRequest(request);
        requireLivePracticeReference(request);
        if (!properties.isLiveEnabled()) {
            throw new PvsConnectorException(PvsConnectorFailure.GLOBAL_LIVE_DISABLED);
        }
        if (!properties.isProviderEnabled(provider())) {
            throw new PvsConnectorException(PvsConnectorFailure.PROVIDER_NOT_ENABLED);
        }
        if (!gateway.isConfigured()) {
            throw new PvsConnectorException(PvsConnectorFailure.GATEWAY_NOT_CONFIGURED);
        }
        try {
            PvsSyncResult result = Objects.requireNonNull(
                    gateway.synchronize(request), "gateway result");
            return operatorSafeResult(result,
                    "Live-Synchronisierung über medatixx HealthHub abgeschlossen.");
        } catch (RuntimeException exception) {
            throw new PvsConnectorException(PvsConnectorFailure.GATEWAY_REQUEST_FAILED, exception);
        }
    }

    private void requireLivePracticeReference(PvsSyncRequest request) {
        String reference = request.externalPracticeReference();
        if (reference == null || reference.startsWith("DEMO-")) {
            throw new PvsConnectorException(PvsConnectorFailure.EXTERNAL_REFERENCE_MISSING);
        }
    }

    private void validateRequest(PvsSyncRequest request) {
        Objects.requireNonNull(request, "request");
        if (request.provider() != provider() || request.mode() != mode()) {
            throw new IllegalArgumentException("Sync request does not match connector");
        }
    }

    private static PvsSyncResult operatorSafeResult(PvsSyncResult result, String message) {
        return new PvsSyncResult(
                result.discoveredCount(),
                result.importedCount(),
                result.updatedCount(),
                result.skippedCount(),
                result.conflictCount(),
                message,
                result.appointments());
    }
}
