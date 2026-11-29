package com.kiefer.arzttermin.domain;

import jakarta.persistence.Column;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;

import java.util.Collections;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

@Entity
@Table(name = "practice")
public class Practice {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "username", nullable = false, unique = true, length = 100)
    private String username;

    @Column(name = "name", nullable = false, length = 180)
    private String name;

    @Column(name = "street", nullable = false, length = 180)
    private String street;

    @Column(name = "postal_code", nullable = false, length = 10)
    private String postalCode;

    @Column(name = "city", nullable = false, length = 120)
    private String city;

    @Column(name = "phone", nullable = false, length = 40)
    private String phone;

    @Column(name = "latitude", nullable = false)
    private double latitude;

    @Column(name = "longitude", nullable = false)
    private double longitude;

    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "practice_treatment_language",
            joinColumns = @JoinColumn(name = "practice_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "treatment_language", nullable = false, length = 30)
    private Set<SupportedLanguage> treatmentLanguages = new HashSet<>();

    protected Practice() {
    }

    public Practice(String username, String name, String street, String postalCode, String city,
                    String phone, double latitude, double longitude) {
        this(username, name, street, postalCode, city, phone, latitude, longitude,
                Set.of(SupportedLanguage.GERMAN));
    }

    public Practice(String username, String name, String street, String postalCode, String city,
                    String phone, double latitude, double longitude,
                    Set<SupportedLanguage> treatmentLanguages) {
        this.username = requireText(username, "username");
        this.name = requireText(name, "name");
        this.street = requireText(street, "street");
        this.postalCode = requireText(postalCode, "postalCode");
        this.city = requireText(city, "city");
        this.phone = requireText(phone, "phone");
        this.latitude = latitude;
        this.longitude = longitude;
        replaceTreatmentLanguages(treatmentLanguages);
    }

    public UUID getId() {
        return id;
    }

    public String getUsername() {
        return username;
    }

    public String getName() {
        return name;
    }

    public String getStreet() {
        return street;
    }

    public String getPostalCode() {
        return postalCode;
    }

    public String getCity() {
        return city;
    }

    public String getPhone() {
        return phone;
    }

    public double getLatitude() {
        return latitude;
    }

    public double getLongitude() {
        return longitude;
    }

    public Set<SupportedLanguage> getTreatmentLanguages() {
        return Collections.unmodifiableSet(treatmentLanguages);
    }

    public void replaceTreatmentLanguages(Set<SupportedLanguage> languages) {
        if (languages == null || languages.isEmpty()) {
            throw new IllegalArgumentException("At least one treatment language is required");
        }
        Set<SupportedLanguage> validated = new HashSet<>(languages.stream()
                .map(language -> Objects.requireNonNull(language, "treatmentLanguage"))
                .toList());
        treatmentLanguages.clear();
        treatmentLanguages.addAll(validated);
    }

    public String getFullAddress() {
        return street + ", " + postalCode + " " + city;
    }

    private static String requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
        return value.trim();
    }

    @Override
    public boolean equals(Object other) {
        return this == other || other instanceof Practice that
                && id != null && Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}
