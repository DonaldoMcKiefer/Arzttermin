package com.kiefer.arzttermin.ui;

import com.kiefer.arzttermin.config.LegalNoticeProperties;
import com.kiefer.arzttermin.ui.component.LegalPage;
import com.kiefer.arzttermin.ui.i18n.I18n;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.router.HasDynamicTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.server.auth.AnonymousAllowed;

@Route("barrierefreiheit")
@AnonymousAllowed
public class AccessibilityView extends LegalPage implements HasDynamicTitle {

    public AccessibilityView(LegalNoticeProperties legal) {
        super("legal.accessibility.eyebrow", "legal.accessibility.heading",
                "legal.accessibility.intro");

        if (!legal.isAccessibilityNoticeComplete()) {
            addSection("legal.status.heading", warning("legal.accessibility.incomplete"));
        }

        addSection("legal.accessibility.scope.heading",
                paragraph("legal.accessibility.scope.copy"),
                paragraph("legal.accessibility.scope.applicability"));

        addSection("legal.accessibility.service.heading",
                paragraph("legal.accessibility.service.copy"),
                numberedList(
                        "legal.accessibility.service.step_search",
                        "legal.accessibility.service.step_match",
                        "legal.accessibility.service.step_offer",
                        "legal.accessibility.service.step_booking",
                        "legal.accessibility.service.step_fee"));

        addSection("legal.accessibility.requirements.heading",
                paragraph("legal.accessibility.requirements.copy"),
                bulletList(
                        "legal.accessibility.requirements.perceivable",
                        "legal.accessibility.requirements.operable",
                        "legal.accessibility.requirements.understandable",
                        "legal.accessibility.requirements.robust"));

        addSection("legal.accessibility.features.heading",
                bulletList(
                        "legal.accessibility.features.semantic",
                        "legal.accessibility.features.keyboard",
                        "legal.accessibility.features.focus",
                        "legal.accessibility.features.labels",
                        "legal.accessibility.features.reflow",
                        "legal.accessibility.features.language",
                        "legal.accessibility.features.status"));

        addSection("legal.accessibility.assessment.heading",
                warning("legal.accessibility.audit_warning"),
                paragraph("legal.accessibility.assessment.copy"),
                bulletList(
                        "legal.accessibility.limitations.audit",
                        "legal.accessibility.limitations.assistive_tech",
                        "legal.accessibility.limitations.easy_language",
                        "legal.accessibility.limitations.documents"));

        addSection("legal.accessibility.feedback.heading",
                paragraph("legal.accessibility.feedback.copy"),
                contactField("legal.field.accessibility_contact", legal.getAccessibilityContact()),
                paragraph("legal.accessibility.feedback.response"));

        Div authorityLinks = new Div(
                externalLink("https://www.mlbf-barrierefrei.de/",
                        "legal.accessibility.authority.website"),
                externalLink("https://www.mlbf-barrierefrei.de/Informationen-f%C3%BCr-Verbraucherinnen-und-Verbraucher/",
                        "legal.accessibility.authority.complaint"));
        authorityLinks.addClassName("legal-authority-links");
        addSection("legal.accessibility.authority.heading",
                paragraph("legal.accessibility.authority.copy"),
                field("legal.field.authority", I18n.t("legal.accessibility.authority.name")),
                field("legal.field.address", I18n.t("legal.accessibility.authority.address")),
                emailField("legal.field.email", I18n.t("legal.accessibility.authority.email")),
                phoneField("legal.field.phone", I18n.t("legal.accessibility.authority.phone")),
                authorityLinks);

        Div source = new Div(paragraph("legal.accessibility.source.copy"),
                externalLink("https://www.gesetze-im-internet.de/bfsg/anlage_3.html",
                        "legal.accessibility.source.link"));
        source.addClassName("legal-source");
        addSection("legal.sources.heading", source);
    }

    @Override
    public String getPageTitle() {
        return I18n.t("legal.accessibility.title");
    }
}
