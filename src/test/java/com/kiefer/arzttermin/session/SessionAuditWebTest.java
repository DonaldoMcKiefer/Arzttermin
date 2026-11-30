package com.kiefer.arzttermin.session;

import com.kiefer.arzttermin.service.SessionAuditService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpSessionBindingEvent;
import jakarta.servlet.http.HttpSessionEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

class SessionAuditWebTest {

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void listenerRecordsStartAuthenticatedUserAndEndUnderOneAuditId() {
        SessionAuditService service = mock(SessionAuditService.class);
        MockHttpSession session = new MockHttpSession();
        Instant eventTime = Instant.ofEpochMilli(session.getCreationTime()).plusSeconds(5);
        SessionAuditTracker tracker = new SessionAuditTracker(
                service, Clock.fixed(eventTime, ZoneOffset.UTC));
        SessionAuditListener listener = new SessionAuditListener(tracker);

        listener.sessionCreated(new HttpSessionEvent(session));
        UUID auditId = (UUID) session.getAttribute(SessionAuditTracker.AUDIT_ID_ATTRIBUTE);

        var authentication = UsernamePasswordAuthenticationToken.authenticated(
                "patient.anna", "ignored", List.of(new SimpleGrantedAuthority("ROLE_PATIENT")));
        SecurityContextImpl securityContext = new SecurityContextImpl(authentication);
        session.setAttribute(
                HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY,
                securityContext);
        listener.attributeAdded(new HttpSessionBindingEvent(
                session,
                HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY,
                securityContext));
        listener.sessionDestroyed(new HttpSessionEvent(session));

        assertThat(auditId).isNotNull();
        verify(service, atLeastOnce()).openIfAbsent(
                eq(auditId), eq(Instant.ofEpochMilli(session.getCreationTime())));
        verify(service).authenticate(auditId, "patient.anna", eventTime);
        verify(service).close(auditId, eventTime);
    }

    @Test
    void anonymousSecurityContextIsNotAssociatedWithTheSession() {
        SessionAuditService service = mock(SessionAuditService.class);
        MockHttpSession session = new MockHttpSession();
        SessionAuditTracker tracker = new SessionAuditTracker(service, Clock.systemUTC());
        SessionAuditListener listener = new SessionAuditListener(tracker);
        var anonymous = new AnonymousAuthenticationToken(
                "key",
                "anonymousUser",
                List.of(new SimpleGrantedAuthority("ROLE_ANONYMOUS")));
        SecurityContextImpl securityContext = new SecurityContextImpl(anonymous);
        session.setAttribute(
                HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY,
                securityContext);

        listener.attributeAdded(new HttpSessionBindingEvent(
                session,
                HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY,
                securityContext));

        verify(service, never()).authenticate(any(), any(), any());
    }

    @Test
    void filterThrottlesActivityWritesToOnePerMinute() throws Exception {
        SessionAuditService service = mock(SessionAuditService.class);
        MutableClock clock = new MutableClock(Instant.parse("2026-11-30T12:00:00Z"));
        SessionAuditTracker tracker = new SessionAuditTracker(service, clock);
        SessionActivityFilter filter = new SessionActivityFilter(tracker);
        MockHttpSession session = new MockHttpSession();
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setSession(session);
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = (ignoredRequest, ignoredResponse) -> { };

        filter.doFilter(request, response, chain);
        clock.set(Instant.parse("2026-11-30T12:00:30Z"));
        filter.doFilter(request, response, chain);
        clock.set(Instant.parse("2026-11-30T12:01:01Z"));
        filter.doFilter(request, response, chain);

        UUID auditId = (UUID) session.getAttribute(SessionAuditTracker.AUDIT_ID_ATTRIBUTE);
        verify(service).touch(auditId, Instant.parse("2026-11-30T12:00:00Z"));
        verify(service).touch(auditId, Instant.parse("2026-11-30T12:01:01Z"));
        verify(service, times(2)).touch(eq(auditId), any());
    }

    @Test
    void filterRepairsTheUserAssociationFromTheCurrentSecurityContext() throws Exception {
        SessionAuditService service = mock(SessionAuditService.class);
        Instant now = Instant.parse("2026-11-30T12:00:00Z");
        SessionAuditTracker tracker = new SessionAuditTracker(
                service, Clock.fixed(now, ZoneOffset.UTC));
        SessionActivityFilter filter = new SessionActivityFilter(tracker);
        MockHttpSession session = new MockHttpSession();
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setSession(session);
        var authentication = UsernamePasswordAuthenticationToken.authenticated(
                "patient.anna", "ignored", List.of(new SimpleGrantedAuthority("ROLE_PATIENT")));
        SecurityContextHolder.getContext().setAuthentication(authentication);

        filter.doFilter(
                request,
                new MockHttpServletResponse(),
                (ignoredRequest, ignoredResponse) -> { });
        filter.doFilter(
                request,
                new MockHttpServletResponse(),
                (ignoredRequest, ignoredResponse) -> { });

        UUID auditId = (UUID) session.getAttribute(SessionAuditTracker.AUDIT_ID_ATTRIBUTE);
        verify(service).authenticate(auditId, "patient.anna", now);
    }

    @Test
    void auditFailureNeverBreaksSessionCreationOrTheRequest() throws Exception {
        SessionAuditService service = mock(SessionAuditService.class);
        doThrow(new IllegalStateException("database unavailable"))
                .when(service).openIfAbsent(any(), any());
        SessionAuditTracker tracker = new SessionAuditTracker(service, Clock.systemUTC());
        SessionAuditListener listener = new SessionAuditListener(tracker);
        SessionActivityFilter filter = new SessionActivityFilter(tracker);
        MockHttpSession session = new MockHttpSession();
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setSession(session);

        assertThatCode(() -> listener.sessionCreated(new HttpSessionEvent(session)))
                .doesNotThrowAnyException();
        assertThatCode(() -> filter.doFilter(
                request,
                new MockHttpServletResponse(),
                (ignoredRequest, ignoredResponse) -> { }))
                .doesNotThrowAnyException();
    }

    private static final class MutableClock extends Clock {

        private Instant instant;

        private MutableClock(Instant instant) {
            this.instant = instant;
        }

        private void set(Instant instant) {
            this.instant = instant;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return Clock.fixed(instant, zone);
        }

        @Override
        public Instant instant() {
            return instant;
        }
    }
}
