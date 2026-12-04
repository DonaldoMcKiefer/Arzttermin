package com.kiefer.arzttermin.ui;

import com.vaadin.flow.router.Route;
import com.vaadin.flow.router.RouteAlias;
import com.vaadin.flow.server.auth.AnonymousAllowed;
import jakarta.annotation.security.PermitAll;
import jakarta.annotation.security.RolesAllowed;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PublicRouteContractTest {

    @Test
    void productLandingLoginAndSignupAreAnonymousStandaloneRoutes() {
        Route landingRoute = LandingView.class.getAnnotation(Route.class);
        Route loginRoute = LoginView.class.getAnnotation(Route.class);
        Route signupRoute = PatientSignupView.class.getAnnotation(Route.class);
        RouteAlias signupAlias = PatientSignupView.class.getAnnotation(RouteAlias.class);

        assertThat(landingRoute).isNotNull();
        assertThat(landingRoute.value()).isEmpty();
        assertThat(landingRoute.layout()).isNotEqualTo(MainLayout.class);
        assertThat(LandingView.class.isAnnotationPresent(AnonymousAllowed.class)).isTrue();

        assertThat(loginRoute).isNotNull();
        assertThat(loginRoute.value()).isEqualTo("login");
        assertThat(loginRoute.layout()).isNotEqualTo(MainLayout.class);
        assertThat(LoginView.class.isAnnotationPresent(AnonymousAllowed.class)).isTrue();

        assertThat(signupRoute).isNotNull();
        assertThat(signupRoute.value()).isEqualTo("registrieren");
        assertThat(signupRoute.layout()).isNotEqualTo(MainLayout.class);
        assertThat(signupAlias).isNotNull();
        assertThat(signupAlias.value()).isEqualTo("signup");
        assertThat(PatientSignupView.class.isAnnotationPresent(AnonymousAllowed.class)).isTrue();
    }

    @Test
    void legalInformationIsAvailableWithoutAuthentication() {
        assertAnonymousStandaloneRoute(ImprintView.class, "impressum");
        assertAnonymousStandaloneRoute(PrivacyView.class, "datenschutz");
        assertAnonymousStandaloneRoute(AccessibilityView.class, "barrierefreiheit");
    }

    @Test
    void practiceOnboardingLinksAreAvailableWithoutAuthentication() {
        assertAnonymousStandaloneRoute(PracticeSignupView.class, "praxis/registrieren");
        assertAnonymousStandaloneRoute(PracticeEmailConfirmationView.class, "praxis/email-bestaetigen");
        assertAnonymousStandaloneRoute(PracticeInvitationView.class, "praxis/einladung");
    }

    @Test
    void authenticatedOverviewKeepsTheApplicationLayout() {
        Route route = HomeView.class.getAnnotation(Route.class);

        assertThat(route).isNotNull();
        assertThat(route.value()).isEqualTo("overview");
        assertThat(route.layout()).isEqualTo(MainLayout.class);
        assertThat(HomeView.class.isAnnotationPresent(PermitAll.class)).isTrue();
        assertThat(HomeView.class.isAnnotationPresent(AnonymousAllowed.class)).isFalse();
    }

    @Test
    void applicationWorkspacesRemainRestrictedToTheirRoles() {
        assertThat(PatientView.class.getAnnotation(RolesAllowed.class).value())
                .containsExactly("PATIENT");
        assertThat(PracticeView.class.getAnnotation(RolesAllowed.class).value())
                .containsExactly("PRACTICE");
        assertThat(StaffView.class.getAnnotation(RolesAllowed.class).value())
                .containsExactly("STAFF");
    }

    @Test
    void freeSlotCsvImportIsRestrictedToPractices() {
        Route route = PracticeSlotCsvImportView.class.getAnnotation(Route.class);
        assertThat(route.value()).isEqualTo("practice/slots/import");
        assertThat(route.layout()).isEqualTo(MainLayout.class);
        assertThat(PracticeSlotCsvImportView.class.getAnnotation(RolesAllowed.class).value())
                .containsExactly("PRACTICE");
    }

    private void assertAnonymousStandaloneRoute(Class<?> viewType, String expectedRoute) {
        Route route = viewType.getAnnotation(Route.class);
        assertThat(route).as("@Route on %s", viewType.getSimpleName()).isNotNull();
        assertThat(route.value()).isEqualTo(expectedRoute);
        assertThat(route.layout()).isNotEqualTo(MainLayout.class);
        assertThat(viewType.isAnnotationPresent(AnonymousAllowed.class)).isTrue();
    }
}
