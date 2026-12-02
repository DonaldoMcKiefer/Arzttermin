package com.kiefer.arzttermin.config;

import com.kiefer.arzttermin.domain.PatientProfile;
import com.kiefer.arzttermin.domain.PortalUserAccount;
import com.kiefer.arzttermin.repository.PortalUserAccountRepository;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;

import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PortalUserDetailsServiceTest {

    @Test
    void loadsPersistedPatientByNormalizedEmail() {
        PortalUserAccountRepository accounts = mock(PortalUserAccountRepository.class);
        DemoUserAccountDirectory demoUsers = mock(DemoUserAccountDirectory.class);
        PatientProfile profile = new PatientProfile(
                "patient@example.org", "Patient Test", "10115", "Berlin", 52.5, 13.4);
        PortalUserAccount account = new PortalUserAccount(
                "patient@example.org", "$2a$10$abcdefghijklmnopqrstuvwxyz1234567890123456789012345",
                profile, Instant.parse("2026-12-02T10:00:00Z"), "pilot-v1",
                Instant.parse("2026-12-02T10:00:00Z"));
        when(accounts.findByUsername("patient@example.org")).thenReturn(Optional.of(account));

        UserDetails details = new PortalUserDetailsService(accounts, demoUsers)
                .loadUserByUsername("  Patient@Example.org  ");

        assertThat(details.getUsername()).isEqualTo("patient@example.org");
        assertThat(details.getAuthorities())
                .extracting(authority -> authority.getAuthority())
                .containsExactly("ROLE_PATIENT");
        assertThat(details.isEnabled()).isTrue();
    }

    @Test
    void fallsBackToTheExistingDemoAccounts() {
        PortalUserAccountRepository accounts = mock(PortalUserAccountRepository.class);
        DemoUserAccountDirectory demoUsers = mock(DemoUserAccountDirectory.class);
        UserDetails demo = User.withUsername("patient.anna")
                .password("hash")
                .roles("PATIENT")
                .build();
        when(accounts.findByUsername("patient.anna")).thenReturn(Optional.empty());
        when(demoUsers.loadUserByUsername("patient.anna")).thenReturn(demo);

        UserDetails details = new PortalUserDetailsService(accounts, demoUsers)
                .loadUserByUsername("patient.anna");

        assertThat(details).isSameAs(demo);
        verify(demoUsers).loadUserByUsername("patient.anna");
    }
}
