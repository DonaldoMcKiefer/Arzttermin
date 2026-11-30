package com.kiefer.arzttermin.service.pvs;

import com.kiefer.arzttermin.domain.PvsIntegrationMode;
import com.kiefer.arzttermin.domain.PvsProvider;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Component
public class PvsConnectorRegistry {
    private final Map<ConnectorKey, PvsConnector> connectors;

    public PvsConnectorRegistry(List<PvsConnector> connectors) {
        Objects.requireNonNull(connectors, "connectors");
        Map<ConnectorKey, PvsConnector> indexed = new HashMap<>();
        for (PvsConnector connector : connectors) {
            PvsConnector required = Objects.requireNonNull(connector, "connector");
            ConnectorKey key = new ConnectorKey(required.provider(), required.mode());
            PvsConnector duplicate = indexed.putIfAbsent(key, required);
            if (duplicate != null) {
                throw new IllegalStateException("Multiple PVS connectors registered for "
                        + key.provider() + " in mode " + key.mode());
            }
        }
        this.connectors = Map.copyOf(indexed);
    }

    public PvsConnector require(PvsProvider provider, PvsIntegrationMode mode) {
        ConnectorKey key = new ConnectorKey(provider, mode);
        PvsConnector connector = connectors.get(key);
        if (connector == null) {
            throw new PvsConnectorException(PvsConnectorFailure.CONNECTOR_NOT_REGISTERED);
        }
        return connector;
    }

    private record ConnectorKey(PvsProvider provider, PvsIntegrationMode mode) {
        private ConnectorKey {
            Objects.requireNonNull(provider, "provider");
            Objects.requireNonNull(mode, "mode");
        }
    }
}
