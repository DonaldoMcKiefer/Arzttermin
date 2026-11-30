package com.kiefer.arzttermin.service.pvs;

import com.kiefer.arzttermin.domain.PvsIntegrationMode;
import com.kiefer.arzttermin.domain.PvsProvider;
import org.springframework.stereotype.Component;

import java.util.Objects;

/**
 * Explicit safe placeholder until a contractually approved tomedo gateway is
 * supplied. No undocumented URL or authentication protocol is assumed here.
 */
@Component
public class TomedoProLiveConnector implements PvsConnector {
    private final PvsIntegrationProperties properties;
    private final TomedoProGateway gateway;

    public TomedoProLiveConnector(
            PvsIntegrationProperties properties,
            TomedoProGateway gateway) {
        this.properties = properties;
        this.gateway = gateway;
    }

    @Override
    public PvsProvider provider() {
        return PvsProvider.TOMEDO_PRO;
    }

    @Override
    public PvsIntegrationMode mode() {
        return PvsIntegrationMode.LIVE;
    }

    @Override
    public PvsSyncResult synchronize(PvsSyncRequest request) {
        Objects.requireNonNull(request, "request");
        if (request.provider() != provider() || request.mode() != mode()) {
            throw new IllegalArgumentException("Sync request does not match connector");
        }
        if (request.externalPracticeReference() == null
                || request.externalPracticeReference().startsWith("DEMO-")) {
            throw new PvsConnectorException(PvsConnectorFailure.EXTERNAL_REFERENCE_MISSING);
        }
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
            return new PvsSyncResult(
                    result.discoveredCount(),
                    result.importedCount(),
                    result.updatedCount(),
                    result.skippedCount(),
                    result.conflictCount(),
                    "Live-Synchronisierung über tomedo Pro abgeschlossen.",
                    result.appointments());
        } catch (RuntimeException exception) {
            throw new PvsConnectorException(PvsConnectorFailure.GATEWAY_REQUEST_FAILED, exception);
        }
    }
}
