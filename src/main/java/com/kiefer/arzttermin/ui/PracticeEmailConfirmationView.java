package com.kiefer.arzttermin.ui;

import com.kiefer.arzttermin.service.PracticeOnboardingException;
import com.kiefer.arzttermin.service.PracticeOnboardingService;
import com.kiefer.arzttermin.ui.i18n.I18n;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.dependency.CssImport;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.server.auth.AnonymousAllowed;

@Route("praxis/email-bestaetigen")
@AnonymousAllowed
@CssImport("./themes/terminfinder/views/signup-view.css")
@CssImport("./themes/terminfinder/views/practice-onboarding-view.css")
public class PracticeEmailConfirmationView extends PracticeOnboardingPage implements BeforeEnterObserver {

    private final PracticeOnboardingService onboarding;
    private String token;

    public PracticeEmailConfirmationView(PracticeOnboardingService onboarding) {
        super("onboarding.confirm.title", "onboarding.confirm.heading", "onboarding.confirm.intro");
        this.onboarding = onboarding;
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        token = linkToken(event);
        if (token.isBlank()) {
            showResult("onboarding.link.invalid_heading", "onboarding.error.invalid_link", false);
            return;
        }
        Button confirm = primaryButton("onboarding.confirm.action");
        confirm.addClassName("signup-submit");
        confirm.addClickListener(click -> confirmEmail(confirm));
        status.setVisible(false);
        card.removeAll();
        card.add(heading("onboarding.confirm.review"), new Paragraph(I18n.t("onboarding.confirm.description")),
                status, confirm);
    }

    private void confirmEmail(Button confirm) {
        confirm.setEnabled(false);
        try {
            onboarding.confirmApplication(token);
            token = null;
            clearLinkFromAddressBar();
            showResult("onboarding.confirmed.heading", "onboarding.confirmed.copy", true);
        } catch (PracticeOnboardingException exception) {
            showError(exception);
        } finally {
            confirm.setEnabled(true);
        }
    }
}
