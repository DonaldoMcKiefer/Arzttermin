package com.kiefer.arzttermin.service.pvs;

import java.util.List;

public record PvsSyncResult(
        int discoveredCount,
        int importedCount,
        int updatedCount,
        int skippedCount,
        int conflictCount,
        String message,
        List<PvsAppointmentSnapshot> appointments) {

    public PvsSyncResult {
        requireNonNegative(discoveredCount, "discoveredCount");
        requireNonNegative(importedCount, "importedCount");
        requireNonNegative(updatedCount, "updatedCount");
        requireNonNegative(skippedCount, "skippedCount");
        requireNonNegative(conflictCount, "conflictCount");
        if ((long) importedCount + updatedCount + skippedCount > discoveredCount) {
            throw new IllegalArgumentException(
                    "importedCount + updatedCount + skippedCount must not exceed discoveredCount");
        }
        if (conflictCount > skippedCount) {
            throw new IllegalArgumentException("conflictCount must not exceed skippedCount");
        }
        message = normalizeMessage(message);
        appointments = appointments == null ? List.of() : List.copyOf(appointments);
        if (!appointments.isEmpty() && appointments.size() != discoveredCount) {
            throw new IllegalArgumentException(
                    "appointments size must equal discoveredCount when snapshots are present");
        }
    }

    public PvsSyncResult(
            int discoveredCount,
            int importedCount,
            int updatedCount,
            int skippedCount,
            int conflictCount,
            String message) {
        this(discoveredCount, importedCount, updatedCount, skippedCount,
                conflictCount, message, List.of());
    }

    public PvsSyncResult(
            int discoveredCount,
            int importedCount,
            int updatedCount,
            int skippedCount,
            String message) {
        this(discoveredCount, importedCount, updatedCount, skippedCount,
                0, message, List.of());
    }

    public static PvsSyncResult providerBatch(
            List<PvsAppointmentSnapshot> appointments,
            String operatorSafeMessage) {
        List<PvsAppointmentSnapshot> snapshots = appointments == null
                ? List.of() : List.copyOf(appointments);
        return new PvsSyncResult(
                snapshots.size(), 0, 0, 0, 0,
                operatorSafeMessage, snapshots);
    }

    public static PvsSyncResult reconciled(
            int discoveredCount,
            int importedCount,
            int updatedCount,
            int skippedCount,
            int conflictCount,
            String operatorSafeMessage) {
        return new PvsSyncResult(
                discoveredCount, importedCount, updatedCount, skippedCount,
                conflictCount, operatorSafeMessage, List.of());
    }

    private static void requireNonNegative(int value, String field) {
        if (value < 0) {
            throw new IllegalArgumentException(field + " must not be negative");
        }
    }

    private static String normalizeMessage(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String normalized = value.replaceAll("[\\r\\n\\t]+", " ").trim();
        return normalized.length() <= 500 ? normalized : normalized.substring(0, 500);
    }
}
