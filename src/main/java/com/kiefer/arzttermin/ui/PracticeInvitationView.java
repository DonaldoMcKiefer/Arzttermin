package com.kiefer.arzttermin.ui;

import com.kiefer.arzttermin.service.PracticeOnboardingException;
import com.kiefer.arzttermin.service.PracticeOnboardingService;
import com.kiefer.arzttermin.service.PracticeOnboardingService.InviteView;
import com.kiefer.arzttermin.ui.i18n.I18n;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.dependency.CssImport;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.textfield.PasswordField;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.server.auth.AnonymousAllowed;

@Route("praxis/einladung")
@AnonymousAllowed
@CssImport("./themes/terminfinder/views/signup-view.css")
@CssImport("./themes/terminfinder/views/practice-onboarding-view.css")
public class PracticeInvitationView extends PracticeOnboardingPage implements BeforeEnterObserver {

    private final PracticeOnboardingService onboarding;
    private final TextField name = new TextField(I18n.t("onboarding.field.name"));
    private final PasswordField password = new PasswordField(I18n.t("signup.field.password"));
    private final PasswordField confirmation = new PasswordField(I18n.t("signup.field.password_confirmation"));
    private final Checkbox privacy = new Checkbox(I18n.t("legal.signup.privacy_acknowledgement"));
    private String token;

    public PracticeInvitationView(PracticeOnboardingService onboarding) {
        super("onboarding.invite.title", "onboarding.invite.heading", "onboarding.invite.intro");
        this.onboarding = onboarding;
        name.setRequiredIndicatorVisible(true);
        name.setMaxLength(160);
        name.getElement().setAttribute("autocomplete", "name");
        configurePassword(password);
        configurePassword(confirmation);
        password.setHelperText(I18n.t("signup.field.password.helper"));
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        token = linkToken(event);
        if (token.isBlank()) {
            invalidLink();
            return;
        }
        try {
            renderForm(onboarding.inspectInvite(token));
        } catch (PracticeOnboardingException exception) {
            invalidLink();
        }
    }

    private void renderForm(InviteView invite) {
        name.setValue(invite.name() == null ? "" : invite.name());
        password.clear();
        confirmation.clear();
        privacy.clear();
        status.setVisible(false);
        Div fields = new Div(name, password, confirmation);
        name.addClassName("signup-field-wide");
        fields.addClassName("signup-form-grid");
        Button accept = primaryButton("onboarding.invite.action");
        accept.addClassName("signup-submit");
        accept.addClickListener(event -> acceptInvite(accept));

        card.removeAll();
        card.add(heading("onboarding.invite.credentials"),
                new Paragraph(I18n.t("onboarding.invite.details", invite.practiceName(), invite.email())),
                fields, privacyNotice(privacy), status, accept);
    }

    private void acceptInvite(Button accept) {
        status.setVisible(false);
        privacy.setInvalid(!privacy.getValue());
        if (privacy.isInvalid()) {
            showError("legal.signup.privacy_required");
            privacy.focus();
            return;
        }
        accept.setEnabled(false);
        try {
            onboarding.acceptInvite(token, name.getValue(), password.getValue(), confirmation.getValue(),
                    privacy.getValue());
            token = null;
            password.clear();
            confirmation.clear();
            clearLinkFromAddressBar();
            showResult("onboarding.invite.accepted", "onboarding.invite.accepted_copy", true);
        } catch (PracticeOnboardingException exception) {
            showError(exception);
        } finally {
            accept.setEnabled(true);
        }
    }

    private void invalidLink() {
        token = null;
        showResult("onboarding.link.invalid_heading", "onboarding.invite.invalid", false);
    }

    private void configurePassword(PasswordField field) {
        field.setRequiredIndicatorVisible(true);
        field.setMinLength(12);
        field.setMaxLength(72);
        field.getElement().setAttribute("autocomplete", "new-password");
    }
}
