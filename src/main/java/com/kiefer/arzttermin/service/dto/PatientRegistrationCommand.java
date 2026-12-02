package com.kiefer.arzttermin.service.dto;

/** Raw signup input. Validation and normalization happen in the registration service. */
public record PatientRegistrationCommand(
        String displayName,
        String email,
        String postalCode,
        String city,
        String password,
        String passwordConfirmation,
        boolean privacyAccepted) {

    @Override
    public String toString() {
        return "PatientRegistrationCommand[redacted]";
    }
}
