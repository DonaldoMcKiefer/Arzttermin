package com.kiefer.arzttermin.service;

import com.kiefer.arzttermin.domain.UserSessionAudit;
import com.kiefer.arzttermin.repository.UserSessionAuditRepository;
import com.kiefer.arzttermin.service.dto.SessionAuditView;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SessionAuditServiceTest {

    @Mock
    private UserSessionAuditRepository audits;

    @Test
    void returnsAValidatedPageOfNewestSessionsAsReadOnlyViews() {
        SessionAuditService service = new SessionAuditService(audits);
        UserSessionAudit audit = mock(UserSessionAudit.class);
        UUID id = UUID.randomUUID();
        Instant startedAt = Instant.parse("2026-11-30T10:15:30Z");
        Instant lastSeenAt = startedAt.plusSeconds(30);
        when(audit.getId()).thenReturn(id);
        when(audit.getUsername()).thenReturn("patient.anna");
        when(audit.getStartedAt()).thenReturn(startedAt);
        when(audit.getLastSeenAt()).thenReturn(lastSeenAt);
        when(audits.findAllByOrderByStartedAtDescIdDesc(any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(audit), PageRequest.of(2, 25), 51));

        Page<SessionAuditView> result = service.findSessions(
                PageRequest.of(2, 25, Sort.by("username")));

        assertThat(result.getTotalElements()).isEqualTo(51);
        assertThat(result.getContent()).containsExactly(new SessionAuditView(
                id, "patient.anna", startedAt, null, lastSeenAt, null));
        assertThat(result.getContent().getFirst().status()).isEqualTo(SessionAuditView.Status.OPEN);
        var pageCaptor = org.mockito.ArgumentCaptor.forClass(Pageable.class);
        verify(audits).findAllByOrderByStartedAtDescIdDesc(pageCaptor.capture());
        assertThat(pageCaptor.getValue().getPageNumber()).isEqualTo(2);
        assertThat(pageCaptor.getValue().getPageSize()).isEqualTo(25);
        assertThat(pageCaptor.getValue().getSort().isUnsorted()).isTrue();
    }

    @Test
    void rejectsUnpagedOrOversizedSessionQueries() {
        SessionAuditService service = new SessionAuditService(audits);

        assertThatThrownBy(() -> service.findSessions(Pageable.unpaged()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.findSessions(PageRequest.of(0, 101)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.findSessions(null))
                .isInstanceOf(NullPointerException.class);
        verifyNoInteractions(audits);
    }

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
