package com.kiefer.arzttermin.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** Persisted login identity for self-created portal accounts. */
@Entity
@Table(name = "portal_user_account")
public class PortalUserAccount {

    public static final String PATIENT_ROLE = "PATIENT";
    public static final String PRACTICE_ROLE = "PRACTICE";

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "username", nullable = false, unique = true, length = 100)
    private String username;

    @Column(name = "password_hash", nullable = false, length = 100)
    private String passwordHash;

    @Column(name = "role", nullable = false, length = 20)
    private String role;

    @Column(name = "enabled", nullable = false)
    private boolean enabled;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "patient_profile_id", unique = true)
    private PatientProfile patientProfile;

    @Column(name = "privacy_accepted_at")
    private Instant privacyAcceptedAt;

    @Column(name = "privacy_version", length = 40)
    private String privacyVersion;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "login_version", nullable = false)
    private long loginVersion;

    protected PortalUserAccount() {
    }

    public PortalUserAccount(
            String username,
            String passwordHash,
            PatientProfile patientProfile,
            Instant privacyAcceptedAt,
            String privacyVersion,
            Instant createdAt) {
        this.username = requireText(username, "username");
        this.passwordHash = requireText(passwordHash, "passwordHash");
        this.role = PATIENT_ROLE;
        this.enabled = true;
        this.patientProfile = Objects.requireNonNull(patientProfile, "patientProfile");
        this.privacyAcceptedAt = Objects.requireNonNull(privacyAcceptedAt, "privacyAcceptedAt");
        this.privacyVersion = requireText(privacyVersion, "privacyVersion");
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
    }

    public static PortalUserAccount invitedPracticeUser(String email, String unusablePasswordHash, Instant now) {
        PortalUserAccount account = new PortalUserAccount();
        account.username = requireText(email, "email");
        account.passwordHash = requireText(unusablePasswordHash, "unusablePasswordHash");
        account.role = PRACTICE_ROLE;
        account.createdAt = Objects.requireNonNull(now, "now");
        return account;
    }

    void activatePracticeUser(String encodedPassword, String privacyNoticeVersion, Instant now) {
        replacePracticePassword(encodedPassword);
        this.privacyVersion = requireText(privacyNoticeVersion, "privacyNoticeVersion");
        this.privacyAcceptedAt = Objects.requireNonNull(now, "now");
        this.enabled = true;
    }

    void disablePracticeUser() {
        requirePracticeRole();
        this.enabled = false;
        this.loginVersion++;
    }

    public void replacePracticePassword(String encodedPassword) {
        requirePracticeRole();
        this.passwordHash = requireText(encodedPassword, "encodedPassword");
        this.loginVersion++;
    }

    private void requirePracticeRole() {
        if (!PRACTICE_ROLE.equals(role)) {
            throw new IllegalStateException("Practice account required");
        }
    }

    public UUID getId() {
        return id;
    }

    public String getUsername() {
        return username;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public String getRole() {
        return role;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public long getLoginVersion() {
        return loginVersion;
    }

    public PatientProfile getPatientProfile() {
        return patientProfile;
    }

    public Instant getPrivacyAcceptedAt() {
        return privacyAcceptedAt;
    }

    public String getPrivacyVersion() {
        return privacyVersion;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    private static String requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
        return value.trim();
    }

    @Override
    public boolean equals(Object other) {
        return this == other || other instanceof PortalUserAccount that
                && id != null && Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}
