package com.kiefer.arzttermin.service.dto;

public record PracticeLocationCommand(
        String name,
        String street,
        String postalCode,
        String city
) {
    public PracticeLocationCommand {
        name = requireText(name, "Der Standortname", 120);
        street = requireText(street, "Die Straße", 180);
        postalCode = requireText(postalCode, "Die Postleitzahl", 10);
        city = requireText(city, "Der Ort", 120);
    }

    private static String requireText(String value, String label, int maximumLength) {
        String normalized = value == null ? "" : value.strip();
        if (normalized.isBlank()) {
            throw new IllegalArgumentException(label + " darf nicht leer sein.");
        }
        if (normalized.length() > maximumLength) {
            throw new IllegalArgumentException(
                    label + " darf höchstens " + maximumLength + " Zeichen lang sein.");
        }
        return normalized;
    }
}
