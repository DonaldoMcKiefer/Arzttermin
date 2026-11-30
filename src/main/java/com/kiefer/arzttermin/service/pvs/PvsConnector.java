package com.kiefer.arzttermin.service.pvs;

import com.kiefer.arzttermin.domain.PvsIntegrationMode;
import com.kiefer.arzttermin.domain.PvsProvider;

/**
 * Provider adapter used by the PVS orchestration service.
 *
 * <p>Connectors receive only stable practice identifiers and a time window.
 * Credentials remain an infrastructure concern of a live gateway and must
 * never be stored in a sync request or result. Provider appointments must be
 * returned as normalized {@link PvsAppointmentSnapshot} values in the result;
 * imported/updated counters are calculated only after local reconciliation.</p>
 */
public interface PvsConnector {

    PvsProvider provider();

    PvsIntegrationMode mode();

    PvsSyncResult synchronize(PvsSyncRequest request);
}
