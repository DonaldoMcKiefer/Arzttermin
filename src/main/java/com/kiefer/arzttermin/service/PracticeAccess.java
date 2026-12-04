package com.kiefer.arzttermin.service;

import com.kiefer.arzttermin.config.DemoUserAccountDirectory;
import com.kiefer.arzttermin.config.PortalAccountPrincipal;
import com.kiefer.arzttermin.domain.Practice;
import com.kiefer.arzttermin.domain.PracticeMembership;
import com.kiefer.arzttermin.repository.PracticeMembershipRepository;
import com.kiefer.arzttermin.repository.PracticeRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.util.Optional;
import java.util.UUID;

/** Resolves practice membership from the current session on each protected operation. */
@Service
public class PracticeAccess {

    private final PracticeMembershipRepository memberships;
    private final PracticeRepository practices;
    private final DemoUserAccountDirectory demoUsers;

    public PracticeAccess(PracticeMembershipRepository memberships, PracticeRepository practices,
                          DemoUserAccountDirectory demoUsers) {
        this.memberships = memberships;
        this.practices = practices;
        this.demoUsers = demoUsers;
    }

    public UUID requirePracticeId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authorizedMembership(authentication).map(member -> member.getPractice().getId())
                .or(() -> demoPracticeId(authentication)).orElseThrow(PracticeAccess::denied);
    }

    public UUID requireAdminPracticeId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authorizedAdministrator(authentication).map(member -> member.getPractice().getId())
                .orElseThrow(PracticeAccess::denied);
    }

    public boolean isPracticeAdmin() {
        return authorizedAdministrator(SecurityContextHolder.getContext().getAuthentication()).isPresent();
    }

    public boolean isNamedPracticeSessionCurrent(Authentication authentication) {
        return authorizedMembership(authentication).isPresent();
    }

    public UUID requirePracticeConfigurationId() {
        return practiceConfigurationId().orElseThrow(PracticeAccess::denied);
    }

    public boolean canConfigurePractice() {
        return practiceConfigurationId().isPresent();
    }

    private Optional<UUID> practiceConfigurationId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authorizedAdministrator(authentication).map(member -> member.getPractice().getId())
                .or(() -> demoPracticeId(authentication));
    }

    private Optional<UUID> demoPracticeId(Authentication authentication) {
        if (!hasPracticeRole(authentication)
                || authentication.getPrincipal() instanceof PortalAccountPrincipal
                || !demoUsers.isEnabledDemoPractice(authentication.getName())) {
            return Optional.empty();
        }
        return practices.findByUsername(authentication.getName()).map(Practice::getId);
    }

    private Optional<PracticeMembership> authorizedAdministrator(Authentication authentication) {
        return authorizedMembership(authentication).filter(PracticeMembership::isAdministrator);
    }

    private Optional<PracticeMembership> authorizedMembership(Authentication authentication) {
        if (!hasPracticeRole(authentication)
                || !(authentication.getPrincipal() instanceof PortalAccountPrincipal principal)) {
            return Optional.empty();
        }
        return memberships.findByAccount_Username(authentication.getName())
                .filter(member -> member.isActive() && member.getAccount().isEnabled()
                        && principal.matches(member.getAccount()));
    }

    private static boolean hasPracticeRole(Authentication authentication) {
        return authentication != null && authentication.isAuthenticated()
                && authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_PRACTICE".equals(authority.getAuthority()));
    }

    private static AccessDeniedException denied() {
        return new AccessDeniedException("Für dieses Konto besteht kein Zugriff auf diese Praxisfunktion.");
    }
}
