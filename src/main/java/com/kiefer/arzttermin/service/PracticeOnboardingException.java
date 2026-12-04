package com.kiefer.arzttermin.service;

public class PracticeOnboardingException extends RuntimeException {

    private final String code;

    public PracticeOnboardingException(String code) {
        super(code);
        this.code = code;
    }

    public String getCode() {
        return code;
    }
}
