package com.kiefer.arzttermin.ui;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.html.Span;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class BrandLogoTest {

    @Test
    void wordmarkExposesTheDomainAndStylesHelpAsItsOwnAccent() {
        BrandLogo logo = new BrandLogo();

        assertThat(logo.getElement().getAttribute("role")).isEqualTo("img");
        assertThat(logo.getElement().getAttribute("aria-label")).isEqualTo("arzttermin.help");

        List<Component> logoParts = logo.getChildren().toList();
        assertThat(logoParts).hasSize(2);
        Span name = (Span) logoParts.get(1);
        List<Component> nameParts = name.getChildren().toList();
        assertThat(((Span) nameParts.get(0)).getText()).isEqualTo("arzttermin");
        assertThat(((Span) nameParts.get(1)).getText()).isEqualTo(".help");
        assertThat(nameParts.get(1).getElement().getClassList()).contains("brand-name-help");
    }
}
