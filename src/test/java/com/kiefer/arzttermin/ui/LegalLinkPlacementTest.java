package com.kiefer.arzttermin.ui;

import com.kiefer.arzttermin.repository.PatientProfileRepository;
import com.kiefer.arzttermin.service.PatientRegistrationService;
import com.kiefer.arzttermin.service.PracticeOnboardingService;
import com.kiefer.arzttermin.ui.component.LegalLinks;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.spring.security.AuthenticationContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class LegalLinkPlacementTest {

    @AfterEach
    void clearContext() {
        UI.setCurrent(null);
        SecurityContextHolder.clearContext();
    }

    @Test
    void legalNavigationIsAvailableBeforeLoginAndInsideThePortal() {
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(
                        "patient.anna",
                        "unused",
                        List.of(new SimpleGrantedAuthority("ROLE_PATIENT"))));

        PatientProfileRepository patientProfiles = mock(PatientProfileRepository.class);
        PatientRegistrationService registrationService = mock(PatientRegistrationService.class);
        AuthenticationContext authenticationContext = mock(AuthenticationContext.class);
        when(patientProfiles.findByUsername(anyString())).thenReturn(Optional.empty());
        PracticeOnboardingService practiceOnboarding = mock(PracticeOnboardingService.class);
        UI ui = new UI();
        UI.setCurrent(ui);

        List<Component> surfaces = List.of(
                new LandingView(),
                new LoginView(),
                new PatientSignupView(registrationService),
                new MainLayout(authenticationContext, patientProfiles, practiceOnboarding));

        for (Component surface : surfaces) {
            assertThat(descendants(surface).filter(LegalLinks.class::isInstance))
                    .as("legal navigation in %s", surface.getClass().getSimpleName())
                    .hasSize(1);
        }
        assertThat(UI.getCurrent()).isSameAs(ui);
    }

    private Stream<Component> descendants(Component component) {
        return Stream.concat(Stream.of(component),
                component.getChildren().flatMap(this::descendants));
    }
}
