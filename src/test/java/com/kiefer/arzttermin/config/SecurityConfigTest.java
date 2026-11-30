package com.kiefer.arzttermin.config;

import org.junit.jupiter.api.Test;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

class SecurityConfigTest {

    @Test
    void everyDemoAccountUsesTheFixedDemoPassword() {
        SecurityConfig config = new SecurityConfig();
        PasswordEncoder encoder = config.passwordEncoder();
        UserDetailsService users = config.userDetailsService(encoder);

        UserDetails patient = users.loadUserByUsername("patient.anna");
        UserDetails practice = users.loadUserByUsername("praxis.haut");
        UserDetails staff = users.loadUserByUsername("portal.mia");

        assertTrue(encoder.matches(DemoCredentials.PASSWORD, patient.getPassword()));
        assertTrue(encoder.matches(DemoCredentials.PASSWORD, practice.getPassword()));
        assertTrue(encoder.matches(DemoCredentials.PASSWORD, staff.getPassword()));
    }

    @Test
    void additionalDemoPracticesCanSignInWithThePracticeRole() {
        SecurityConfig config = new SecurityConfig();
        PasswordEncoder encoder = config.passwordEncoder();
        UserDetailsService users = config.userDetailsService(encoder);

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
