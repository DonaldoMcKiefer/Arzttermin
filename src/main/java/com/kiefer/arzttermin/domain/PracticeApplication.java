package com.kiefer.arzttermin.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "practice_application")
public class PracticeApplication {

    public enum Status { EMAIL_UNCONFIRMED, PENDING_REVIEW, APPROVED, REJECTED }

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "practice_name", nullable = false, length = 180)
    private String practiceName;
    @Column(nullable = false, length = 180)
    private String street;
    @Column(name = "postal_code", nullable = false, length = 5)
    private String postalCode;
    @Column(nullable = false, length = 120)
    private String city;
    @Column(name = "practice_phone", nullable = false, length = 40)
    private String practicePhone;
    @Column(name = "applicant_name", nullable = false, length = 160)
    private String applicantName;
    @Column(name = "applicant_role", nullable = false, length = 80)
    private String applicantRole;
    @Column(nullable = false, length = 100)
    private String email;
    @Column(name = "practice_fingerprint", nullable = false, length = 64)
    private String practiceFingerprint;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private Status status;
    @Column(name = "submitted_at", nullable = false)
    private Instant submittedAt;
    @Column(name = "privacy_version", nullable = false, length = 40)
    private String privacyVersion;
    @Column(name = "confirmation_hash", unique = true, length = 64)
    private String confirmationHash;
    @Column(name = "confirmation_expires_at")
    private Instant confirmationExpiresAt;
    @Column(name = "confirmation_sent_at")
    private Instant confirmationSentAt;
    @Column(name = "email_confirmed_at")
    private Instant emailConfirmedAt;
    @Column(name = "reviewed_at")
    private Instant reviewedAt;
    @Column(name = "reviewed_by", length = 100)
    private String reviewedBy;
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "practice_id", unique = true)
    private Practice practice;

    protected PracticeApplication() {
    }

    public PracticeApplication(String practiceName, String street, String postalCode, String city,
                               String practicePhone, String applicantName, String applicantRole, String email,
                               String practiceFingerprint, String privacyVersion, Instant submittedAt) {
        this.practiceName = practiceName;
        this.street = street;
        this.postalCode = postalCode;
        this.city = city;
        this.practicePhone = practicePhone;
        this.applicantName = applicantName;
        this.applicantRole = applicantRole;
        this.email = email;
        this.practiceFingerprint = practiceFingerprint;
        this.privacyVersion = privacyVersion;
        this.submittedAt = submittedAt;
        this.status = Status.EMAIL_UNCONFIRMED;
    }

    public void sendConfirmation(String tokenHash, Instant expiresAt, Instant now) {
        this.confirmationHash = tokenHash;
        this.confirmationExpiresAt = expiresAt;
        this.confirmationSentAt = now;
    }

    public boolean isConfirmationValidAt(Instant now) {
        return status == Status.EMAIL_UNCONFIRMED && confirmationHash != null && confirmationExpiresAt.isAfter(now);
    }

    public void confirm(Instant now) {
        this.emailConfirmedAt = now;
        this.confirmationHash = null;
        this.confirmationExpiresAt = null;
        this.status = Status.PENDING_REVIEW;
    }

    public void approve(Practice practice, String reviewer, Instant now) {
        this.practice = practice;
        review(Status.APPROVED, reviewer, now);
    }

    public void reject(String reviewer, Instant now) {
        review(Status.REJECTED, reviewer, now);
    }

    private void review(Status decision, String reviewer, Instant now) {
        if (status != Status.PENDING_REVIEW) {
            throw new IllegalStateException("Application has no pending review");
        }
        this.status = decision;
        this.reviewedAt = now;
        this.reviewedBy = reviewer;
    }

    public UUID getId() { return id; }
    public String getPracticeName() { return practiceName; }
    public String getStreet() { return street; }
    public String getPostalCode() { return postalCode; }
    public String getCity() { return city; }
    public String getPracticePhone() { return practicePhone; }
    public String getApplicantName() { return applicantName; }
    public String getApplicantRole() { return applicantRole; }
    public String getEmail() { return email; }
    public String getPracticeFingerprint() { return practiceFingerprint; }
    public Status getStatus() { return status; }
    public Instant getSubmittedAt() { return submittedAt; }
    public Instant getConfirmationSentAt() { return confirmationSentAt; }
    public Practice getPractice() { return practice; }
}
