package com.kiefer.arzttermin.session;

import jakarta.servlet.http.HttpSession;
import jakarta.servlet.http.HttpSessionAttributeListener;
import jakarta.servlet.http.HttpSessionBindingEvent;
import jakarta.servlet.http.HttpSessionEvent;
import jakarta.servlet.http.HttpSessionListener;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;

/** Records servlet-session lifecycle events without affecting the user flow. */
public final class SessionAuditListener implements HttpSessionListener, HttpSessionAttributeListener {

    private static final Logger LOGGER = LoggerFactory.getLogger(SessionAuditListener.class);

    private final SessionAuditTracker tracker;

    public SessionAuditListener(SessionAuditTracker tracker) {
        this.tracker = tracker;
    }

    @Override
    public void sessionCreated(HttpSessionEvent event) {
        safely("open", () -> tracker.ensureOpen(event.getSession()));
    }

    @Override
    public void sessionDestroyed(HttpSessionEvent event) {
        safely("close", () -> tracker.close(event.getSession()));
    }

    @Override
    public void attributeAdded(HttpSessionBindingEvent event) {
        captureAuthentication(event);
    }

    @Override
    public void attributeReplaced(HttpSessionBindingEvent event) {
        captureAuthentication(event);
    }

    private void captureAuthentication(HttpSessionBindingEvent event) {
        if (!HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY.equals(event.getName())) {
            return;
        }
        safely("associate the authenticated user", () -> {
            HttpSession session = event.getSession();
            Object currentValue = session.getAttribute(
                    HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY);
            if (currentValue instanceof SecurityContext securityContext) {
                tracker.authenticate(session, securityContext.getAuthentication());
            }
        });
    }

    private void safely(String operation, Runnable action) {
        try {
            action.run();
        } catch (RuntimeException exception) {
            LOGGER.warn("Could not {} the session audit trail", operation, exception);
        }
    }
}
