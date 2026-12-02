package com.kiefer.arzttermin.ui;

import com.kiefer.arzttermin.service.PatientRegistrationException;
import com.kiefer.arzttermin.service.PatientRegistrationFailure;
import com.kiefer.arzttermin.service.PatientRegistrationService;
import com.kiefer.arzttermin.service.dto.PatientRegistrationCommand;
import com.kiefer.arzttermin.ui.component.LegalLinks;
import com.kiefer.arzttermin.ui.i18n.I18n;
import com.kiefer.arzttermin.ui.i18n.LanguageSelector;
import com.vaadin.flow.component.Composite;
import com.vaadin.flow.component.Key;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.dependency.CssImport;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.textfield.EmailField;
import com.vaadin.flow.component.textfield.PasswordField;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.HasDynamicTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.router.RouteAlias;
import com.vaadin.flow.server.auth.AnonymousAllowed;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

@Route("registrieren")
@RouteAlias("signup")
@AnonymousAllowed
@CssImport("./themes/terminfinder/views/signup-view.css")
public class PatientSignupView extends Composite<Div> implements BeforeEnterObserver, HasDynamicTitle {

    private final PatientRegistrationService registrationService;

    private final TextField displayName = new TextField(I18n.t("signup.field.name"));
    private final EmailField email = new EmailField(I18n.t("signup.field.email"));
    private final TextField postalCode = new TextField(I18n.t("signup.field.postal_code"));
    private final TextField city = new TextField(I18n.t("signup.field.city"));
    private final PasswordField password = new PasswordField(I18n.t("signup.field.password"));
    private final PasswordField passwordConfirmation =
            new PasswordField(I18n.t("signup.field.password_confirmation"));
    private final Checkbox privacyConsent = new Checkbox(I18n.t("legal.signup.privacy_acknowledgement"));
    private final Div formStatus = new Div();
    private final Button submit = new Button(I18n.t("signup.submit"), VaadinIcon.USER_CHECK.create());

    public PatientSignupView(PatientRegistrationService registrationService) {
        this.registrationService = registrationService;
        configureFields();

        Div page = getContent();
        page.addClassName("signup-page");
        LegalLinks legalLinks = new LegalLinks();
        legalLinks.addClassName("public-page-legal-links");
        page.add(createTopbar(), createIntroduction(), createSignupCard(), legalLinks);
    }

    private Div createTopbar() {
        Div topbar = new Div();
        topbar.addClassName("signup-topbar");
        Anchor back = new Anchor("", I18n.t("signup.back"));
        back.addClassName("signup-back-link");
        topbar.add(back, new LanguageSelector());
        return topbar;
    }

    private Div createIntroduction() {
        Div introduction = new Div();
        introduction.addClassName("signup-introduction");
        Div eyebrow = new Div(I18n.t("signup.eyebrow"));
        eyebrow.addClassName("eyebrow");
        introduction.add(
                new BrandLogo(),
                eyebrow,
                new H1(I18n.t("signup.hero.title")),
                new Paragraph(I18n.t("signup.hero.copy")),
                createBenefit(VaadinIcon.CLOCK, "signup.benefit.fast"),
                createBenefit(VaadinIcon.LOCK, "signup.benefit.sparse"),
                createBenefit(VaadinIcon.CREDIT_CARD, "signup.benefit.payment"));
        return introduction;
    }

    private Div createBenefit(VaadinIcon iconType, String key) {
        Div benefit = new Div();
        benefit.addClassName("signup-benefit");
        benefit.add(iconType.create(), new Span(I18n.t(key)));
        return benefit;
    }

    private Div createSignupCard() {
        Div card = new Div();
        card.addClassName("signup-card");

        H2 title = new H2(I18n.t("signup.form.title"));
        Paragraph subtitle = new Paragraph(I18n.t("signup.form.copy"));
        subtitle.addClassName("muted");

        Div grid = new Div(displayName, email, postalCode, city, password, passwordConfirmation);
        grid.addClassName("signup-form-grid");
        displayName.addClassName("signup-field-wide");
        email.addClassName("signup-field-wide");

        formStatus.addClassName("signup-form-status");
        formStatus.getElement().setAttribute("role", "alert");
        formStatus.getElement().setAttribute("aria-live", "polite");
        formStatus.setVisible(false);

        submit.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        submit.addClassName("signup-submit");
        submit.addClickListener(event -> register());

        Div signIn = new Div(new Span(I18n.t("signup.login.prompt") + " "),
                new Anchor("login", I18n.t("signup.login.cta")));
        signIn.addClassName("signup-login-prompt");

        Div privacyNotice = new Div(privacyConsent,
                new Anchor("datenschutz", I18n.t("legal.signup.privacy_link")));
        privacyNotice.addClassName("signup-privacy-notice");

        card.add(title, subtitle, grid, privacyNotice, formStatus, submit, signIn);
        return card;
    }

    private void configureFields() {
        configureRequired(displayName, 160, "name");
        displayName.setMinLength(2);
        displayName.setHelperText(I18n.t("signup.field.name.helper"));

        email.setRequiredIndicatorVisible(true);
        email.setMaxLength(100);
        email.setClearButtonVisible(true);
        email.getElement().setAttribute("autocomplete", "email");
        email.setHelperText(I18n.t("signup.field.email.helper"));

        configureRequired(postalCode, 5, "postal-code");
        postalCode.setMinLength(5);
        postalCode.setAllowedCharPattern("[0-9]");
        postalCode.setPattern("[0-9]{5}");

        configureRequired(city, 120, "address-level2");
        city.setMinLength(2);

        configurePassword(password);
        password.setHelperText(I18n.t("signup.field.password.helper"));
        configurePassword(passwordConfirmation);
        passwordConfirmation.addKeyPressListener(Key.ENTER, event -> register());

        privacyConsent.setRequiredIndicatorVisible(true);
    }

    private void configureRequired(TextField field, int maxLength, String autocomplete) {
        field.setRequiredIndicatorVisible(true);
        field.setMaxLength(maxLength);
        field.setClearButtonVisible(true);
        field.getElement().setAttribute("autocomplete", autocomplete);
    }

    private void configurePassword(PasswordField field) {
        field.setRequiredIndicatorVisible(true);
        field.setMinLength(12);
        field.setMaxLength(72);
        field.getElement().setAttribute("autocomplete", "new-password");
    }

    private void register() {
        clearValidation();
        submit.setEnabled(false);
        try {
            PatientRegistrationService.RegistrationReceipt receipt = registrationService.register(
                    new PatientRegistrationCommand(
                            displayName.getValue(),
                            email.getValue(),
                            postalCode.getValue(),
                            city.getValue(),
                            password.getValue(),
                            passwordConfirmation.getValue(),
                            privacyConsent.getValue()));
            password.clear();
            passwordConfirmation.clear();
            UI ui = UI.getCurrent();
            ui.getSession().setAttribute(LoginView.REGISTERED_USERNAME_SESSION_ATTRIBUTE, receipt.username());
            ui.navigate("login?registered");
        } catch (PatientRegistrationException exception) {
            showFailure(exception.getFailure());
        } finally {
            submit.setEnabled(true);
        }
    }

    private void showFailure(PatientRegistrationFailure failure) {
        String key = switch (failure) {
            case DISPLAY_NAME_INVALID -> {
                markInvalid(displayName, "signup.error.name");
                yield "signup.error.name";
            }
            case EMAIL_INVALID -> {
                markInvalid(email, "signup.error.email");
                yield "signup.error.email";
            }
            case EMAIL_ALREADY_REGISTERED -> {
                markInvalid(email, "signup.error.email_exists");
                yield "signup.error.email_exists";
            }
            case POSTAL_CODE_INVALID -> {
                markInvalid(postalCode, "signup.error.postal_code");
                yield "signup.error.postal_code";
            }
            case CITY_INVALID -> {
                markInvalid(city, "signup.error.city");
                yield "signup.error.city";
            }
            case PASSWORD_TOO_SHORT -> {
                markInvalid(password, "signup.error.password_short");
                yield "signup.error.password_short";
            }
            case PASSWORD_TOO_LONG -> {
                markInvalid(password, "signup.error.password_long");
                yield "signup.error.password_long";
            }
            case PASSWORD_MISMATCH -> {
                markInvalid(passwordConfirmation, "signup.error.password_mismatch");
                yield "signup.error.password_mismatch";
            }
            case PRIVACY_CONSENT_REQUIRED -> "legal.signup.privacy_required";
        };
        if (failure == PatientRegistrationFailure.PRIVACY_CONSENT_REQUIRED) {
            privacyConsent.setInvalid(true);
            privacyConsent.setErrorMessage(I18n.t(key));
            privacyConsent.focus();
        }
        formStatus.setText(I18n.t(key));
        formStatus.setVisible(true);
    }

    private void markInvalid(TextField field, String key) {
        field.setInvalid(true);
        field.setErrorMessage(I18n.t(key));
        field.focus();
    }

    private void markInvalid(EmailField field, String key) {
        field.setInvalid(true);
        field.setErrorMessage(I18n.t(key));
        field.focus();
    }

    private void markInvalid(PasswordField field, String key) {
        field.setInvalid(true);
        field.setErrorMessage(I18n.t(key));
        field.focus();
    }

    private void clearValidation() {
        displayName.setInvalid(false);
        email.setInvalid(false);
        postalCode.setInvalid(false);
        city.setInvalid(false);
        password.setInvalid(false);
        passwordConfirmation.setInvalid(false);
        privacyConsent.setInvalid(false);
        formStatus.setVisible(false);
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.isAuthenticated()
                && !"anonymousUser".equals(authentication.getName())) {
            event.forwardTo("overview");
        }
    }

    @Override
    public String getPageTitle() {
        return I18n.t("signup.title");
    }
}
