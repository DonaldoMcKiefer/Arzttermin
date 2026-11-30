package com.kiefer.arzttermin.service.dto;

import java.util.Objects;
import java.util.UUID;

public record PracticeRoomCommand(UUID locationId, String name) {
    public PracticeRoomCommand {
        Objects.requireNonNull(locationId, "locationId");
        name = name == null ? "" : name.strip();
        if (name.isBlank()) {
            throw new IllegalArgumentException("Der Raumname darf nicht leer sein.");
        }
        if (name.length() > 120) {
            throw new IllegalArgumentException("Der Raumname darf höchstens 120 Zeichen lang sein.");
        }
    }
}
