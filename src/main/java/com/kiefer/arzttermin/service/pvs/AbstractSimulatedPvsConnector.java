package com.kiefer.arzttermin.service.pvs;

import com.kiefer.arzttermin.domain.AppointmentType;
import com.kiefer.arzttermin.domain.PvsIntegrationMode;
import com.kiefer.arzttermin.domain.PvsSyncTrigger;
import com.kiefer.arzttermin.domain.Specialty;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

abstract class AbstractSimulatedPvsConnector implements PvsConnector {

    @Override
    public final PvsIntegrationMode mode() {
        return PvsIntegrationMode.SIMULATION;
    }

    @Override
    public final PvsSyncResult synchronize(PvsSyncRequest request) {
        Objects.requireNonNull(request, "request");
        if (request.provider() != provider() || request.mode() != mode()) {
            throw new IllegalArgumentException("Sync request does not match connector");
        }
        int sampleSize = 8 + Math.floorMod(request.integrationId().hashCode(), 9);
        List<PvsAppointmentSnapshot> appointments = new ArrayList<>(sampleSize);
        Specialty[] specialties = Specialty.values();
        AppointmentType[] appointmentTypes = AppointmentType.values();
        for (int index = 0; index < sampleSize; index++) {
            PvsAppointmentStatus status = request.trigger() == PvsSyncTrigger.MANUAL && index == 0
                    ? PvsAppointmentStatus.CANCELLED
                    : PvsAppointmentStatus.SCHEDULED;
            appointments.add(new PvsAppointmentSnapshot(
                    "SIM-" + request.integrationId() + "-" + index,
                    request.fromInclusive()
                            .plus(Duration.ofDays(index + 1L))
                            .plus(Duration.ofMinutes(index * 15L)),
                    20 + (index % 3) * 10,
                    specialties[index % specialties.length],
                    appointmentTypes[index % appointmentTypes.length],
                    status));
        }
        return PvsSyncResult.providerBatch(
                appointments,
                "Simulationslauf erfolgreich; es wurden keine Daten im angebundenen PVS verändert.");
    }
}
