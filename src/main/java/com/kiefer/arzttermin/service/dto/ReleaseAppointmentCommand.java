package com.kiefer.arzttermin.service.dto;

import com.kiefer.arzttermin.domain.BillingType;

import java.util.Set;

public record ReleaseAppointmentCommand(
        Set<BillingType> acceptedBillingTypes,
        boolean acceptsNewPatients,
        String treatmentCostInformation
) {
    public ReleaseAppointmentCommand {
        acceptedBillingTypes = acceptedBillingTypes == null ? Set.of() : Set.copyOf(acceptedBillingTypes);
        if (acceptedBillingTypes.isEmpty()) {
            throw new IllegalArgumentException("Mindestens eine Abrechnungsart ist erforderlich.");
        }
        treatmentCostInformation = treatmentCostInformation == null ? "" : treatmentCostInformation.trim();
        if (treatmentCostInformation.length() > 300) {
            throw new IllegalArgumentException("Der Hinweis zu Behandlungskosten darf höchstens 300 Zeichen lang sein.");
        }
    }
}
