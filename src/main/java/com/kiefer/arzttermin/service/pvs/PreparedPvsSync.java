package com.kiefer.arzttermin.service.pvs;

import java.util.Objects;
import java.util.UUID;

record PreparedPvsSync(UUID integrationId, UUID runId, PvsSyncRequest request) {
    PreparedPvsSync {
        Objects.requireNonNull(integrationId, "integrationId");
        Objects.requireNonNull(runId, "runId");
        Objects.requireNonNull(request, "request");
    }
}
