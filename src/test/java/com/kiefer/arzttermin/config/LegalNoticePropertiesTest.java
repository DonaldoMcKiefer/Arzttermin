package com.kiefer.arzttermin.config;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class LegalNoticePropertiesTest {

    @Test
    void blankDeploymentDefaultsKeepEveryLegalPageInDraftState() {
        LegalNoticeProperties properties = new LegalNoticeProperties();

        assertThat(properties.isBasicImprintComplete()).isFalse();
        assertThat(properties.isPrivacyNoticeComplete()).isFalse();
        assertThat(properties.isAccessibilityNoticeComplete()).isFalse();
        assertThat(properties.isDisputeResolutionConfigured()).isFalse();
    }

    @Test
    void realDeploymentDetailsCanMarkTheNoticesAsConfigured() {
        LegalNoticeProperties properties = completeProperties();
        properties.setDisputeResolutionStatus(
                LegalNoticeProperties.DisputeResolutionStatus.PARTICIPATES);
        properties.setDisputeResolutionBody("Verbraucherschlichtungsstelle Beispiel");

        assertThat(properties.isBasicImprintComplete()).isTrue();
        assertThat(properties.isPrivacyNoticeComplete()).isTrue();
        assertThat(properties.isAccessibilityNoticeComplete()).isTrue();
        assertThat(properties.isDisputeResolutionConfigured()).isTrue();
    }

    @Test
    void participatingRequiresTheNamedDisputeResolutionBody() {
        LegalNoticeProperties properties = completeProperties();
        properties.setDisputeResolutionStatus(
                LegalNoticeProperties.DisputeResolutionStatus.PARTICIPATES);

        assertThat(properties.isDisputeResolutionConfigured()).isFalse();

        properties.setDisputeResolutionStatus(
                LegalNoticeProperties.DisputeResolutionStatus.DOES_NOT_PARTICIPATE);
        assertThat(properties.isDisputeResolutionConfigured()).isTrue();
    }

    @Test
    void operatorTypeIsRequiredAndLegalEntitiesNeedFormAndRepresentation() {
        LegalNoticeProperties properties = completeProperties();
        properties.setOperatorType(LegalNoticeProperties.OperatorType.NOT_CONFIGURED);
        assertThat(properties.isBasicImprintComplete()).isFalse();

        properties.setOperatorType(LegalNoticeProperties.OperatorType.LEGAL_ENTITY);
        assertThat(properties.isBasicImprintComplete()).isFalse();

        properties.setLegalForm("GmbH");
        assertThat(properties.isBasicImprintComplete()).isFalse();

        properties.setRepresentedBy("Erika Beispiel");
        assertThat(properties.isBasicImprintComplete()).isTrue();
    }

    @Test
    void storesTheOptionalEconomicIdentificationNumber() {
        LegalNoticeProperties properties = new LegalNoticeProperties();
        properties.setEconomicId("  DE123456789  ");

        assertThat(properties.getEconomicId()).isEqualTo("DE123456789");
    }

    private LegalNoticeProperties completeProperties() {
        LegalNoticeProperties properties = new LegalNoticeProperties();
        properties.setOperatorType(LegalNoticeProperties.OperatorType.NATURAL_PERSON);
        properties.setOperatorName("  Beispiel Betreiber  ");
        properties.setStreet("Musterstraße 1");
        properties.setPostalCode("10115");
        properties.setCity("Berlin");
        properties.setCountry("Deutschland");
        properties.setEmail("kontakt@example.invalid");
        properties.setPhone("+49 30 123456");
        properties.setPrivacyContact("datenschutz@example.invalid");
        properties.setAccessibilityContact("barrierefrei@example.invalid");
        properties.setHostingProvider("Beispiel Hosting, EU");
        assertThat(properties.getOperatorName()).isEqualTo("Beispiel Betreiber");
        return properties;
    }
}
