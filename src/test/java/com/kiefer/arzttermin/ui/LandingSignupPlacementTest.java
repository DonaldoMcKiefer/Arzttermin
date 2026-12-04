package com.kiefer.arzttermin.ui;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.html.Anchor;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

class LandingSignupPlacementTest {

    @AfterEach
    void clearCurrentUi() {
        UI.setCurrent(null);
    }

    @Test
    void signupIsVisibleInHeaderHeroAndFooter() {
        UI.setCurrent(new UI());
        LandingView view = new LandingView();

        List<Anchor> signupLinks = descendants(view)
                .filter(Anchor.class::isInstance)
                .map(Anchor.class::cast)
                .filter(anchor -> "registrieren".equals(anchor.getHref()))
                .toList();

        assertThat(signupLinks).hasSize(3);
        assertThat(signupLinks)
                .extracting(anchor -> anchor.getText())
                .allSatisfy(text -> assertThat(text).isNotBlank());

        assertThat(descendants(view)
                .filter(Anchor.class::isInstance)
                .map(Anchor.class::cast)
                .map(Anchor::getHref))
                .contains("praxis/registrieren");
    }

    private Stream<Component> descendants(Component component) {
        return Stream.concat(Stream.of(component),
                component.getChildren().flatMap(this::descendants));
    }
}
