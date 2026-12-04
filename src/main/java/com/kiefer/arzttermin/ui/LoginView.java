package com.kiefer.arzttermin.ui;

import com.kiefer.arzttermin.config.DemoCredentials;
import com.kiefer.arzttermin.ui.component.LegalLinks;
import com.kiefer.arzttermin.ui.i18n.I18n;
import com.kiefer.arzttermin.ui.i18n.LanguageSelector;
import com.vaadin.flow.component.Composite;
import com.vaadin.flow.component.details.Details;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.Icon;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.login.LoginForm;
import com.vaadin.flow.component.login.LoginI18n;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.HasDynamicTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.server.auth.AnonymousAllowed;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;

@Route("login")
@AnonymousAllowed
public class LoginView extends Composite<Div> implements BeforeEnterObserver, HasDynamicTitle {

    static final String REGISTERED_USERNAME_SESSION_ATTRIBUTE =
            "arzttermin.registered-patient-username";

    private final LoginForm loginForm = new LoginForm();
    private final Div registrationSuccess = new Div();

    public LoginView() {
        Div page = getContent();
        page.addClassName("login-page");

        Div topbar = new Div();
        topbar.addClassName("login-topbar");
        Anchor back = new Anchor("", I18n.t("login.back"));
        back.addClassName("login-back-link");
        topbar.add(back, new LanguageSelector());

        Div introduction = new Div();
        introduction.addClassName("login-introduction");
        introduction.add(new BrandLogo(),
                new H1(I18n.t("login.hero.title")),
                new Paragraph(I18n.t("login.hero.copy")),
                createDemoNotice(),
                createRoleOverview());

        Div signInCard = new Div();
        signInCard.addClassName("login-card");
        H2 title = new H2(I18n.t("login.welcome"));
        Paragraph subtitle = new Paragraph(I18n.t("login.subtitle"));
        subtitle.addClassName("muted");

        configureLoginForm();
        configureRegistrationSuccess();
        signInCard.add(title, subtitle, registrationSuccess, loginForm,
                createSignupPrompt(), createPracticeSignupPrompt(), createAccountList());

        LegalLinks legalLinks = new LegalLinks();
        legalLinks.addClassName("public-page-legal-links");
        page.add(topbar, introduction, signInCard, legalLinks);
    }

    private void configureLoginForm() {
        LoginI18n i18n = new LoginI18n();
        LoginI18n.Form form = new LoginI18n.Form();
        form.setTitle("");
        form.setUsername(I18n.t("login.username"));
        form.setPassword(I18n.t("login.password"));
        form.setSubmit(I18n.t("login.submit"));
        form.setForgotPassword(I18n.t("login.forgot"));

        LoginI18n.ErrorMessage error = new LoginI18n.ErrorMessage();
        error.setTitle(I18n.t("login.error.title"));
        error.setMessage(I18n.t("login.error.message"));

        i18n.setForm(form);
        i18n.setErrorMessage(error);
        loginForm.setI18n(i18n);
        loginForm.setAction("login");
        loginForm.setForgotPasswordButtonVisible(false);
        loginForm.addClassName("login-form");
    }

    private Div createDemoNotice() {
        Div notice = new Div();
        notice.addClassName("demo-notice");
        Div label = new Div(I18n.t("demo.label"));
        label.addClassName("demo-label");
        Paragraph copy = new Paragraph(I18n.t("demo.notice"));
        notice.add(label, copy);
        return notice;
    }

    private void configureRegistrationSuccess() {
        registrationSuccess.addClassName("login-registration-success");
        registrationSuccess.getElement().setAttribute("role", "status");
        registrationSuccess.getElement().setAttribute("aria-live", "polite");
        registrationSuccess.add(
                VaadinIcon.CHECK_CIRCLE.create(),
                new Div(new H3(I18n.t("login.registered.title")),
                        new Paragraph(I18n.t("login.registered.copy"))));
        registrationSuccess.setVisible(false);
    }

    private Div createSignupPrompt() {
        Div prompt = new Div();
        prompt.addClassName("login-signup-prompt");
        prompt.add(new Span(I18n.t("login.signup.prompt")),
                new Anchor("registrieren", I18n.t("login.signup.cta")));
        return prompt;
    }

    private Div createPracticeSignupPrompt() {
        Anchor register = new Anchor(PracticeSignupView.ROUTE, I18n.t("onboarding.signup.heading"));
        Div prompt = new Div(register);
        prompt.addClassName("login-signup-prompt");
        return prompt;
    }

    private Div createRoleOverview() {
        Div section = new Div();
        section.addClassName("login-role-section");
        H2 title = new H2(I18n.t("login.roles.title"));
        Paragraph copy = new Paragraph(I18n.t("login.roles.copy"));

        Div roles = new Div();
        roles.addClassName("login-role-grid");
        roles.add(roleCard(VaadinIcon.SEARCH, I18n.t("role.patient"), I18n.t("login.role.patient.copy")),
                roleCard(VaadinIcon.CALENDAR, I18n.t("role.practice"), I18n.t("login.role.practice.copy")),
                roleCard(VaadinIcon.USERS, I18n.t("role.staff"), I18n.t("login.role.staff.copy")));
        section.add(title, copy, roles);
        return section;
    }

    private Div roleCard(VaadinIcon iconType, String title, String copy) {
        Div card = new Div();
        card.addClassName("login-role-card");
        Icon icon = iconType.create();
        icon.getElement().setAttribute("aria-label", title);
        card.add(icon, new Div(new H3(title), new Paragraph(copy)));
        return card;
    }

    private Div createAccountList() {
        Div wrapper = new Div();
        wrapper.addClassName("demo-accounts");
        Paragraph password = new Paragraph(I18n.t("demo.password") + " ");
        password.add(new com.vaadin.flow.component.html.Span(DemoCredentials.DISPLAY_PASSWORD));
        password.addClassName("demo-password");
        wrapper.add(password);

        List<DemoAccount> patients = List.of(
                new DemoAccount(I18n.t("demo.account.patient.auto"), "patient.anna"),
                new DemoAccount(I18n.t("demo.account.patient.personal"), "patient.ben"),
                new DemoAccount(I18n.t("demo.account.patient.other"), "patient.clara"));
        List<DemoAccount> practices = List.of(
                new DemoAccount("Hautarztpraxis am Rosenthaler Platz", "praxis.haut"),
                new DemoAccount("Dermatologie Friedrichstraße Demo", "praxis.derma.friedrich"),
                new DemoAccount("Hautzentrum Invalidenstraße Demo", "praxis.derma.invaliden"),
                new DemoAccount("Dermatologie Görlitzer Park Demo", "praxis.derma.goerlitzer"),
                new DemoAccount("Orthopädie Spreebogen Demo", "praxis.ortho.spreebogen"),
                new DemoAccount("Frauenarztpraxis Kreuzberg Demo", "praxis.gyn.kreuzberg"),
                new DemoAccount("Augenärzte Mitte Demo", "praxis.augen.mitte"),
                new DemoAccount("HNO Prenzlauer Tor Demo", "praxis.hno.prenzlauer"),
                new DemoAccount("Hausarztzentrum Friedrichstraße Demo", "praxis.hausarzt.friedrich"),
                new DemoAccount("Hausarztpraxis am Kottbusser Tor Demo", "praxis.hausarzt.kreuzberg"),
                new DemoAccount("Orthopädie Prenzlauer Berg Demo", "praxis.ortho.prenzlauer"),
                new DemoAccount("Frauenärzte Alexanderplatz Demo", "praxis.gyn.mitte"),
                new DemoAccount("Augenzentrum Mehringdamm Demo", "praxis.augen.kreuzberg"),
                new DemoAccount("HNO Friedrichshain Demo", "praxis.hno.friedrich"),
                new DemoAccount("Dermatologie Kollwitzplatz Demo", "praxis.derma.prenzlauer"));
        List<DemoAccount> staff = List.of(
                new DemoAccount(I18n.t("demo.account.staff"), "portal.mia"));

        wrapper.add(accountGroup(I18n.t("role.patient"), I18n.t("login.role.patient.copy"), patients, true),
                accountGroup(I18n.t("role.practice"), I18n.t("login.role.practice.copy"), practices, false),
                accountGroup(I18n.t("role.staff"), I18n.t("login.role.staff.copy"), staff, false));
        return wrapper;
    }

    private Details accountGroup(String title, String copy, List<DemoAccount> accounts, boolean opened) {
        Div content = new Div();
        content.addClassName("demo-account-group-content");
        Paragraph description = new Paragraph(copy);
        description.addClassName("demo-account-group-description");
        content.add(description);
        accounts.forEach(account -> content.add(createAccountRow(account)));

        Details details = new Details(title + " · " + accounts.size(), content);
        details.addClassName("demo-account-group");
        details.setOpened(opened);
        return details;
    }

    private Div createAccountRow(DemoAccount account) {
        Div row = new Div();
        row.addClassName("demo-account-row");
        Div description = new Div(account.description());
        description.addClassName("demo-account-description");
        com.vaadin.flow.component.html.Span username = new com.vaadin.flow.component.html.Span(account.username());
        username.addClassName("demo-account-username");
        row.add(description, username);
        row.getElement().setAttribute("role", "button");
        row.getElement().setAttribute("tabindex", "0");
        row.getElement().setAttribute("aria-label", I18n.t("demo.account.fill", account.username()));
        row.addClickListener(event -> fillUsername(account.username()));
        row.getElement().addEventListener("keydown", event -> fillUsername(account.username()))
                .setFilter("event.key === 'Enter' || event.key === ' '");
        return row;
    }

    private void fillUsername(String username) {
        loginForm.getElement().executeJs(
                "const input = this.shadowRoot.querySelector('vaadin-login-form-wrapper')"
                        + ".shadowRoot.querySelector('vaadin-text-field input');"
                        + "input.value = $0; input.dispatchEvent(new Event('input', {bubbles:true, composed:true}));",
                username);
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        boolean hasError = event.getLocation().getQueryParameters().getParameters().containsKey("error");
        loginForm.setError(hasError);
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.isAuthenticated()
                && !"anonymousUser".equals(authentication.getName())) {
            event.forwardTo("overview");
            return;
        }
        if (event.getLocation().getQueryParameters().getParameters().containsKey("registered")) {
            registrationSuccess.setVisible(true);
            Object username = event.getUI().getSession()
                    .getAttribute(REGISTERED_USERNAME_SESSION_ATTRIBUTE);
            if (username instanceof String registeredUsername && !registeredUsername.isBlank()) {
                fillUsername(registeredUsername);
                event.getUI().getSession().getSession()
                        .removeAttribute(REGISTERED_USERNAME_SESSION_ATTRIBUTE);
            }
        }
    }

    @Override
    public String getPageTitle() {
        return I18n.t("login.title");
    }

    private record DemoAccount(String description, String username) {
    }
}
