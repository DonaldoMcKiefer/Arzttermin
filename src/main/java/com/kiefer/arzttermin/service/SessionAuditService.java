package com.kiefer.arzttermin.service;

import com.kiefer.arzttermin.domain.UserSessionAudit;
import com.kiefer.arzttermin.repository.UserSessionAuditRepository;
import com.kiefer.arzttermin.service.dto.SessionAuditView;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Service
public class SessionAuditService {
    private static final int MAX_PAGE_SIZE = 100;

    private final UserSessionAuditRepository audits;

    public SessionAuditService(UserSessionAuditRepository audits) {
        this.audits = audits;
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('STAFF')")
    public Page<SessionAuditView> findSessions(Pageable pageable) {
        Objects.requireNonNull(pageable, "pageable");
        if (pageable.isUnpaged()) {
            throw new IllegalArgumentException("pageable must be paged");
        }
        if (pageable.getPageSize() < 1 || pageable.getPageSize() > MAX_PAGE_SIZE) {
            throw new IllegalArgumentException("page size must be between 1 and " + MAX_PAGE_SIZE);
        }
        Pageable normalizedPage = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize());
        return audits.findAllByOrderByStartedAtDescIdDesc(normalizedPage)
                .map(SessionAuditService::toView);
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

    private static SessionAuditView toView(UserSessionAudit audit) {
        return new SessionAuditView(
                audit.getId(),
                audit.getUsername(),
                audit.getStartedAt(),
                audit.getAuthenticatedAt(),
                audit.getLastSeenAt(),
                audit.getEndedAt());
    }
}
