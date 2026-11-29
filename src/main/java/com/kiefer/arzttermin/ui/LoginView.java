package com.kiefer.arzttermin.ui;

import com.kiefer.arzttermin.ui.i18n.I18n;
import com.kiefer.arzttermin.ui.i18n.LanguageSelector;
import com.vaadin.flow.component.Composite;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Paragraph;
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

    private final LoginForm loginForm = new LoginForm();

    public LoginView() {
        Div page = getContent();
        page.addClassName("login-page");

        Div languageSwitcher = new Div(new LanguageSelector());
        languageSwitcher.addClassName("login-language-switcher");

        Div introduction = new Div();
        introduction.addClassName("login-introduction");
        introduction.add(createBrand(),
                new H1(I18n.t("login.hero.title")),
                new Paragraph(I18n.t("login.hero.copy")),
                createDemoNotice());

        Div signInCard = new Div();
        signInCard.addClassName("login-card");
        H2 title = new H2(I18n.t("login.welcome"));
        Paragraph subtitle = new Paragraph(I18n.t("login.subtitle"));
        subtitle.addClassName("muted");

        configureLoginForm();
        signInCard.add(title, subtitle, loginForm, createAccountList());

        page.add(languageSwitcher, introduction, signInCard);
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

    private Div createBrand() {
        Div brand = new Div();
        brand.addClassName("brand-lockup");
        Div mark = new Div("+");
        mark.addClassName("brand-mark");
        Div text = new Div("Terminfinder");
        text.addClassName("brand-name");
        brand.add(mark, text);
        return brand;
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

    private Div createAccountList() {
        Div wrapper = new Div();
        wrapper.addClassName("demo-accounts");
        Paragraph password = new Paragraph(I18n.t("demo.password") + " ");
        password.add(new com.vaadin.flow.component.html.Span("demo"));
        password.addClassName("demo-password");
        wrapper.add(password);

        List.of(
                new DemoAccount(I18n.t("demo.account.patient.auto"), "patient.anna"),
                new DemoAccount(I18n.t("demo.account.patient.personal"), "patient.ben"),
                new DemoAccount(I18n.t("demo.account.patient.other"), "patient.clara"),
                new DemoAccount("Hautarztpraxis", "praxis.haut"),
                new DemoAccount("Dermatologie Friedrichstraße", "praxis.derma.friedrich"),
                new DemoAccount("Hautzentrum Invalidenstraße", "praxis.derma.invaliden"),
                new DemoAccount("Dermatologie Görlitzer Park", "praxis.derma.goerlitzer"),
                new DemoAccount("Orthopädie Spreebogen", "praxis.ortho.spreebogen"),
                new DemoAccount("Frauenarztpraxis Kreuzberg", "praxis.gyn.kreuzberg"),
                new DemoAccount("Augenärzte Mitte", "praxis.augen.mitte"),
                new DemoAccount("HNO Prenzlauer Tor", "praxis.hno.prenzlauer"),
                new DemoAccount("Hausarztzentrum Friedrichstraße", "praxis.hausarzt.friedrich"),
                new DemoAccount(I18n.t("demo.account.staff"), "portal.mia")
        ).forEach(account -> wrapper.add(createAccountRow(account)));
        return wrapper;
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
            event.forwardTo("");
        }
    }

    @Override
    public String getPageTitle() {
        return I18n.t("login.title");
    }

    private record DemoAccount(String description, String username) {
    }
}
