package com.kiefer.arzttermin.session;

import com.kiefer.arzttermin.service.SessionAuditService;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/**
 * Connects the servlet session lifecycle to the persistent audit trail.
 *
 * <p>The database identifier is an independent random UUID stored as a session
 * attribute. The actual servlet session id is never persisted and may safely be
 * rotated by Spring Security after authentication.</p>
 */
public final class SessionAuditTracker {

    static final String AUDIT_ID_ATTRIBUTE = SessionAuditTracker.class.getName() + ".id";
    static final String OPENED_ATTRIBUTE = SessionAuditTracker.class.getName() + ".opened";
    static final String USERNAME_ATTRIBUTE = SessionAuditTracker.class.getName() + ".username";
    static final String LAST_TOUCH_ATTRIBUTE = SessionAuditTracker.class.getName() + ".last-touch";
    static final Duration TOUCH_INTERVAL = Duration.ofMinutes(1);

    private final SessionAuditService auditService;
    private final Clock clock;

    public SessionAuditTracker(SessionAuditService auditService, Clock clock) {
        this.auditService = auditService;
        this.clock = clock;
    }

    UUID ensureOpen(HttpSession session) {
        synchronized (session) {
            UUID auditId = auditId(session);
            if (auditId == null) {
                auditId = UUID.randomUUID();
                session.setAttribute(AUDIT_ID_ATTRIBUTE, auditId);
            }
            if (!Boolean.TRUE.equals(session.getAttribute(OPENED_ATTRIBUTE))) {
                auditService.openIfAbsent(
                        auditId,
                        Instant.ofEpochMilli(session.getCreationTime()));
                session.setAttribute(OPENED_ATTRIBUTE, Boolean.TRUE);
            }
            return auditId;
        }
    }

    void authenticate(HttpSession session, Authentication authentication) {
        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {
            return;
        }
        synchronized (session) {
            String username = authentication.getName();
            if (username.equals(session.getAttribute(USERNAME_ATTRIBUTE))) {
                return;
            }
            UUID auditId = ensureOpen(session);
            auditService.authenticate(auditId, username, clock.instant());
            session.setAttribute(USERNAME_ATTRIBUTE, username);
        }
    }

    void touch(HttpSession session) {
        synchronized (session) {
            UUID auditId = ensureOpen(session);
            long now = clock.millis();
            Object previousValue = session.getAttribute(LAST_TOUCH_ATTRIBUTE);
            if (previousValue instanceof Long previous
                    && now - previous < TOUCH_INTERVAL.toMillis()) {
                return;
            }
            auditService.touch(auditId, Instant.ofEpochMilli(now));
            session.setAttribute(LAST_TOUCH_ATTRIBUTE, now);
        }
    }

    void close(HttpSession session) {
        synchronized (session) {
            UUID auditId = auditId(session);
            if (auditId == null) {
                auditId = UUID.randomUUID();
            }
            auditService.openIfAbsent(
                    auditId,
                    Instant.ofEpochMilli(session.getCreationTime()));
            auditService.close(auditId, clock.instant());
        }
    }

    private UUID auditId(HttpSession session) {
        Object value = session.getAttribute(AUDIT_ID_ATTRIBUTE);
        return value instanceof UUID id ? id : null;
    }
}
