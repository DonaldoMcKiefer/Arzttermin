package com.kiefer.arzttermin.ui;

import com.vaadin.flow.dom.Element;
import com.vaadin.flow.router.Route;
import jakarta.annotation.security.RolesAllowed;
import org.junit.jupiter.api.Test;

import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

class PracticeTrainingViewTest {

    @Test
    void trainingRequiresThePracticeRole() {
        Route route = PracticeTrainingView.class.getAnnotation(Route.class);
        assertThat(route.value()).isEqualTo("practice/schulung");
        assertThat(route.layout()).isEqualTo(MainLayout.class);
        assertThat(PracticeTrainingView.class.getAnnotation(RolesAllowed.class).value())
                .containsExactly("PRACTICE");
    }

    @Test
    void csvLessonIncludesOptionalPlaybackCaptionsAndAnExercise() {
        PracticeTrainingView view = new PracticeTrainingView();
        Element video = elements(view.getElement(), "video").findFirst().orElseThrow();
        assertThat(video.hasAttribute("controls")).isTrue();
        assertThat(video.hasAttribute("autoplay")).isFalse();
        assertThat(elements(video, "source").findFirst().orElseThrow().getAttribute("src"))
                .endsWith("/csv-import/video.mp4");
        Element captions = elements(video, "track").findFirst().orElseThrow();
        assertThat(captions.getAttribute("kind")).isEqualTo("captions");
        assertThat(captions.getAttribute("srclang")).isEqualTo("de");
        assertThat(captions.getAttribute("src")).endsWith("/csv-import/untertitel-de.vtt");
        assertThat(captions.hasAttribute("default")).isTrue();

        assertThat(elements(view.getElement(), "a").map(link -> link.getAttribute("href"))).containsExactly(
                "practice/schulung/medien/csv-import/uebung.csv", PracticeSlotCsvImportView.ROUTE);
        assertThat(view.getElement().getTextRecursively())
                .contains("beenden Sie die Übung nach der Vorschau.");
    }

    private Stream<Element> elements(Element root, String tag) {
        if (root.isTextNode()) {
            return Stream.empty();
        }
        return Stream.concat(
                root.getTag().equals(tag) ? Stream.of(root) : Stream.empty(),
                root.getChildren().flatMap(child -> elements(child, tag)));
    }
}
