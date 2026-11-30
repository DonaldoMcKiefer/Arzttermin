package com.kiefer.arzttermin.service.pvs;

record PvsReconciliationResult(
        int discoveredCount,
        int importedCount,
        int updatedCount,
        int skippedCount,
        int conflictCount) {

    PvsReconciliationResult {
        if (discoveredCount < 0 || importedCount < 0 || updatedCount < 0
                || skippedCount < 0 || conflictCount < 0) {
            throw new IllegalArgumentException("Reconciliation counts must not be negative");
        }
        if (importedCount + updatedCount + skippedCount != discoveredCount) {
            throw new IllegalArgumentException(
                    "Every discovered appointment must be imported, updated, or skipped");
        }
        if (conflictCount > skippedCount) {
            throw new IllegalArgumentException("Conflicts must be a subset of skipped appointments");
        }
    }
}
