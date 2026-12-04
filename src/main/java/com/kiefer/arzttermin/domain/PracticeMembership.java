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
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "practice_membership")
public class PracticeMembership {

    public enum Role { ADMIN, EMPLOYEE }

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "practice_id", nullable = false)
    private Practice practice;
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "account_id", nullable = false, unique = true)
    private PortalUserAccount account;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private Role role;
    @Column(nullable = false, length = 160)
    private String name;
    @Column(name = "invited_at", nullable = false)
    private Instant invitedAt;
    @Column(name = "activated_at")
    private Instant activatedAt;
    @Column(name = "revoked_at")
    private Instant revokedAt;
    @Column(name = "invitation_hash", length = 64, unique = true)
    private String invitationHash;
    @Column(name = "invitation_expires_at")
    private Instant invitationExpiresAt;

    protected PracticeMembership() {
    }

    public PracticeMembership(Practice practice, PortalUserAccount account, Role role, String name) {
        this.practice = practice;
        this.account = account;
        this.role = role;
        this.name = name;
    }

    public void invite(String tokenHash, Instant expiresAt, Instant now) {
        if (account.isEnabled()) {
            throw new IllegalStateException("An active account cannot be invited");
        }
        this.revokedAt = null;
        this.activatedAt = null;
        this.invitedAt = now;
        this.invitationHash = tokenHash;
        this.invitationExpiresAt = expiresAt;
    }

    public boolean hasValidInvitation(Instant now) {
        return isActive() && !account.isEnabled() && invitationHash != null && invitationExpiresAt.isAfter(now);
    }

    public void accept(String name, String passwordHash, String privacyVersion, Instant now) {
        this.name = name;
        this.activatedAt = now;
        clearInvitation();
        this.account.activatePracticeUser(passwordHash, privacyVersion, now);
    }

    public void revoke(Instant now) {
        if (isAdministrator()) {
            throw new IllegalStateException("The practice administrator cannot be revoked here");
        }
        this.revokedAt = now;
        clearInvitation();
        this.account.disablePracticeUser();
    }

    private void clearInvitation() {
        this.invitationHash = null;
        this.invitationExpiresAt = null;
    }

    public UUID getId() { return id; }
    public Practice getPractice() { return practice; }
    public PortalUserAccount getAccount() { return account; }
    public String getName() { return name; }
    public Instant getInvitedAt() { return invitedAt; }
    public boolean isAdministrator() { return role == Role.ADMIN; }
    public boolean isActive() { return revokedAt == null; }
}
