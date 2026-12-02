package com.kiefer.arzttermin.service;

import com.kiefer.arzttermin.domain.PatientProfile;
import com.kiefer.arzttermin.domain.PortalUserAccount;
import com.kiefer.arzttermin.config.DemoUserAccountDirectory;
import com.kiefer.arzttermin.location.PostalCodeGeoService;
import com.kiefer.arzttermin.repository.PatientProfileRepository;
import com.kiefer.arzttermin.repository.PortalUserAccountRepository;
import com.kiefer.arzttermin.service.dto.PatientRegistrationCommand;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PatientRegistrationServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-02T10:15:30Z");
    private static final String RAW_PASSWORD = "sicheres-passwort-2026";
    private static final String HASH = "$2a$10$abcdefghijklmnopqrstuvwxyz1234567890123456789012345";

    private PatientProfileRepository patientProfiles;
    private PortalUserAccountRepository accounts;
    private PasswordEncoder passwordEncoder;
    private PatientRegistrationService service;

    @BeforeEach
    void setUp() {
        patientProfiles = mock(PatientProfileRepository.class);
        accounts = mock(PortalUserAccountRepository.class);
        passwordEncoder = mock(PasswordEncoder.class);
        DemoUserAccountDirectory demoUsers = mock(DemoUserAccountDirectory.class);
        when(demoUsers.contains(anyString())).thenReturn(false);
        when(passwordEncoder.encode(RAW_PASSWORD)).thenReturn(HASH);
        when(patientProfiles.saveAndFlush(any(PatientProfile.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(accounts.saveAndFlush(any(PortalUserAccount.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        service = new PatientRegistrationService(
                Clock.fixed(NOW, ZoneOffset.UTC),
                passwordEncoder,
                patientProfiles,
                accounts,
                new PostalCodeGeoService(),
                demoUsers);
    }

    @Test
    void normalizesEmailAndStoresOnlyTheEncodedPassword() {
        PatientRegistrationService.RegistrationReceipt receipt = service.register(validCommand(
                "  Patient@Example.org  ", RAW_PASSWORD, RAW_PASSWORD, true));

        ArgumentCaptor<PatientProfile> profileCaptor = ArgumentCaptor.forClass(PatientProfile.class);
        org.mockito.Mockito.verify(patientProfiles).saveAndFlush(profileCaptor.capture());
        ArgumentCaptor<PortalUserAccount> accountCaptor = ArgumentCaptor.forClass(PortalUserAccount.class);
        org.mockito.Mockito.verify(accounts).saveAndFlush(accountCaptor.capture());

        assertThat(receipt.username()).isEqualTo("patient@example.org");
        assertThat(profileCaptor.getValue().getUsername()).isEqualTo("patient@example.org");
        assertThat(profileCaptor.getValue().getLatitude()).isEqualTo(52.5324);
        assertThat(accountCaptor.getValue().getPasswordHash())
                .isEqualTo(HASH)
                .isNotEqualTo(RAW_PASSWORD);
        assertThat(accountCaptor.getValue().getRole()).isEqualTo("PATIENT");
        assertThat(accountCaptor.getValue().getPrivacyAcceptedAt()).isEqualTo(NOW);
        assertThat(validCommand("patient@example.org", RAW_PASSWORD, RAW_PASSWORD, true).toString())
                .doesNotContain(RAW_PASSWORD, "patient@example.org", "Paula Patientin");
    }

    @Test
    void rejectsDuplicateEmailCaseInsensitivelyAfterNormalization() {
        when(accounts.existsByUsername("patient@example.org")).thenReturn(true);

        assertThatThrownBy(() -> service.register(validCommand(
                "Patient@Example.org", RAW_PASSWORD, RAW_PASSWORD, true)))
                .isInstanceOfSatisfying(PatientRegistrationException.class,
                        exception -> assertThat(exception.getFailure())
                                .isEqualTo(PatientRegistrationFailure.EMAIL_ALREADY_REGISTERED));
    }

    @Test
    void rejectsPasswordMismatchAndMissingConsent() {
        assertThatThrownBy(() -> service.register(validCommand(
                "patient@example.org", RAW_PASSWORD, "anderes-passwort-2026", true)))
                .isInstanceOfSatisfying(PatientRegistrationException.class,
                        exception -> assertThat(exception.getFailure())
                                .isEqualTo(PatientRegistrationFailure.PASSWORD_MISMATCH));

        assertThatThrownBy(() -> service.register(validCommand(
                "patient@example.org", RAW_PASSWORD, RAW_PASSWORD, false)))
                .isInstanceOfSatisfying(PatientRegistrationException.class,
                        exception -> assertThat(exception.getFailure())
                                .isEqualTo(PatientRegistrationFailure.PRIVACY_CONSENT_REQUIRED));
    }

    private PatientRegistrationCommand validCommand(
            String email,
            String password,
            String confirmation,
            boolean consent) {
        return new PatientRegistrationCommand(
                "  Paula Patientin  ", email, "10115", "  Berlin  ",
                password, confirmation, consent);
    }
}
