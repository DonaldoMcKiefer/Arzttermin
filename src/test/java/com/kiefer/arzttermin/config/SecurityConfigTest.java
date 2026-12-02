package com.kiefer.arzttermin.config;

import org.junit.jupiter.api.Test;
import org.springframework.security.core.CredentialsContainer;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SecurityConfigTest {

    @Test
    void everyDemoAccountUsesTheFixedRealPasswordButNotTheDisplayedHint() {
        SecurityConfig config = new SecurityConfig();
        PasswordEncoder encoder = config.passwordEncoder();
        DemoUserAccountDirectory users = new DemoUserAccountDirectory(encoder);

        UserDetails patient = users.loadUserByUsername("patient.anna");
        UserDetails practice = users.loadUserByUsername("praxis.haut");
        UserDetails staff = users.loadUserByUsername("portal.mia");

        assertEquals("ronnykraemer", DemoCredentials.PASSWORD);
        assertEquals("demo", DemoCredentials.DISPLAY_PASSWORD);
        assertTrue(encoder.matches(DemoCredentials.PASSWORD, patient.getPassword()));
        assertTrue(encoder.matches(DemoCredentials.PASSWORD, practice.getPassword()));
        assertTrue(encoder.matches(DemoCredentials.PASSWORD, staff.getPassword()));
        assertFalse(encoder.matches(DemoCredentials.DISPLAY_PASSWORD, patient.getPassword()));
        assertFalse(encoder.matches(DemoCredentials.DISPLAY_PASSWORD, practice.getPassword()));
        assertFalse(encoder.matches(DemoCredentials.DISPLAY_PASSWORD, staff.getPassword()));
    }

    @Test
    void additionalDemoPracticesCanSignInWithThePracticeRole() {
        SecurityConfig config = new SecurityConfig();
        PasswordEncoder encoder = config.passwordEncoder();
        DemoUserAccountDirectory users = new DemoUserAccountDirectory(encoder);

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

    @Test
    void repeatedDemoLoginsReceiveIndependentCredentialObjects() {
        DemoUserAccountDirectory users = new DemoUserAccountDirectory(new BCryptPasswordEncoder());

        UserDetails first = users.loadUserByUsername("patient.anna");
        ((CredentialsContainer) first).eraseCredentials();
        UserDetails second = users.loadUserByUsername("patient.anna");

        assertNotSame(first, second);
        assertTrue(new BCryptPasswordEncoder().matches(DemoCredentials.PASSWORD, second.getPassword()));
    }
}
