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
@Table(name = "practice_location")
public class PracticeLocation {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "practice_id", nullable = false)
    private Practice practice;

    @Column(name = "name", nullable = false, length = 160)
    private String name;

    @Column(name = "street", nullable = false, length = 180)
    private String street;

    @Column(name = "postal_code", nullable = false, length = 10)
    private String postalCode;

    @Column(name = "city", nullable = false, length = 120)
    private String city;

    @Column(name = "latitude", nullable = false)
    private double latitude;

    @Column(name = "longitude", nullable = false)
    private double longitude;

    @Column(name = "primary_location", nullable = false)
    private boolean primaryLocation;

    @Column(name = "active", nullable = false)
    private boolean active;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    protected PracticeLocation() {
    }

    public PracticeLocation(
            Practice practice,
            String name,
            String street,
            String postalCode,
            String city,
            double latitude,
            double longitude,
            boolean primaryLocation) {
        this.practice = Objects.requireNonNull(practice, "practice");
        this.name = requireText(name, "name", 160);
        this.street = requireText(street, "street", 180);
        this.postalCode = requireText(postalCode, "postalCode", 10);
        this.city = requireText(city, "city", 120);
        this.latitude = requireLatitude(latitude);
        this.longitude = requireLongitude(longitude);
        this.primaryLocation = primaryLocation;
        this.active = true;
    }

    public UUID getId() { return id; }
    public Practice getPractice() { return practice; }
    public String getName() { return name; }
    public String getStreet() { return street; }
    public String getPostalCode() { return postalCode; }
    public String getCity() { return city; }
    public double getLatitude() { return latitude; }
    public double getLongitude() { return longitude; }
    public boolean isPrimaryLocation() { return primaryLocation; }
    public boolean isActive() { return active; }
    public long getVersion() { return version; }

    public String getFullAddress() {
        return street + ", " + postalCode + " " + city;
    }

    public void update(
            String name,
            String street,
            String postalCode,
            String city,
            double latitude,
            double longitude) {
        this.name = requireText(name, "name", 160);
        this.street = requireText(street, "street", 180);
        this.postalCode = requireText(postalCode, "postalCode", 10);
        this.city = requireText(city, "city", 120);
        this.latitude = requireLatitude(latitude);
        this.longitude = requireLongitude(longitude);
    }

    public void deactivate() {
        if (primaryLocation) {
            throw new IllegalStateException("The primary practice location cannot be deactivated");
        }
        active = false;
    }

    private static double requireLatitude(double value) {
        if (!Double.isFinite(value) || value < -90 || value > 90) {
            throw new IllegalArgumentException("latitude must be between -90 and 90");
        }
        return value;
    }

    private static double requireLongitude(double value) {
        if (!Double.isFinite(value) || value < -180 || value > 180) {
            throw new IllegalArgumentException("longitude must be between -180 and 180");
        }
        return value;
    }

    private static String requireText(String value, String field, int maximumLength) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
        String normalized = value.trim();
        if (normalized.length() > maximumLength) {
            throw new IllegalArgumentException(field + " must not exceed " + maximumLength + " characters");
        }
        return normalized;
    }

    @Override
    public boolean equals(Object other) {
        return this == other || other instanceof PracticeLocation that
                && id != null && Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() { return getClass().hashCode(); }
}
