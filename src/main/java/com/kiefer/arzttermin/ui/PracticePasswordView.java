package com.kiefer.arzttermin.ui;

import com.kiefer.arzttermin.service.PracticeOnboardingException;
import com.kiefer.arzttermin.service.PracticeOnboardingService;
import com.kiefer.arzttermin.ui.i18n.I18n;
import com.vaadin.flow.component.Composite;
import com.vaadin.flow.component.Key;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.dependency.CssImport;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.textfield.PasswordField;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.HasDynamicTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.spring.security.AuthenticationContext;
import jakarta.annotation.security.RolesAllowed;
import org.springframework.security.access.AccessDeniedException;

@Route(value = "konto/passwort", layout = MainLayout.class)
@RolesAllowed("PRACTICE")
@CssImport("./themes/terminfinder/views/workspaces.css")
public class PracticePasswordView extends Composite<Div> implements BeforeEnterObserver, HasDynamicTitle {

    private final PracticeOnboardingService onboarding;
    private final AuthenticationContext authentication;
    private final PasswordField current = passwordField("practice.password.current", "current-password");
    private final PasswordField password = passwordField("practice.password.new", "new-password");
    private final PasswordField confirmation = passwordField("practice.password.repeat", "new-password");
    private final Div error = new Div();

    public PracticePasswordView(PracticeOnboardingService onboarding, AuthenticationContext authentication) {
        this.onboarding = onboarding;
        this.authentication = authentication;

        Div page = getContent();
        page.addClassNames("content-page", "workspace-page", "practice-account-page");
        password.setHelperText(I18n.t("practice.password.hint"));
        confirmation.addKeyPressListener(Key.ENTER, event -> save());

        error.getElement().setAttribute("role", "alert");
        Button save = new Button(I18n.t("practice.password.save"), event -> save());
        save.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        Div form = new Div(new Paragraph(I18n.t("practice.password.intro")), current, password, confirmation, error, save);
        form.addClassNames("workspace-card", "practice-password-form");
        page.add(new H1(I18n.t("practice.password.title")), form);
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        if (!onboarding.canChangeOwnPassword()) {
            event.forwardTo("practice");
        }
    }

    private void save() {
        error.setText("");
        try {
            onboarding.changeOwnPassword(current.getValue(), password.getValue(), confirmation.getValue());
        } catch (PracticeOnboardingException exception) {
            error.setText(I18n.t("onboarding.error." + exception.getCode()));
            current.clear();
            current.focus();
            return;
        } catch (AccessDeniedException exception) {
            authentication.logout();
            return;
        }
        current.clear();
        password.clear();
        confirmation.clear();
        authentication.logout();
    }

    private static PasswordField passwordField(String label, String autocomplete) {
        PasswordField field = new PasswordField(I18n.t(label));
        field.getElement().setAttribute("autocomplete", autocomplete);
        field.setRequiredIndicatorVisible(true);
        field.setMaxLength(72);
        return field;
    }

    @Override
    public String getPageTitle() {
        return I18n.t("practice.password.title") + " | " + BrandLogo.NAME;
    }
}
