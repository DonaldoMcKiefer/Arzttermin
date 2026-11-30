package com.kiefer.arzttermin.session;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/** Updates the last-seen timestamp after requests that have an HTTP session. */
public final class SessionActivityFilter extends OncePerRequestFilter {

    private static final Logger LOGGER = LoggerFactory.getLogger(SessionActivityFilter.class);

    private final SessionAuditTracker tracker;

    public SessionActivityFilter(SessionAuditTracker tracker) {
        this.tracker = tracker;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {
        try {
            filterChain.doFilter(request, response);
        } finally {
            try {
                HttpSession session = request.getSession(false);
                if (session != null) {
                    tracker.authenticate(
                            session,
                            SecurityContextHolder.getContext().getAuthentication());
                    tracker.touch(session);
                }
            } catch (RuntimeException exception) {
                LOGGER.warn("Could not update the session audit trail", exception);
            }
        }
    }
}
