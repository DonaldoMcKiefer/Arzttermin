package com.kiefer.arzttermin.ui;

import com.kiefer.arzttermin.service.PracticeOnboardingException;
import com.kiefer.arzttermin.service.PracticeOnboardingService;
import com.kiefer.arzttermin.service.PracticeOnboardingService.ApplicationCommand;
import com.kiefer.arzttermin.ui.i18n.I18n;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.dependency.CssImport;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.ListItem;
import com.vaadin.flow.component.html.OrderedList;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.textfield.EmailField;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.server.auth.AnonymousAllowed;

import java.util.List;

@Route(PracticeSignupView.ROUTE)
@AnonymousAllowed
@CssImport("./themes/terminfinder/views/signup-view.css")
@CssImport("./themes/terminfinder/views/practice-onboarding-view.css")
public class PracticeSignupView extends PracticeOnboardingPage {

    static final String ROUTE = "praxis/registrieren";

    private enum Step {
        PRACTICE("onboarding.step.practice", "onboarding.practice.description"),
        CONTACT("onboarding.step.contact", "onboarding.contact.description"),
        REVIEW("onboarding.step.review", "onboarding.review.description");

        private final String titleKey;
        private final String descriptionKey;

        Step(String titleKey, String descriptionKey) {
            this.titleKey = titleKey;
            this.descriptionKey = descriptionKey;
        }
    }

    private final PracticeOnboardingService onboarding;
    private final TextField practiceName = field("onboarding.field.practice_name", "organization", 180);
    private final TextField street = field("onboarding.field.street", "street-address", 180);
    private final TextField postalCode = field("signup.field.postal_code", "postal-code", 5);
    private final TextField city = field("signup.field.city", "address-level2", 120);
    private final TextField phone = field("onboarding.field.phone", "tel", 40);
    private final TextField applicantName = field("onboarding.field.name", "name", 160);
    private final TextField applicantRole = field("onboarding.field.role", "organization-title", 80);
    private final EmailField email = new EmailField(I18n.t("onboarding.field.work_email"));
    private final Checkbox privacy = new Checkbox(I18n.t("legal.signup.privacy_acknowledgement"));

    public PracticeSignupView(PracticeOnboardingService onboarding) {
        super("onboarding.signup.title", "onboarding.signup.heading", "onboarding.signup.intro");
        this.onboarding = onboarding;
        postalCode.setAllowedCharPattern("[0-9]");
        postalCode.getElement().setAttribute("inputmode", "numeric");
        phone.getElement().setAttribute("inputmode", "tel");
        email.setMaxLength(100);
        email.setRequiredIndicatorVisible(true);
        email.getElement().setAttribute("autocomplete", "email");
        render(Step.PRACTICE, false);
    }

    private void render(Step step, boolean moveFocus) {
        status.setVisible(false);
        H2 heading = heading(step.titleKey);
        card.removeAll();
        card.add(progress(step), heading, new Paragraph(I18n.t(step.descriptionKey)));
        switch (step) {
            case PRACTICE -> card.add(grid(practiceName, street, postalCode, city, phone));
            case CONTACT -> card.add(grid(applicantName, applicantRole, email));
            case REVIEW -> card.add(review(), privacyNotice(privacy));
        }
        card.add(status, actions(step), loginLink());
        if (moveFocus) {
            focus(heading);
        }
    }

    private OrderedList progress(Step step) {
        OrderedList steps = new OrderedList();
        steps.addClassName("practice-signup-steps");
        steps.getElement().setAttribute("aria-label", I18n.t("onboarding.step.label"));
        for (Step item : Step.values()) {
            ListItem label = new ListItem(I18n.t(item.titleKey));
            if (item == step) {
                label.getElement().setAttribute("aria-current", "step");
            }
            steps.add(label);
        }
        return steps;
    }

    private Div grid(Component... fields) {
        Div grid = new Div(fields);
        grid.addClassName("signup-form-grid");
        return grid;
    }

    private Div review() {
        Div review = new Div(
                new H3(I18n.t("onboarding.step.practice")),
                new Span(practiceName.getValue().strip()),
                new Span(street.getValue().strip()),
                new Span(postalCode.getValue().strip() + " " + city.getValue().strip()),
                new Span(phone.getValue().strip()),
                new H3(I18n.t("onboarding.step.contact")),
                new Span(applicantName.getValue().strip()),
                new Span(applicantRole.getValue().strip()),
                new Span(email.getValue().strip()));
        review.addClassName("practice-signup-review");
        return review;
    }

    private Div actions(Step step) {
        Div actions = new Div();
        actions.addClassName("practice-onboarding-actions");
        if (step != Step.PRACTICE) {
            Button previous = new Button(I18n.t("onboarding.action.previous"), event ->
                    render(step == Step.REVIEW ? Step.CONTACT : Step.PRACTICE, true));
            actions.add(previous);
        }
        Button next = primaryButton(step == Step.REVIEW ? "onboarding.action.apply" : "onboarding.action.next");
        next.addClickListener(event -> advance(step, next));
        actions.add(next);
        return actions;
    }

    private void advance(Step step, Button submit) {
        status.setVisible(false);
        switch (step) {
            case PRACTICE -> {
                if (validatePractice()) {
                    render(Step.CONTACT, true);
                }
            }
            case CONTACT -> {
                if (validateContact()) {
                    render(Step.REVIEW, true);
                }
            }
            case REVIEW -> apply(submit);
        }
    }

    private boolean validatePractice() {
        List<TextField> fields = List.of(practiceName, street, postalCode, city, phone);
        String phoneValue = phone.getValue().strip();
        String postalValue = postalCode.getValue().strip();
        for (TextField field : fields) {
            field.setInvalid(field.getValue().strip().length() < 2);
        }
        postalCode.setInvalid(!postalValue.matches("[0-9]{5}"));
        phone.setInvalid(!phoneValue.matches("\\+?[0-9() /.-]{5,40}")
                || phoneValue.chars().filter(Character::isDigit).count() < 5);
        return fields.stream().filter(TextField::isInvalid).findFirst().map(field -> {
            showError("onboarding.error.invalid_practice");
            field.focus();
            return false;
        }).orElse(true);
    }

    private boolean validateContact() {
        applicantName.setInvalid(applicantName.getValue().strip().length() < 2);
        applicantRole.setInvalid(applicantRole.getValue().strip().length() < 2);
        email.setInvalid(!email.getValue().strip().matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+"));
        if (applicantName.isInvalid() || applicantRole.isInvalid()) {
            showError("onboarding.error.invalid_contact");
            (applicantName.isInvalid() ? applicantName : applicantRole).focus();
            return false;
        }
        if (email.isInvalid()) {
            showError("onboarding.error.invalid_email");
            email.focus();
            return false;
        }
        return true;
    }

    private void apply(Button submit) {
        privacy.setInvalid(!privacy.getValue());
        if (privacy.isInvalid()) {
            showError("legal.signup.privacy_required");
            privacy.focus();
            return;
        }
        submit.setEnabled(false);
        try {
            onboarding.apply(new ApplicationCommand(practiceName.getValue(), street.getValue(),
                    postalCode.getValue(), city.getValue(), phone.getValue(), applicantName.getValue(),
                    applicantRole.getValue(), email.getValue(), privacy.getValue()));
            showResult("onboarding.applied.heading", "onboarding.applied.copy", true);
        } catch (PracticeOnboardingException exception) {
            showError(exception);
        } finally {
            submit.setEnabled(true);
        }
    }

    private TextField field(String key, String autocomplete, int maxLength) {
        TextField field = new TextField(I18n.t(key));
        field.setMaxLength(maxLength);
        field.setRequiredIndicatorVisible(true);
        field.getElement().setAttribute("autocomplete", autocomplete);
        return field;
    }
}
