package com.kiefer.arzttermin.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "practice_doctor")
public class PracticeDoctor {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "practice_id", nullable = false)
    private Practice practice;

    @Column(name = "display_name", nullable = false, length = 160)
    private String displayName;

    @Column(name = "active", nullable = false)
    private boolean active;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    protected PracticeDoctor() {
    }

    public PracticeDoctor(Practice practice, String displayName) {
        this.practice = Objects.requireNonNull(practice, "practice");
        this.displayName = requireText(displayName);
        this.active = true;
    }

    public UUID getId() { return id; }
    public Practice getPractice() { return practice; }
    public String getDisplayName() { return displayName; }
    public boolean isActive() { return active; }
    public long getVersion() { return version; }

    public void rename(String displayName) { this.displayName = requireText(displayName); }
    public void deactivate() { active = false; }

    private static String requireText(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("displayName must not be blank");
        }
        String normalized = value.trim();
        if (normalized.length() > 160) {
            throw new IllegalArgumentException("displayName must not exceed 160 characters");
        }
        return normalized;
    }

    @Override
    public boolean equals(Object other) {
        return this == other || other instanceof PracticeDoctor that
                && id != null && Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() { return getClass().hashCode(); }
}
