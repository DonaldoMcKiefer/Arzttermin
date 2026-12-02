package com.kiefer.arzttermin.ui;

import com.kiefer.arzttermin.service.PatientRegistrationService;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.textfield.EmailField;
import com.vaadin.flow.component.textfield.PasswordField;
import com.vaadin.flow.internal.CurrentInstance;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class PatientSignupViewTest {

    @AfterEach
    void clearCurrentUi() {
        CurrentInstance.clearAll();
    }

    @Test
    void signupUsesAccountFriendlyFieldsAndOffersLoginReturn() {
        PatientRegistrationService registrationService = mock(PatientRegistrationService.class);
        CurrentInstance.clearAll();
        UI ui = new UI();
        UI.setCurrent(ui);
        PatientSignupView view = new PatientSignupView(registrationService);

        EmailField email = descendants(view)
                .filter(EmailField.class::isInstance)
                .map(EmailField.class::cast)
                .findFirst()
                .orElseThrow();
        assertThat(email.getElement().getAttribute("autocomplete")).isEqualTo("email");

        assertThat(descendants(view).filter(PasswordField.class::isInstance)).hasSize(2);
        assertThat(descendants(view)
                .filter(Anchor.class::isInstance)
                .map(Anchor.class::cast)
                .map(Anchor::getHref))
                .contains("login");
        assertThat(UI.getCurrent()).isSameAs(ui);
    }

    private Stream<Component> descendants(Component component) {
        return Stream.concat(Stream.of(component),
                component.getChildren().flatMap(this::descendants));
    }
}
