package com.kiefer.arzttermin.service.dto;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** Read-only projection used by the staff session log. */
public record SessionAuditView(
        UUID id,
        String username,
        Instant startedAt,
        Instant authenticatedAt,
        Instant lastSeenAt,
        Instant endedAt) {

    public SessionAuditView {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(startedAt, "startedAt");
        Objects.requireNonNull(lastSeenAt, "lastSeenAt");
    }

    public Status status() {
        return endedAt == null ? Status.OPEN : Status.ENDED;
    }

    public enum Status {
        OPEN,
        ENDED
    }
}
