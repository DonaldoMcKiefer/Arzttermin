package com.kiefer.arzttermin.service.pvs;

import com.kiefer.arzttermin.domain.AppointmentType;
import com.kiefer.arzttermin.domain.Specialty;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PvsSyncResultTest {

    @Test
    void providerBatchCarriesOnlyValidatedNormalizedSnapshots() {
        PvsAppointmentSnapshot snapshot = new PvsAppointmentSnapshot(
                "opaque-1", Instant.parse("2026-12-01T09:00:00Z"), 20,
                Specialty.GENERAL_MEDICINE, AppointmentType.CONSULTATION,
                PvsAppointmentStatus.SCHEDULED);

        PvsSyncResult result = PvsSyncResult.providerBatch(List.of(snapshot), "safe");

        assertThat(result.discoveredCount()).isOne();
        assertThat(result.appointments()).containsExactly(snapshot);
        assertThat(result.importedCount()).isZero();
    }

    @Test
    void resultEnforcesCounterInvariants() {
        assertThatThrownBy(() -> new PvsSyncResult(1, 1, 1, 0, 0, "invalid"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("must not exceed");
        assertThatThrownBy(() -> new PvsSyncResult(2, 0, 0, 1, 2, "invalid"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("conflictCount");
    }
}
