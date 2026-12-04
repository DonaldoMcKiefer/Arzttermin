package com.kiefer.arzttermin.ui;

import com.kiefer.arzttermin.service.PracticeOnboardingService;
import com.kiefer.arzttermin.service.PracticeOnboardingService.ApplicationCommand;
import com.kiefer.arzttermin.service.PracticeOnboardingService.InviteView;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.textfield.EmailField;
import com.vaadin.flow.component.textfield.PasswordField;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.internal.CurrentInstance;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.Location;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Locale;
import java.util.function.Predicate;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

class PracticeOnboardingViewsTest {

    private final PracticeOnboardingService onboarding = mock(PracticeOnboardingService.class);
    private UI ui;

    @BeforeEach
    void setCurrentUi() {
        CurrentInstance.clearAll();
        ui = new UI();
        ui.setLocale(Locale.GERMAN);
        UI.setCurrent(ui);
    }

    @AfterEach
    void clearCurrentUi() {
        CurrentInstance.clearAll();
    }

    @Test
    void wizardKeepsFieldsWhenGoingBackAndSubmitsOnlyAfterReview() {
        PracticeSignupView view = new PracticeSignupView(onboarding);

        text(view, "Praxisname").setValue("Hautarztpraxis Test");
        text(view, "Straße und Hausnummer").setValue("Musterstraße 14");
        text(view, "Postleitzahl").setValue("10115");
        text(view, "Ort").setValue("Berlin");
        text(view, "Öffentliche Praxistelefonnummer").setValue("+49 30 5551234");
        button(view, "Weiter").click();

        text(view, "Vor- und Nachname").setValue("Alina Muster");
        text(view, "Funktion in der Praxis").setValue("Praxisleitung");
        find(view, EmailField.class, field -> true).setValue("practice@example.test");
        button(view, "Zurück").click();
        assertThat(text(view, "Praxisname").getValue()).isEqualTo("Hautarztpraxis Test");
        button(view, "Weiter").click();
        assertThat(text(view, "Vor- und Nachname").getValue()).isEqualTo("Alina Muster");
        button(view, "Weiter").click();
        verifyNoInteractions(onboarding);

        button(view, "Antrag absenden").click();
        verifyNoInteractions(onboarding);
        find(view, Checkbox.class, checkbox -> true).setValue(true);
        button(view, "Antrag absenden").click();

        verify(onboarding).apply(new ApplicationCommand("Hautarztpraxis Test", "Musterstraße 14", "10115",
                "Berlin", "+49 30 5551234", "Alina Muster", "Praxisleitung", "practice@example.test", true));
        assertThat(view.getElement().getTextRecursively()).contains("Antrag übermittelt");
    }

    @Test
    void openingEmailConfirmationDoesNotConsumeTheLink() {
        PracticeEmailConfirmationView view = new PracticeEmailConfirmationView(onboarding);
        view.beforeEnter(navigation("praxis/email-bestaetigen?token=test-only-link"));
        verifyNoInteractions(onboarding);

        button(view, "E-Mail bestätigen").click();
        verify(onboarding).confirmApplication("test-only-link");
        assertThat(view.getElement().getTextRecursively()).contains("E-Mail-Adresse bestätigt");
    }

    @Test
    void openingAnInvitationReadsItAndExplicitPasswordSetupAcceptsIt() {
        when(onboarding.inspectInvite("test-only-link"))
                .thenReturn(new InviteView("Hautarztpraxis Test", "employee@example.test", ""));
        PracticeInvitationView view = new PracticeInvitationView(onboarding);

        view.beforeEnter(navigation("praxis/einladung?token=test-only-link"));
        verify(onboarding).inspectInvite("test-only-link");
        verifyNoMoreInteractions(onboarding);

        text(view, "Vor- und Nachname").setValue("Alex Muster");
        find(view, PasswordField.class, field -> field.getLabel().equals("Passwort"))
                .setValue("synthetic-test-password");
        find(view, PasswordField.class, field -> field.getLabel().equals("Passwort wiederholen"))
                .setValue("synthetic-test-password");
        find(view, Checkbox.class, checkbox -> true).setValue(true);
        button(view, "Konto aktivieren").click();

        verify(onboarding).acceptInvite("test-only-link", "Alex Muster", "synthetic-test-password",
                "synthetic-test-password", true);
        assertThat(view.getElement().getTextRecursively()).contains("Ihr Zugang ist aktiv");
    }

    private static BeforeEnterEvent navigation(String location) {
        BeforeEnterEvent event = mock(BeforeEnterEvent.class);
        when(event.getLocation()).thenReturn(new Location(location));
        return event;
    }

    private static Button button(Component view, String label) {
        return find(view, Button.class, button -> button.getText().equals(label));
    }

    private static TextField text(Component view, String label) {
        return find(view, TextField.class, field -> field.getLabel().equals(label));
    }

    private static <T extends Component> T find(Component view, Class<T> type, Predicate<T> predicate) {
        return descendants(view).filter(type::isInstance).map(type::cast).filter(predicate).findFirst().orElseThrow();
    }

    private static Stream<Component> descendants(Component component) {
        return Stream.concat(Stream.of(component), component.getChildren().flatMap(PracticeOnboardingViewsTest::descendants));
    }
}
