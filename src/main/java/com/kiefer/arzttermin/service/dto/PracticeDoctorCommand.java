package com.kiefer.arzttermin.service.dto;

public record PracticeDoctorCommand(String displayName) {
    public PracticeDoctorCommand {
        displayName = displayName == null ? "" : displayName.strip();
        if (displayName.isBlank()) {
            throw new IllegalArgumentException("Der Name des Arztes darf nicht leer sein.");
        }
        if (displayName.length() > 160) {
            throw new IllegalArgumentException("Der Name des Arztes darf höchstens 160 Zeichen lang sein.");
        }
    }
}
