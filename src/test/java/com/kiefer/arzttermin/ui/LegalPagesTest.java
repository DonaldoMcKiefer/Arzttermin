package com.kiefer.arzttermin.ui;

import com.kiefer.arzttermin.config.LegalNoticeProperties;
import com.kiefer.arzttermin.ui.component.LegalLinks;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.Main;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

class LegalPagesTest {

    @AfterEach
    void clearCurrentUi() {
        UI.setCurrent(null);
    }

    @Test
    void everyLegalPageUsesSemanticMainHeadingAndPermanentLegalNavigation() {
        UI.setCurrent(new UI());
        LegalNoticeProperties properties = new LegalNoticeProperties();

        List<Component> pages = List.of(
                new ImprintView(properties),
                new PrivacyView(properties),
                new AccessibilityView(properties));

        for (Component page : pages) {
            assertThat(descendants(page).filter(Main.class::isInstance))
                    .as("main landmark in %s", page.getClass().getSimpleName())
                    .hasSize(1);
            assertThat(descendants(page).filter(H1.class::isInstance))
                    .as("single h1 in %s", page.getClass().getSimpleName())
                    .hasSize(1);
            assertThat(descendants(page).filter(LegalLinks.class::isInstance))
                    .as("legal navigation in %s", page.getClass().getSimpleName())
                    .hasSize(1);
            assertThat(hrefs(page))
                    .contains("impressum", "datenschutz", "barrierefreiheit");
        }
    }

    @Test
    void incompleteOperatorConfigurationIsClearlyVisible() {
        UI.setCurrent(new UI());
        LegalNoticeProperties properties = new LegalNoticeProperties();

        for (Component page : List.of(
                new ImprintView(properties),
                new PrivacyView(properties),
                new AccessibilityView(properties))) {
            assertThat(descendants(page)
                    .filter(component -> component.getClassNames().contains("legal-warning")))
                    .as("draft warning in %s", page.getClass().getSimpleName())
                    .isNotEmpty();
        }
    }

    @Test
    void accessibilityPageProvidesTheOfficialMarketSurveillanceContact() {
        UI.setCurrent(new UI());
        AccessibilityView page = new AccessibilityView(new LegalNoticeProperties());

        assertThat(hrefs(page))
                .contains("mailto:kontakt@mlbf-barrierefrei.de")
                .anyMatch(href -> href.startsWith("https://www.mlbf-barrierefrei.de/"));
    }

    private List<String> hrefs(Component component) {
        return descendants(component)
                .filter(Anchor.class::isInstance)
                .map(Anchor.class::cast)
                .map(Anchor::getHref)
                .toList();
    }

    private Stream<Component> descendants(Component component) {
        return Stream.concat(Stream.of(component),
                component.getChildren().flatMap(this::descendants));
    }
}
