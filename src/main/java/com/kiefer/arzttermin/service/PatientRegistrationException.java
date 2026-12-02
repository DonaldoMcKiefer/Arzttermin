package com.kiefer.arzttermin.service;

public final class PatientRegistrationException extends RuntimeException {

    private final PatientRegistrationFailure failure;

    public PatientRegistrationException(PatientRegistrationFailure failure) {
        super(failure.name());
        this.failure = failure;
    }

    public PatientRegistrationFailure getFailure() {
        return failure;
    }
}
