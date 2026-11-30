package com.kiefer.arzttermin.session;

import com.kiefer.arzttermin.service.SessionAuditService;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.boot.web.servlet.ServletListenerRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;

import java.time.Clock;

@Configuration(proxyBeanMethods = false)
public class SessionAuditConfiguration {

    @Bean
    SessionAuditTracker sessionAuditTracker(SessionAuditService auditService, Clock clock) {
        return new SessionAuditTracker(auditService, clock);
    }

    @Bean
    SessionAuditListener sessionAuditListener(SessionAuditTracker tracker) {
        return new SessionAuditListener(tracker);
    }

    @Bean
    ServletListenerRegistrationBean<SessionAuditListener> sessionAuditListenerRegistration(
            SessionAuditListener listener) {
        return new ServletListenerRegistrationBean<>(listener);
    }

    @Bean
    SessionActivityFilter sessionActivityFilter(SessionAuditTracker tracker) {
        return new SessionActivityFilter(tracker);
    }

    @Bean
    FilterRegistrationBean<SessionActivityFilter> sessionActivityFilterRegistration(
            SessionActivityFilter filter) {
        FilterRegistrationBean<SessionActivityFilter> registration =
                new FilterRegistrationBean<>(filter);
        registration.setName("sessionActivityFilter");
        registration.addUrlPatterns("/*");
        registration.setOrder(Ordered.LOWEST_PRECEDENCE);
        return registration;
    }
}
