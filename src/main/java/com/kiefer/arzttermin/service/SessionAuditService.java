package com.kiefer.arzttermin.service;

import com.kiefer.arzttermin.repository.UserSessionAuditRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Service
public class SessionAuditService {
    private final UserSessionAuditRepository audits;

    public SessionAuditService(UserSessionAuditRepository audits) {
        this.audits = audits;
    }

    @Transactional
    public void openIfAbsent(UUID auditId, Instant startedAt) {
        audits.insertIfAbsent(requireId(auditId), requireInstant(startedAt, "startedAt"));
    }

    @Transactional
    public void authenticate(UUID auditId, String username, Instant authenticatedAt) {
        UUID id = requireId(auditId);
        Instant eventTime = requireInstant(authenticatedAt, "authenticatedAt");
        String normalizedUsername = requireUsername(username);
        audits.insertIfAbsent(id, eventTime);
        audits.recordAuthentication(id, normalizedUsername, eventTime);
    }

    @Transactional
    public void touch(UUID auditId, Instant seenAt) {
        UUID id = requireId(auditId);
        Instant eventTime = requireInstant(seenAt, "seenAt");
        audits.insertIfAbsent(id, eventTime);
        audits.recordActivity(id, eventTime);
    }

    @Transactional
    public void close(UUID auditId, Instant endedAt) {
        UUID id = requireId(auditId);
        Instant eventTime = requireInstant(endedAt, "endedAt");
        audits.insertIfAbsent(id, eventTime);
        audits.close(id, eventTime);
    }

    private static UUID requireId(UUID auditId) {
        return Objects.requireNonNull(auditId, "auditId");
    }

    private static Instant requireInstant(Instant value, String field) {
        return Objects.requireNonNull(value, field);
    }

    private static String requireUsername(String username) {
        if (username == null || username.isBlank()) {
            throw new IllegalArgumentException("username must not be blank");
        }
        String normalized = username.trim();
        if (normalized.length() > 100) {
            throw new IllegalArgumentException("username must not exceed 100 characters");
        }
        return normalized;
    }
}
