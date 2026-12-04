package com.kiefer.arzttermin.ui;

import com.kiefer.arzttermin.ui.i18n.I18n;
import com.vaadin.flow.component.Composite;
import com.vaadin.flow.component.dependency.CssImport;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.ListItem;
import com.vaadin.flow.component.html.OrderedList;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Section;
import com.vaadin.flow.dom.Element;
import com.vaadin.flow.router.HasDynamicTitle;
import com.vaadin.flow.router.Route;
import jakarta.annotation.security.RolesAllowed;

@Route(value = PracticeTrainingView.ROUTE, layout = MainLayout.class)
@RolesAllowed("PRACTICE")
@CssImport("./themes/terminfinder/views/workspaces.css")
@CssImport("./themes/terminfinder/views/practice-training.css")
public class PracticeTrainingView extends Composite<Div> implements HasDynamicTitle {

    public static final String ROUTE = "practice/schulung";
    private static final String CSV_ASSETS = ROUTE + "/medien/csv-import/";

    public PracticeTrainingView() {
        Div page = getContent();
        page.addClassNames("content-page", "workspace-page", "practice-training-page");

        Paragraph intro = new Paragraph(I18n.t("training.intro"));
        intro.addClassName("page-lead");
        Div heading = new Div(new H1(I18n.t("training.title")), intro);
        heading.addClassName("practice-training-heading");
        page.add(heading, csvImportLesson());
    }

    @Override
    public String getPageTitle() {
        return I18n.t("training.title") + " | " + BrandLogo.NAME;
    }

    private Section csvImportLesson() {
        H2 title = new H2(I18n.t("training.csv.title"));
        title.setId("training-csv-title");
        Section lesson = new Section();
        lesson.addClassNames("workspace-card", "practice-training-lesson");
        lesson.getElement().setAttribute("aria-labelledby", "training-csv-title");
        lesson.add(title, new Paragraph(I18n.t("training.csv.summary")), csvVideo(),
                instructions(), exercise());
        return lesson;
    }

    private Div csvVideo() {
        Element video = new Element("video");
        video.setAttribute("controls", "");
        video.setAttribute("playsinline", "");
        video.setAttribute("preload", "metadata");
        video.setAttribute("poster", CSV_ASSETS + "poster.jpg");
        video.setAttribute("aria-labelledby", "training-csv-title");
        video.setAttribute("aria-describedby", "training-csv-video-language");

        Element source = new Element("source");
        source.setAttribute("src", CSV_ASSETS + "video.mp4");
        source.setAttribute("type", "video/mp4");
        Element captions = new Element("track");
        captions.setAttribute("kind", "captions");
        captions.setAttribute("src", CSV_ASSETS + "untertitel-de.vtt");
        captions.setAttribute("srclang", "de");
        captions.setAttribute("label", I18n.t("training.csv.captions"));
        captions.setAttribute("default", "");
        video.appendChild(source, captions, Element.createText(I18n.t("training.csv.video_fallback")));

        Paragraph language = new Paragraph(I18n.t("training.csv.video_language"));
        language.setId("training-csv-video-language");
        language.addClassName("practice-training-video-note");
        Div media = new Div();
        media.addClassName("practice-training-media");
        media.getElement().appendChild(video);
        media.add(language);
        return media;
    }

    private Div instructions() {
        OrderedList steps = new OrderedList(
                new ListItem(I18n.t("training.csv.step.prepare")),
                new ListItem(I18n.t("training.csv.step.upload")),
                new ListItem(I18n.t("training.csv.step.review")),
                new ListItem(I18n.t("training.csv.step.release")));
        Div copy = new Div(new H3(I18n.t("training.csv.steps")), steps);
        copy.addClassName("practice-training-steps");
        return copy;
    }

    private Div exercise() {
        Anchor download = new Anchor(CSV_ASSETS + "uebung.csv", I18n.t("training.csv.download"));
        download.getElement().setAttribute("download", "");
        Anchor openImport = new Anchor(PracticeSlotCsvImportView.ROUTE, I18n.t("training.csv.open"));
        Div actions = new Div(download, openImport);
        actions.addClassName("practice-training-actions");
        Div exercise = new Div(new H3(I18n.t("training.csv.exercise.title")),
                new Paragraph(I18n.t("training.csv.exercise.body")), actions);
        exercise.addClassName("practice-training-exercise");
        return exercise;
    }
}
