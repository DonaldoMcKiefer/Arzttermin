package com.kiefer.arzttermin.service;

import com.kiefer.arzttermin.config.DemoUserAccountDirectory;
import com.kiefer.arzttermin.config.PortalAccountPrincipal;
import com.kiefer.arzttermin.domain.PortalUserAccount;
import com.kiefer.arzttermin.domain.Practice;
import com.kiefer.arzttermin.domain.PracticeMembership;
import com.kiefer.arzttermin.repository.PracticeMembershipRepository;
import com.kiefer.arzttermin.repository.PracticeRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class PracticeAccessTest {

    private static final String EMAIL = "staff@example.invalid";
    private static final UUID PRACTICE_ID = UUID.randomUUID();

    private final PracticeMembershipRepository memberships = mock(PracticeMembershipRepository.class);
    private final PracticeRepository practices = mock(PracticeRepository.class);
    private final DemoUserAccountDirectory demoUsers = mock(DemoUserAccountDirectory.class);
    private final PracticeAccess access = new PracticeAccess(memberships, practices, demoUsers);

    @AfterEach
    void clearAuthentication() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void currentMembershipResolvesStablePracticeAndControlsAdministration() {
        PracticeMembership member = membership();
        authenticate(new PortalAccountPrincipal(member.getAccount()), "PRACTICE");

        assertThat(access.requirePracticeId()).isEqualTo(PRACTICE_ID);
        assertThat(access.isPracticeAdmin()).isFalse();
        assertThatThrownBy(access::requireAdminPracticeId).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(access::requirePracticeConfigurationId).isInstanceOf(AccessDeniedException.class);

        when(member.isAdministrator()).thenReturn(true);
        assertThat(access.requireAdminPracticeId()).isEqualTo(PRACTICE_ID);
        assertThat(access.requirePracticeConfigurationId()).isEqualTo(PRACTICE_ID);
        verifyNoInteractions(practices, demoUsers);
    }

    @Test
    void revocationAndStaleCredentialsAreRejectedOnNextCallInSameSession() {
        PracticeMembership member = membership();
        PortalUserAccount account = member.getAccount();
        authenticate(new PortalAccountPrincipal(account), "PRACTICE");

        assertThat(access.requirePracticeId()).isEqualTo(PRACTICE_ID);
        when(member.isActive()).thenReturn(false);
        assertThatThrownBy(access::requirePracticeId).isInstanceOf(AccessDeniedException.class);

        when(member.isActive()).thenReturn(true);
        when(account.getLoginVersion()).thenReturn(1L);
        assertThatThrownBy(access::requirePracticeId).isInstanceOf(AccessDeniedException.class);
        authenticate(new PortalAccountPrincipal(account), "PRACTICE");
        assertThat(access.requirePracticeId()).isEqualTo(PRACTICE_ID);
        verifyNoInteractions(practices, demoUsers);
    }

    @Test
    void demoPrincipalIsRestrictedToItsSeededPracticeAndHasNoAdminAccess() {
        String demoUsername = "praxis.haut";
        authenticate(demoUsername, "PRACTICE");
        Practice practice = mock(Practice.class);
        when(practice.getId()).thenReturn(PRACTICE_ID);
        when(demoUsers.isEnabledDemoPractice(demoUsername)).thenReturn(true);
        when(practices.findByUsername(demoUsername)).thenReturn(Optional.of(practice));

        assertThat(access.requirePracticeId()).isEqualTo(PRACTICE_ID);
        assertThat(access.isPracticeAdmin()).isFalse();
        assertThatThrownBy(access::requireAdminPracticeId).isInstanceOf(AccessDeniedException.class);
        assertThat(access.requirePracticeConfigurationId()).isEqualTo(PRACTICE_ID);
    }

    @Test
    void unrelatedPrincipalsHaveNoTenantAccess() {
        authenticate(EMAIL, "PATIENT");
        assertThatThrownBy(access::requirePracticeId).isInstanceOf(AccessDeniedException.class);
        verifyNoInteractions(memberships, practices, demoUsers);

        authenticate(EMAIL, "PRACTICE");
        assertThatThrownBy(access::requirePracticeId).isInstanceOf(AccessDeniedException.class);
        verifyNoInteractions(practices);
    }

    private PracticeMembership membership() {
        PracticeMembership member = mock(PracticeMembership.class);
        PortalUserAccount account = mock(PortalUserAccount.class);
        Practice practice = mock(Practice.class);
        when(memberships.findByAccount_Username(EMAIL)).thenReturn(Optional.of(member));
        when(member.getAccount()).thenReturn(account);
        when(member.getPractice()).thenReturn(practice);
        when(member.isActive()).thenReturn(true);
        when(account.getRole()).thenReturn(PortalUserAccount.PRACTICE_ROLE);
        when(account.getUsername()).thenReturn(EMAIL);
        when(account.getPasswordHash()).thenReturn("unused");
        when(account.getId()).thenReturn(UUID.randomUUID());
        when(account.isEnabled()).thenReturn(true);
        when(practice.getId()).thenReturn(PRACTICE_ID);
        return member;
    }

    private static void authenticate(Object principal, String role) {
        SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                principal, null, List.of(new SimpleGrantedAuthority("ROLE_" + role))));
    }
}
