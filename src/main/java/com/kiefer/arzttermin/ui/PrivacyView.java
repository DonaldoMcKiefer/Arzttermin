package com.kiefer.arzttermin.ui;

import com.kiefer.arzttermin.config.LegalNoticeProperties;
import com.kiefer.arzttermin.ui.component.LegalPage;
import com.kiefer.arzttermin.ui.i18n.I18n;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.router.HasDynamicTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.server.auth.AnonymousAllowed;

@Route("datenschutz")
@AnonymousAllowed
public class PrivacyView extends LegalPage implements HasDynamicTitle {

    public PrivacyView(LegalNoticeProperties legal) {
        super("legal.privacy.eyebrow", "legal.privacy.heading", "legal.privacy.intro");

        if (!legal.isPrivacyNoticeComplete()) {
            addSection("legal.status.heading", warning("legal.privacy.incomplete"));
        }

        addSection("legal.privacy.controller.heading",
                field("legal.field.operator_name", legal.getOperatorName()),
                field("legal.field.street", legal.getStreet()),
                field("legal.field.postal_code", legal.getPostalCode()),
                field("legal.field.city", legal.getCity()),
                field("legal.field.country", legal.getCountry()),
                emailField("legal.field.email", legal.getEmail()),
                phoneField("legal.field.phone", legal.getPhone()),
                contactField("legal.field.privacy_contact", legal.getPrivacyContact()));

        addSection("legal.privacy.processing.heading",
                paragraph("legal.privacy.processing.copy"),
                bulletList(
                        "legal.privacy.processing.account",
                        "legal.privacy.processing.search",
                        "legal.privacy.processing.transaction",
                        "legal.privacy.processing.practice",
                        "legal.privacy.processing.onboarding",
                        "legal.privacy.processing.session"));

        addSection("legal.privacy.purposes.heading",
                bulletList(
                        "legal.privacy.purposes.account",
                        "legal.privacy.purposes.matching",
                        "legal.privacy.purposes.booking",
                        "legal.privacy.purposes.personal",
                        "legal.privacy.purposes.security"));

        addSection("legal.privacy.bases.heading",
                paragraph("legal.privacy.bases.contract"),
                paragraph("legal.privacy.bases.security"),
                warning("legal.privacy.bases.health_warning"));

        addSection("legal.privacy.recipients.heading",
                paragraph("legal.privacy.recipients.copy"),
                bulletList(
                        "legal.privacy.recipients.practices",
                        "legal.privacy.recipients.staff",
                        "legal.privacy.recipients.practice_admin",
                        "legal.privacy.recipients.mail",
                        "legal.privacy.recipients.payment",
                        "legal.privacy.recipients.pvs"),
                field("legal.field.hosting_provider", legal.getHostingProvider()),
                paragraph("legal.privacy.recipients.transfer"));

        addSection("legal.privacy.cookies.heading",
                paragraph("legal.privacy.cookies.copy"),
                bulletList(
                        "legal.privacy.cookies.session",
                        "legal.privacy.cookies.csrf",
                        "legal.privacy.cookies.language"),
                paragraph("legal.privacy.cookies.no_tracking"));

        addSection("legal.privacy.retention.heading",
                paragraph("legal.privacy.retention.copy"),
                warning("legal.privacy.retention.warning"));

        addSection("legal.privacy.automation.heading",
                paragraph("legal.privacy.automation.copy"));

        addSection("legal.privacy.rights.heading",
                paragraph("legal.privacy.rights.copy"),
                bulletList(
                        "legal.privacy.rights.access",
                        "legal.privacy.rights.rectification",
                        "legal.privacy.rights.erasure",
                        "legal.privacy.rights.restriction",
                        "legal.privacy.rights.portability",
                        "legal.privacy.rights.objection",
                        "legal.privacy.rights.complaint"),
                contactField("legal.field.privacy_contact", legal.getPrivacyContact()));

        Div source = new Div(paragraph("legal.privacy.source.copy"),
                externalLink("https://eur-lex.europa.eu/eli/reg/2016/679/art_13/oj?locale=de",
                        "legal.privacy.source.link"));
        source.addClassName("legal-source");
        addSection("legal.sources.heading", source);
    }

    @Override
    public String getPageTitle() {
        return I18n.t("legal.privacy.title");
    }
}
