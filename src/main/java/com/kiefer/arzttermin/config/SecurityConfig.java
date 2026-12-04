package com.kiefer.arzttermin.config;

import com.kiefer.arzttermin.service.PracticeAccess;
import com.kiefer.arzttermin.ui.LoginView;
import com.kiefer.arzttermin.web.PracticeTrainingMediaController;
import com.vaadin.flow.spring.security.VaadinSecurityConfigurer;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/** Security for persisted portal accounts and the fixed synthetic demo accounts. */
@Configuration
@EnableMethodSecurity(jsr250Enabled = true)
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            PortalUserDetailsService portalUserDetailsService,
            PracticeAccess practiceAccess) throws Exception {
        http.userDetailsService(portalUserDetailsService);
        http.headers(headers -> headers.referrerPolicy(policy -> policy.policy(ReferrerPolicy.NO_REFERRER)));
        http.addFilterAfter(new PracticeSessionFilter(practiceAccess), AnonymousAuthenticationFilter.class);
        http.authorizeHttpRequests(authorize -> authorize
                .requestMatchers(PracticeTrainingMediaController.MEDIA_BASE_PATH + "/**").hasRole("PRACTICE"));
        http.with(VaadinSecurityConfigurer.vaadin(), configurer -> configurer
                .loginView(LoginView.class));
        return http.build();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /** Invalidates the Vaadin session as soon as a revoked or outdated account makes another request. */
    private static final class PracticeSessionFilter extends OncePerRequestFilter {
        private final PracticeAccess practiceAccess;
        private final SecurityContextLogoutHandler logout = new SecurityContextLogoutHandler();

        private PracticeSessionFilter(PracticeAccess practiceAccess) {
            this.practiceAccess = practiceAccess;
        }

        @Override
        protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
                throws ServletException, IOException {
            var authentication = SecurityContextHolder.getContext().getAuthentication();
            if (authentication != null && authentication.getPrincipal() instanceof PortalAccountPrincipal principal
                    && principal.getAuthorities().stream().anyMatch(role -> "ROLE_PRACTICE".equals(role.getAuthority()))
                    && !practiceAccess.isNamedPracticeSessionCurrent(authentication)) {
                logout.logout(request, response, authentication);
            }
            chain.doFilter(request, response);
        }
    }
}
