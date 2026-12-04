package com.kiefer.arzttermin;

import com.kiefer.arzttermin.domain.AppointmentType;
import com.kiefer.arzttermin.domain.BillingType;
import com.kiefer.arzttermin.domain.Specialty;
import com.kiefer.arzttermin.service.PortalException;
import com.kiefer.arzttermin.service.PortalWorkflowService;
import com.kiefer.arzttermin.service.PracticeOnboardingException;
import com.kiefer.arzttermin.service.PracticeOnboardingMailer;
import com.kiefer.arzttermin.service.PracticeOnboardingService;
import com.kiefer.arzttermin.service.PracticeOnboardingService.ApplicationCommand;
import com.kiefer.arzttermin.service.PracticeOnboardingService.ApplicationView;
import com.kiefer.arzttermin.service.PracticeOnboardingService.EmployeeView;
import com.kiefer.arzttermin.service.dto.PortalViews.PracticeSlotView;
import com.kiefer.arzttermin.service.dto.SlotCommand;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@Testcontainers
@SpringBootTest(properties = "terminradar.demo-data-enabled=false")
class PracticeOnboardingAcceptanceTest {

    private static final String ADMIN_EMAIL = "admin@practice-alpha.example.test";
    private static final String EMPLOYEE_EMAIL = "employee@practice-alpha.example.test";
    private static final String INITIAL_PASSWORD = "Synthetic-Initial-4380!";
    private static final String NEW_PASSWORD = "Synthetic-Changed-8472!";

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private PracticeOnboardingService onboarding;
    @Autowired
    private PortalWorkflowService workflow;
    @Autowired
    private UserDetailsService users;
    @Autowired
    private PasswordEncoder passwords;
    @Autowired
    private Clock clock;
    @MockitoBean
    private PracticeOnboardingMailer mail;

    @AfterEach
    void clearAuthentication() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void approvedPracticeCanInviteAColleagueWhoSharesItsSlotsAndCanChangePassword() {
        ApplicationCommand application = application("Testpraxis Alpha", ADMIN_EMAIL);
        onboarding.apply(application);
        signInAs(users.loadUserByUsername("portal.mia"));
        assertThat(onboarding.pendingApplications()).isEmpty();

        UUID id = confirm(application);
        signInAs(users.loadUserByUsername("patient.anna"));
        assertThatThrownBy(() -> onboarding.approve(id)).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> users.loadUserByUsername(ADMIN_EMAIL))
                .isInstanceOf(UsernameNotFoundException.class);

        signInAs(users.loadUserByUsername("portal.mia"));
        onboarding.approve(id);
        assertThatThrownBy(() -> onboarding.approve(id)).isInstanceOf(PracticeOnboardingException.class);
        clearAuthentication();
        accept(activationToken(ADMIN_EMAIL, application.practiceName()), "Testleitung", INITIAL_PASSWORD);
        signInAs(users.loadUserByUsername(ADMIN_EMAIL));
        assertThat(onboarding.canManageEmployees()).isTrue();
        UUID practiceId = workflow.ownPracticeProfile().id();
        UUID slotId = workflow.createSlot(new SlotCommand(
                Specialty.DERMATOLOGY, AppointmentType.CONSULTATION,
                LocalDateTime.now(clock).plusDays(2).withHour(11).withMinute(0),
                20, Set.of(BillingType.STATUTORY), true, ""));

        onboarding.inviteEmployee(EMPLOYEE_EMAIL);
        String link = activationToken(EMPLOYEE_EMAIL, application.practiceName());
        clearAuthentication();
        accept(link, "Testmitglied", INITIAL_PASSWORD);
        assertThatThrownBy(() -> accept(link, "Testmitglied", NEW_PASSWORD))
                .isInstanceOf(PracticeOnboardingException.class);

        UserDetails originalEmployeeSession = users.loadUserByUsername(EMPLOYEE_EMAIL);
        signInAs(originalEmployeeSession);
        assertThat(workflow.ownPracticeProfile().id()).isEqualTo(practiceId);
        assertThat(workflow.practiceSlots()).extracting(PracticeSlotView::id).containsExactly(slotId);
        assertThatThrownBy(() -> onboarding.inviteEmployee("other@example.test"))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> onboarding.changeOwnPassword("wrong", NEW_PASSWORD, NEW_PASSWORD))
                .isInstanceOf(PracticeOnboardingException.class);
        onboarding.changeOwnPassword(INITIAL_PASSWORD, NEW_PASSWORD, NEW_PASSWORD);
        assertThatThrownBy(workflow::practiceSlots).isInstanceOf(AccessDeniedException.class);

        UserDetails changedEmployeeSession = users.loadUserByUsername(EMPLOYEE_EMAIL);
        assertThat(passwords.matches(NEW_PASSWORD, changedEmployeeSession.getPassword())).isTrue();
        assertThat(passwords.matches(INITIAL_PASSWORD, changedEmployeeSession.getPassword())).isFalse();
        signInAs(changedEmployeeSession);
        assertThat(workflow.practiceSlots()).extracting(PracticeSlotView::id).containsExactly(slotId);

        ApplicationCommand secondApplication = application("Testpraxis Beta", "admin@practice-beta.example.test");
        clearAuthentication();
        onboarding.apply(secondApplication);
        UUID secondId = confirm(secondApplication);
        signInAs(users.loadUserByUsername("portal.mia"));
        onboarding.approve(secondId);
        clearAuthentication();
        accept(activationToken(secondApplication.email(), secondApplication.practiceName()), "Zweite Testleitung",
                INITIAL_PASSWORD);
        signInAs(users.loadUserByUsername(secondApplication.email()));
        assertThat(workflow.ownPracticeProfile().id()).isNotEqualTo(practiceId);
        assertThat(workflow.practiceSlots()).isEmpty();
        assertThatThrownBy(() -> workflow.matchingRequests(slotId)).isInstanceOf(PortalException.class);

        signInAs(users.loadUserByUsername(ADMIN_EMAIL));
        EmployeeView employee = onboarding.listEmployees().stream()
                .filter(member -> member.email().equals(EMPLOYEE_EMAIL)).findFirst().orElseThrow();
        onboarding.revokeEmployee(employee.id());
        signInAs(changedEmployeeSession);
        assertThatThrownBy(workflow::practiceSlots).isInstanceOf(AccessDeniedException.class);

        signInAs(users.loadUserByUsername(ADMIN_EMAIL));
        onboarding.inviteEmployee(EMPLOYEE_EMAIL);
        ArgumentCaptor<String> invitations = ArgumentCaptor.forClass(String.class);
        verify(mail, times(2)).activateAccount(eq(EMPLOYEE_EMAIL), eq(application.practiceName()),
                invitations.capture());
        clearAuthentication();
        accept(invitations.getValue(), "Testmitglied", INITIAL_PASSWORD);
        signInAs(changedEmployeeSession);
        assertThatThrownBy(workflow::practiceSlots).isInstanceOf(AccessDeniedException.class);
        signInAs(users.loadUserByUsername(EMPLOYEE_EMAIL));
        assertThat(workflow.practiceSlots()).extracting(PracticeSlotView::id).containsExactly(slotId);
    }

    private UUID confirm(ApplicationCommand application) {
        ArgumentCaptor<String> link = ArgumentCaptor.forClass(String.class);
        verify(mail).confirmEmail(eq(application.email()), eq(application.practiceName()), link.capture());
        clearAuthentication();
        onboarding.confirmApplication(link.getValue());
        signInAs(users.loadUserByUsername("portal.mia"));
        return onboarding.pendingApplications().stream()
                .filter(item -> item.email().equals(application.email()))
                .map(ApplicationView::id).findFirst().orElseThrow();
    }

    private String activationToken(String email, String practiceName) {
        ArgumentCaptor<String> link = ArgumentCaptor.forClass(String.class);
        verify(mail).activateAccount(eq(email), eq(practiceName), link.capture());
        return link.getValue();
    }

    private void accept(String token, String name, String password) {
        onboarding.acceptInvite(token, name, password, password, true);
    }

    private static ApplicationCommand application(String name, String email) {
        return new ApplicationCommand(name, "Testgasse 1", "10115", "Berlin",
                "+49 30 5550100", "Testleitung", "Praxisleitung", email, true);
    }

    private static void signInAs(UserDetails user) {
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(user, null, user.getAuthorities()));
    }
}
