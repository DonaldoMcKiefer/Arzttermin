package com.kiefer.arzttermin.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.stream.Stream;

/**
 * Externally supplied operator details for the public legal pages.
 *
 * <p>No legally relevant identity is hard-coded in the application. Empty
 * values deliberately keep the legal pages in a visibly incomplete draft
 * state until the deployment supplies the real operator data.</p>
 */
@Component
@ConfigurationProperties(prefix = "terminradar.legal")
public class LegalNoticeProperties {

    public enum OperatorType {
        NOT_CONFIGURED,
        NATURAL_PERSON,
        LEGAL_ENTITY
    }

    public enum DisputeResolutionStatus {
        NOT_CONFIGURED,
        PARTICIPATES,
        DOES_NOT_PARTICIPATE
    }

    private OperatorType operatorType = OperatorType.NOT_CONFIGURED;
    private String operatorName = "";
    private String legalForm = "";
    private String representedBy = "";
    private String street = "";
    private String postalCode = "";
    private String city = "";
    private String country = "";
    private String email = "";
    private String phone = "";
    private String registerCourt = "";
    private String registerNumber = "";
    private String vatId = "";
    private String economicId = "";
    private String supervisoryAuthority = "";
    private String privacyContact = "";
    private String accessibilityContact = "";
    private String hostingProvider = "";
    private DisputeResolutionStatus disputeResolutionStatus = DisputeResolutionStatus.NOT_CONFIGURED;
    private String disputeResolutionBody = "";

    public boolean isBasicImprintComplete() {
        boolean commonDetailsComplete = operatorType != null
                && operatorType != OperatorType.NOT_CONFIGURED
                && Stream.of(operatorName, street, postalCode, city, country, email, phone)
                .allMatch(LegalNoticeProperties::hasText);
        if (!commonDetailsComplete) {
            return false;
        }
        return operatorType != OperatorType.LEGAL_ENTITY
                || hasText(legalForm) && hasText(representedBy);
    }

    public boolean isPrivacyNoticeComplete() {
        return isBasicImprintComplete() && hasText(privacyContact) && hasText(hostingProvider);
    }

    public boolean isAccessibilityNoticeComplete() {
        return isBasicImprintComplete() && hasText(accessibilityContact);
    }

    public boolean isDisputeResolutionConfigured() {
        return disputeResolutionStatus != null
                && disputeResolutionStatus != DisputeResolutionStatus.NOT_CONFIGURED
                && (disputeResolutionStatus != DisputeResolutionStatus.PARTICIPATES
                    || hasText(disputeResolutionBody));
    }

    public OperatorType getOperatorType() {
        return operatorType;
    }

    public void setOperatorType(OperatorType operatorType) {
        this.operatorType = operatorType == null ? OperatorType.NOT_CONFIGURED : operatorType;
    }

    public String getOperatorName() {
        return operatorName;
    }

    public void setOperatorName(String operatorName) {
        this.operatorName = normalized(operatorName);
    }

    public String getLegalForm() {
        return legalForm;
    }

    public void setLegalForm(String legalForm) {
        this.legalForm = normalized(legalForm);
    }

    public String getRepresentedBy() {
        return representedBy;
    }

    public void setRepresentedBy(String representedBy) {
        this.representedBy = normalized(representedBy);
    }

    public String getStreet() {
        return street;
    }

    public void setStreet(String street) {
        this.street = normalized(street);
    }

    public String getPostalCode() {
        return postalCode;
    }

    public void setPostalCode(String postalCode) {
        this.postalCode = normalized(postalCode);
    }

    public String getCity() {
        return city;
    }

    public void setCity(String city) {
        this.city = normalized(city);
    }

    public String getCountry() {
        return country;
    }

    public void setCountry(String country) {
        this.country = normalized(country);
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = normalized(email);
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = normalized(phone);
    }

    public String getRegisterCourt() {
        return registerCourt;
    }

    public void setRegisterCourt(String registerCourt) {
        this.registerCourt = normalized(registerCourt);
    }

    public String getRegisterNumber() {
        return registerNumber;
    }

    public void setRegisterNumber(String registerNumber) {
        this.registerNumber = normalized(registerNumber);
    }

    public String getVatId() {
        return vatId;
    }

    public void setVatId(String vatId) {
        this.vatId = normalized(vatId);
    }

    public String getEconomicId() {
        return economicId;
    }

    public void setEconomicId(String economicId) {
        this.economicId = normalized(economicId);
    }

    public String getSupervisoryAuthority() {
        return supervisoryAuthority;
    }

    public void setSupervisoryAuthority(String supervisoryAuthority) {
        this.supervisoryAuthority = normalized(supervisoryAuthority);
    }

    public String getPrivacyContact() {
        return privacyContact;
    }

    public void setPrivacyContact(String privacyContact) {
        this.privacyContact = normalized(privacyContact);
    }

    public String getAccessibilityContact() {
        return accessibilityContact;
    }

    public void setAccessibilityContact(String accessibilityContact) {
        this.accessibilityContact = normalized(accessibilityContact);
    }

    public String getHostingProvider() {
        return hostingProvider;
    }

    public void setHostingProvider(String hostingProvider) {
        this.hostingProvider = normalized(hostingProvider);
    }

    public DisputeResolutionStatus getDisputeResolutionStatus() {
        return disputeResolutionStatus;
    }

    public void setDisputeResolutionStatus(DisputeResolutionStatus disputeResolutionStatus) {
        this.disputeResolutionStatus = disputeResolutionStatus == null
                ? DisputeResolutionStatus.NOT_CONFIGURED
                : disputeResolutionStatus;
    }

    public String getDisputeResolutionBody() {
        return disputeResolutionBody;
    }

    public void setDisputeResolutionBody(String disputeResolutionBody) {
        this.disputeResolutionBody = normalized(disputeResolutionBody);
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private static String normalized(String value) {
        return value == null ? "" : value.trim();
    }
}
