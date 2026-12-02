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

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "patient_profile_id", nullable = false, unique = true)
    private PatientProfile patientProfile;

    @Column(name = "privacy_accepted_at", nullable = false, updatable = false)
    private Instant privacyAcceptedAt;

    @Column(name = "privacy_version", nullable = false, length = 40, updatable = false)
    private String privacyVersion;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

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
