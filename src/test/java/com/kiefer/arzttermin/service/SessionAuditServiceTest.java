package com.kiefer.arzttermin.service;

import com.kiefer.arzttermin.repository.UserSessionAuditRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class SessionAuditServiceTest {

    @Mock
    private UserSessionAuditRepository audits;

    @Test
    void opensSessionIdempotently() {
        SessionAuditService service = new SessionAuditService(audits);
        UUID id = UUID.randomUUID();
        Instant startedAt = Instant.parse("2026-11-30T10:15:30Z");

        service.openIfAbsent(id, startedAt);

        verify(audits).insertIfAbsent(id, startedAt);
    }

    @Test
    void authenticationRepairsMissingStartBeforeRecordingUser() {
        SessionAuditService service = new SessionAuditService(audits);
        UUID id = UUID.randomUUID();
        Instant authenticatedAt = Instant.parse("2026-11-30T10:16:30Z");

        service.authenticate(id, "  patient  ", authenticatedAt);

        InOrder ordered = inOrder(audits);
        ordered.verify(audits).insertIfAbsent(id, authenticatedAt);
        ordered.verify(audits).recordAuthentication(id, "patient", authenticatedAt);
    }

    @Test
    void activityAndCloseRepairMissingStartBeforeUpdatingLifecycle() {
        SessionAuditService service = new SessionAuditService(audits);
        UUID id = UUID.randomUUID();
        Instant seenAt = Instant.parse("2026-11-30T10:17:30Z");
        Instant endedAt = Instant.parse("2026-11-30T10:18:30Z");

        service.touch(id, seenAt);
        service.close(id, endedAt);

        InOrder ordered = inOrder(audits);
        ordered.verify(audits).insertIfAbsent(id, seenAt);
        ordered.verify(audits).recordActivity(id, seenAt);
        ordered.verify(audits).insertIfAbsent(id, endedAt);
        ordered.verify(audits).close(id, endedAt);
    }

    @Test
    void rejectsBlankOrOversizedUsernamesWithoutWriting() {
        SessionAuditService service = new SessionAuditService(audits);
        UUID id = UUID.randomUUID();
        Instant now = Instant.parse("2026-11-30T10:16:30Z");

        assertThatThrownBy(() -> service.authenticate(id, "  ", now))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.authenticate(id, "a".repeat(101), now))
                .isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(audits);
    }
}
