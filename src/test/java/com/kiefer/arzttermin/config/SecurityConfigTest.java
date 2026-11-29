package com.kiefer.arzttermin.config;

import org.junit.jupiter.api.Test;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SecurityConfigTest {

    @Test
    void configuredPasswordReplacesDemoFallback() {
        SecurityConfig config = new SecurityConfig();
        PasswordEncoder encoder = config.passwordEncoder();
        UserDetailsService users = config.userDetailsService(encoder, "configured-test-password");

        UserDetails patient = users.loadUserByUsername("patient.anna");

        assertTrue(encoder.matches("configured-test-password", patient.getPassword()));
        assertFalse(encoder.matches("demo", patient.getPassword()));
    }

    @Test
    void additionalDemoPracticesCanSignInWithThePracticeRole() {
        SecurityConfig config = new SecurityConfig();
        PasswordEncoder encoder = config.passwordEncoder();
        UserDetailsService users = config.userDetailsService(encoder, "configured-test-password");

        List.of(
                "praxis.hausarzt.kreuzberg",
                "praxis.ortho.prenzlauer",
                "praxis.gyn.mitte",
                "praxis.augen.kreuzberg",
                "praxis.hno.friedrich",
                "praxis.derma.prenzlauer"
        ).forEach(username -> {
            UserDetails practice = users.loadUserByUsername(username);
            assertTrue(practice.getAuthorities().stream()
                    .anyMatch(authority -> authority.getAuthority().equals("ROLE_PRACTICE")));
        });
    }
}
