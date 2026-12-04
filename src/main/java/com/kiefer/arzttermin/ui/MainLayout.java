package com.kiefer.arzttermin.ui;

import com.kiefer.arzttermin.repository.PatientProfileRepository;
import com.kiefer.arzttermin.service.PracticeOnboardingService;
import com.kiefer.arzttermin.ui.component.LegalLinks;
import com.kiefer.arzttermin.ui.i18n.I18n;
import com.kiefer.arzttermin.ui.i18n.LanguageSelector;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.applayout.AppLayout;
import com.vaadin.flow.component.applayout.DrawerToggle;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Header;
import com.vaadin.flow.component.html.Nav;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.Icon;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.spring.security.AuthenticationContext;
import jakarta.annotation.security.PermitAll;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Collection;

@PermitAll
public class MainLayout extends AppLayout {

    private final AuthenticationContext authenticationContext;
    private final PatientProfileRepository patientProfiles;
    private final PracticeOnboardingService practiceOnboarding;

    public MainLayout(
            AuthenticationContext authenticationContext,
            PatientProfileRepository patientProfiles,
            PracticeOnboardingService practiceOnboarding) {
        this.authenticationContext = authenticationContext;
        this.patientProfiles = patientProfiles;
        this.practiceOnboarding = practiceOnboarding;
        addClassName("main-layout");
        setPrimarySection(Section.DRAWER);
        addToNavbar(createHeader());
        addToDrawer(createDrawer());
    }

    private Component createHeader() {
        Header header = new Header();
        header.addClassName("app-header");

        DrawerToggle toggle = new DrawerToggle();
        toggle.setAriaLabel(I18n.t("nav.open"));

        BrandLogo mobileBrand = new BrandLogo();
        mobileBrand.addClassName("mobile-brand");

        Div spacer = new Div();
        spacer.addClassName("header-spacer");

        Authentication authentication = currentAuthentication();
        Span role = new Span(roleLabel(authentication.getAuthorities()));
        role.addClassName("current-role");
        Span username = new Span(displayName(authentication.getName()));
        username.addClassName("current-user");

        LanguageSelector languageSelector = new LanguageSelector();

        Button logout = new Button(I18n.t("nav.logout"), VaadinIcon.SIGN_OUT.create());
        logout.addClassName("logout-button");
        logout.addClickListener(event -> authenticationContext.logout());

        Div user = new Div(role, username);
        user.addClassName("user-summary");
        header.add(toggle, mobileBrand, spacer, languageSelector, user, logout);
        return header;
    }

    private Component createDrawer() {
        Div drawer = new Div();
        drawer.addClassName("app-drawer");

        BrandLogo brand = new BrandLogo();
        brand.addClassName("drawer-brand");

        Div demo = new Div(I18n.t("demo.label"));
        demo.addClassName("drawer-demo-label");

        Nav navigation = new Nav();
        navigation.setAriaLabel(I18n.t("nav.main"));
        navigation.addClassName("main-navigation");
        navigation.add(navLink(I18n.t("nav.overview"), "overview", VaadinIcon.HOME));

        Collection<? extends GrantedAuthority> authorities = currentAuthentication().getAuthorities();
        if (hasRole(authorities, "PATIENT")) {
            navigation.add(navLink(I18n.t("nav.patient"), "patient", VaadinIcon.SEARCH));
        }
        if (hasRole(authorities, "PRACTICE")) {
            navigation.add(navLink(I18n.t("nav.practice"), "practice", VaadinIcon.CALENDAR));
            navigation.add(navLink(I18n.t("training.title"), PracticeTrainingView.ROUTE, VaadinIcon.BOOK));
            if (practiceOnboarding.canManageEmployees()) {
                navigation.add(navLink(I18n.t("practice.team.title"), "practice/team", VaadinIcon.USERS));
            }
            if (practiceOnboarding.canChangeOwnPassword()) {
                navigation.add(navLink(I18n.t("practice.password.title"), "konto/passwort", VaadinIcon.LOCK));
            }
        }
        if (hasRole(authorities, "STAFF")) {
            navigation.add(navLink(I18n.t("nav.staff"), "staff", VaadinIcon.USERS));
            navigation.add(navLink(I18n.t("practice.review.title"), "staff/praxisfreigaben", VaadinIcon.CHECK_CIRCLE));
        }

        Div pilotNotice = new Div(I18n.t("nav.privacy"));
        pilotNotice.addClassName("drawer-footnote");
        LegalLinks legalLinks = new LegalLinks();
        legalLinks.addClassName("drawer-legal-links");
        Div drawerFooter = new Div(pilotNotice, legalLinks);
        drawerFooter.addClassName("drawer-footer");
        drawer.add(brand, demo, navigation, drawerFooter);
        return drawer;
    }

    private Anchor navLink(String label, String href, VaadinIcon iconType) {
        Anchor link = new Anchor(href, label);
        link.addClassName("nav-link");
        Icon icon = iconType.create();
        icon.setSize("1.15rem");
        link.addComponentAsFirst(icon);
        return link;
    }

    private Authentication currentAuthentication() {
        return SecurityContextHolder.getContext().getAuthentication();
    }

    private boolean hasRole(Collection<? extends GrantedAuthority> authorities, String role) {
        return authorities.stream().anyMatch(authority -> authority.getAuthority().equals("ROLE_" + role));
    }

    private String roleLabel(Collection<? extends GrantedAuthority> authorities) {
        if (hasRole(authorities, "PRACTICE")) {
            return I18n.t("role.practice");
        }
        if (hasRole(authorities, "STAFF")) {
            return I18n.t("role.staff");
        }
        return I18n.t("role.patient");
    }

    private String displayName(String username) {
        String patientDisplayName = patientProfiles.findByUsername(username)
                .map(profile -> profile.getDisplayName())
                .orElse(null);
        if (patientDisplayName != null) {
            return patientDisplayName;
        }
        return switch (username) {
            case "patient.anna" -> "Anna Demo";
            case "patient.ben" -> "Ben Demo";
            case "patient.clara" -> "Clara Demo";
            case "praxis.haut" -> "Hautarztpraxis am Rosenthaler Platz";
            case "praxis.derma.friedrich" -> "Dermatologie Friedrichstraße Demo";
            case "praxis.derma.invaliden" -> "Hautzentrum Invalidenstraße Demo";
            case "praxis.derma.goerlitzer" -> "Dermatologie Görlitzer Park Demo";
            case "praxis.ortho.spreebogen" -> "Orthopädie Spreebogen Demo";
            case "praxis.gyn.kreuzberg" -> "Frauenarztpraxis Kreuzberg Demo";
            case "praxis.augen.mitte" -> "Augenärzte Mitte Demo";
            case "praxis.hno.prenzlauer" -> "HNO Prenzlauer Tor Demo";
            case "praxis.hausarzt.friedrich" -> "Hausarztzentrum Friedrichstraße Demo";
            case "praxis.hausarzt.kreuzberg" -> "Hausarztpraxis am Kottbusser Tor Demo";
            case "praxis.ortho.prenzlauer" -> "Orthopädie Prenzlauer Berg Demo";
            case "praxis.gyn.mitte" -> "Frauenärzte Alexanderplatz Demo";
            case "praxis.augen.kreuzberg" -> "Augenzentrum Mehringdamm Demo";
            case "praxis.hno.friedrich" -> "HNO Friedrichshain Demo";
            case "praxis.derma.prenzlauer" -> "Dermatologie Kollwitzplatz Demo";
            case "portal.mia" -> "Mia vom Portalteam";
            default -> username;
        };
    }
}
