package com.kiefer.arzttermin.ui;

import com.kiefer.arzttermin.service.PatientRegistrationService;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.textfield.EmailField;
import com.vaadin.flow.component.textfield.PasswordField;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class PatientSignupViewTest {

    @AfterEach
    void clearCurrentUi() {
        UI.setCurrent(null);
    }

    @Test
    void signupUsesAccountFriendlyFieldsAndOffersLoginReturn() {
        UI.setCurrent(new UI());
        PatientSignupView view = new PatientSignupView(mock(PatientRegistrationService.class));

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
    }

    private Stream<Component> descendants(Component component) {
        return Stream.concat(Stream.of(component),
                component.getChildren().flatMap(this::descendants));
    }
}
