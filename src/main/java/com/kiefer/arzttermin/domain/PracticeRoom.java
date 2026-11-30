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
@Table(name = "practice_room")
public class PracticeRoom {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "practice_id", nullable = false)
    private Practice practice;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "location_id", nullable = false)
    private PracticeLocation location;

    @Column(name = "name", nullable = false, length = 160)
    private String name;

    @Column(name = "active", nullable = false)
    private boolean active;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    protected PracticeRoom() {
    }

    public PracticeRoom(Practice practice, PracticeLocation location, String name) {
        this.practice = Objects.requireNonNull(practice, "practice");
        this.location = Objects.requireNonNull(location, "location");
        requireSamePractice(practice, location.getPractice());
        this.name = requireText(name);
        this.active = true;
    }

    public UUID getId() { return id; }
    public Practice getPractice() { return practice; }
    public PracticeLocation getLocation() { return location; }
    public String getName() { return name; }
    public boolean isActive() { return active; }
    public long getVersion() { return version; }

    public void rename(String name) { this.name = requireText(name); }
    public void deactivate() { active = false; }

    private static String requireText(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("name must not be blank");
        }
        String normalized = value.trim();
        if (normalized.length() > 160) {
            throw new IllegalArgumentException("name must not exceed 160 characters");
        }
        return normalized;
    }

    private static void requireSamePractice(Practice expected, Practice actual) {
        if (expected == actual) return;
        if (expected.getId() == null || actual.getId() == null
                || !expected.getId().equals(actual.getId())) {
            throw new IllegalArgumentException("room and location must belong to the same practice");
        }
    }

    @Override
    public boolean equals(Object other) {
        return this == other || other instanceof PracticeRoom that
                && id != null && Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() { return getClass().hashCode(); }
}
