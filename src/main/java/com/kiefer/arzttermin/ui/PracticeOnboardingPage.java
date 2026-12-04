package com.kiefer.arzttermin.ui;

import com.kiefer.arzttermin.service.PracticeOnboardingException;
import com.kiefer.arzttermin.ui.component.LegalLinks;
import com.kiefer.arzttermin.ui.i18n.I18n;
import com.kiefer.arzttermin.ui.i18n.LanguageSelector;
import com.vaadin.flow.component.Composite;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Header;
import com.vaadin.flow.component.html.Main;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.HasDynamicTitle;

import java.util.List;

abstract class PracticeOnboardingPage extends Composite<Div> implements HasDynamicTitle {

    protected final Main card = new Main();
    protected final Div status = new Div();
    private final String pageTitleKey;

    protected PracticeOnboardingPage(String pageTitleKey, String headingKey, String introKey) {
        this.pageTitleKey = pageTitleKey;

        Header topbar = new Header();
        topbar.addClassName("signup-topbar");
        Anchor back = new Anchor("", I18n.t("signup.back"));
        back.addClassName("signup-back-link");
        topbar.add(back, new LanguageSelector());

        Div introduction = new Div(new BrandLogo(), new H1(I18n.t(headingKey)), new Paragraph(I18n.t(introKey)));
        introduction.addClassName("signup-introduction");

        card.addClassName("signup-card");
        status.addClassName("signup-form-status");
        status.getElement().setAttribute("role", "alert");
        status.setVisible(false);

        LegalLinks legalLinks = new LegalLinks();
        legalLinks.addClassName("public-page-legal-links");
        Div page = getContent();
        page.addClassNames("signup-page", "practice-onboarding-page");
        page.add(topbar, introduction, card, legalLinks);
    }

    @Override
    public String getPageTitle() {
        return I18n.t(pageTitleKey);
    }

    protected void showError(String key) {
        status.setText(I18n.t(key));
        status.setVisible(true);
    }

    protected void showError(PracticeOnboardingException exception) {
        String key = "onboarding.error." + exception.getCode();
        showError(I18n.t(key).equals(key) ? "common.action_failed" : key);
    }

    protected Button primaryButton(String key) {
        Button button = new Button(I18n.t(key));
        button.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        return button;
    }

    protected Anchor loginLink() {
        return new Anchor("login", I18n.t("signup.login.cta"));
    }

    protected Div privacyNotice(Checkbox acknowledgement) {
        acknowledgement.setRequiredIndicatorVisible(true);
        Anchor link = new Anchor("datenschutz", I18n.t("legal.signup.privacy_link"));
        link.setTarget("_blank");
        link.getElement().setAttribute("rel", "noopener noreferrer");
        Div notice = new Div(acknowledgement, link);
        notice.addClassName("signup-privacy-notice");
        return notice;
    }

    protected H2 heading(String key) {
        H2 heading = new H2(I18n.t(key));
        heading.getElement().setAttribute("tabindex", "-1");
        return heading;
    }

    protected void focus(H2 heading) {
        heading.getElement().executeJs("this.focus()");
    }

    protected void showResult(String headingKey, String copyKey, boolean moveFocus) {
        H2 heading = heading(headingKey);
        card.removeAll();
        card.add(heading, new Paragraph(I18n.t(copyKey)), loginLink());
        if (moveFocus) {
            focus(heading);
        }
    }

    protected static String linkToken(BeforeEnterEvent event) {
        List<String> tokens = event.getLocation().getQueryParameters().getParameters().get("token");
        return tokens != null && tokens.size() == 1 ? tokens.getFirst() : "";
    }

    protected void clearLinkFromAddressBar() {
        getUI().ifPresent(ui -> ui.getPage().executeJs(
                "history.replaceState(history.state, '', window.location.pathname)"));
    }
}
