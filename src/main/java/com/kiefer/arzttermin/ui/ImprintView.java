package com.kiefer.arzttermin.ui;

import com.kiefer.arzttermin.config.LegalNoticeProperties;
import com.kiefer.arzttermin.ui.component.LegalPage;
import com.kiefer.arzttermin.ui.i18n.I18n;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.router.HasDynamicTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.server.auth.AnonymousAllowed;

@Route("impressum")
@AnonymousAllowed
public class ImprintView extends LegalPage implements HasDynamicTitle {

    public ImprintView(LegalNoticeProperties legal) {
        super("legal.imprint.eyebrow", "legal.imprint.heading", "legal.imprint.intro");

        if (!legal.isBasicImprintComplete() || !legal.isDisputeResolutionConfigured()) {
            addSection("legal.status.heading", warning("legal.imprint.incomplete"));
        }

        addSection("legal.imprint.provider.heading",
                field("legal.field.operator_type", operatorTypeLabel(legal.getOperatorType())),
                field("legal.field.operator_name", legal.getOperatorName()),
                optionalField("legal.field.legal_form", legal.getLegalForm()),
                optionalField("legal.field.represented_by", legal.getRepresentedBy()),
                field("legal.field.street", legal.getStreet()),
                field("legal.field.postal_code", legal.getPostalCode()),
                field("legal.field.city", legal.getCity()),
                field("legal.field.country", legal.getCountry()));

        addSection("legal.imprint.contact.heading",
                emailField("legal.field.email", legal.getEmail()),
                phoneField("legal.field.phone", legal.getPhone()));

        addSection("legal.imprint.register.heading",
                optionalField("legal.field.register_court", legal.getRegisterCourt()),
                optionalField("legal.field.register_number", legal.getRegisterNumber()),
                optionalField("legal.field.vat_id", legal.getVatId()),
                optionalField("legal.field.economic_id", legal.getEconomicId()),
                optionalField("legal.field.supervisory_authority", legal.getSupervisoryAuthority()),
                paragraph("legal.imprint.conditional_note"));

        addSection("legal.imprint.dispute.heading", disputeResolution(legal));

        Div source = new Div(paragraph("legal.imprint.source.copy"),
                externalLink("https://www.gesetze-im-internet.de/ddg/__5.html",
                        "legal.imprint.source.link"));
        source.addClassName("legal-source");
        addSection("legal.sources.heading", source);
    }

    @Override
    public String getPageTitle() {
        return I18n.t("legal.imprint.title");
    }

    private Component disputeResolution(LegalNoticeProperties legal) {
        LegalNoticeProperties.DisputeResolutionStatus status = legal.getDisputeResolutionStatus();
        if (status == LegalNoticeProperties.DisputeResolutionStatus.PARTICIPATES) {
            String body = hasText(legal.getDisputeResolutionBody())
                    ? legal.getDisputeResolutionBody()
                    : I18n.t("legal.value.not_configured");
            return new Paragraph(I18n.t("legal.imprint.dispute.participates", body));
        }
        if (status == LegalNoticeProperties.DisputeResolutionStatus.DOES_NOT_PARTICIPATE) {
            return paragraph("legal.imprint.dispute.does_not_participate");
        }
        return new Div(warning("legal.imprint.dispute.not_configured"),
                paragraph("legal.imprint.dispute.explanation"));
    }

    private String operatorTypeLabel(LegalNoticeProperties.OperatorType operatorType) {
        if (operatorType == null) {
            return I18n.t("legal.value.not_configured");
        }
        return switch (operatorType) {
            case NOT_CONFIGURED -> I18n.t("legal.value.not_configured");
            case NATURAL_PERSON -> I18n.t("legal.operator_type.natural_person");
            case LEGAL_ENTITY -> I18n.t("legal.operator_type.legal_entity");
        };
    }
}
