package com.kiefer.arzttermin.location;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class PostalCodeGeoServiceTest {

    private final PostalCodeGeoService geoService = new PostalCodeGeoService();

    @Test
    void resolvesEverySyntheticDemoPracticePostalCodeWithinThePilotRadius() {
        Set<String> practicePostalCodes = Set.of(
                "10115", "10117", "10119", "10178", "10247",
                "10435", "10437", "10961", "10999");

        assertThat(practicePostalCodes)
                .allSatisfy(postalCode -> {
                    assertThat(geoService.resolve(postalCode)).isPresent();
                    assertThat(geoService.isWithinRadius("10117", postalCode, 15)).isTrue();
                });
    }
}
