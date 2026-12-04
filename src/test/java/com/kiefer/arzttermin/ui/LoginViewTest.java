package com.kiefer.arzttermin.ui;

import com.kiefer.arzttermin.config.DemoCredentials;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.html.Anchor;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

class LoginViewTest {

    @AfterEach
    void clearCurrentUi() {
        UI.setCurrent(null);
    }

    @Test
    void loginPageShowsOnlyTheDisplayPasswordHint() {
        UI.setCurrent(new UI());
        LoginView view = new LoginView();

        Paragraph passwordHint = descendants(view)
                .filter(Paragraph.class::isInstance)
                .map(Paragraph.class::cast)
                .filter(component -> component.getClassNames().contains("demo-password"))
                .findFirst()
                .orElseThrow();

        assertThat(passwordHint.getChildren())
                .filteredOn(Span.class::isInstance)
                .map(Span.class::cast)
                .extracting(Span::getText)
                .containsExactly(DemoCredentials.DISPLAY_PASSWORD)
                .doesNotContain(DemoCredentials.PASSWORD);
    }

    @Test
    void loginPageOffersPatientAndPracticeRegistration() {
        UI.setCurrent(new UI());
        LoginView view = new LoginView();

        assertThat(descendants(view)
                .filter(Anchor.class::isInstance)
                .map(Anchor.class::cast)
                .map(Anchor::getHref))
                .contains("registrieren", "praxis/registrieren");
    }

    private Stream<Component> descendants(Component component) {
        return Stream.concat(Stream.of(component),
                component.getChildren().flatMap(this::descendants));
    }
}
