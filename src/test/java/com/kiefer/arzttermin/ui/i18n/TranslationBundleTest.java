package com.kiefer.arzttermin.ui.i18n;

import com.kiefer.arzttermin.domain.SupportedLanguage;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;

class TranslationBundleTest {

    private static final List<String> BUNDLES = List.of("common", "patient", "practice", "staff");
    private static final List<String> LANGUAGE_SUFFIXES = List.of("", "_en", "_tr", "_ar", "_uk", "_ru");

    @Test
    void everyTranslationBundleHasTheSameCompleteKeySet() throws IOException {
        for (String bundle : BUNDLES) {
            Properties german = load(bundle, "");
            assertThat(german).as("German base bundle %s", bundle).isNotEmpty();

            for (String suffix : LANGUAGE_SUFFIXES) {
                Properties localized = load(bundle, suffix);
                assertThat(localized.stringPropertyNames())
                        .as("Keys in i18n/%s%s.properties", bundle, suffix)
                        .containsExactlyInAnyOrderElementsOf(german.stringPropertyNames());
                assertThat(localized.stringPropertyNames())
                        .allSatisfy(key -> assertThat(localized.getProperty(key))
                                .as("Value for %s in %s%s", key, bundle, suffix)
                                .isNotBlank());
            }
        }
    }

    @Test
    void providerTranslatesAllSupportedLocalesAndArabicIsRtl() {
        for (SupportedLanguage language : SupportedLanguage.values()) {
            assertThat(I18n.translate("login.welcome", language.toLocale()))
                    .isNotBlank()
                    .isNotEqualTo("login.welcome");
            assertThat(SupportedLanguage.fromLocale(language.toLocale())).isEqualTo(language);
        }

        assertThat(SupportedLanguage.ARABIC.isRtl()).isTrue();
        assertThat(SupportedLanguage.fromLocale(Locale.FRENCH)).isEqualTo(SupportedLanguage.GERMAN);
    }

    private Properties load(String bundle, String suffix) throws IOException {
        String resource = "i18n/" + bundle + suffix + ".properties";
        try (InputStream stream = getClass().getClassLoader().getResourceAsStream(resource)) {
            assertThat(stream).as("Translation resource %s", resource).isNotNull();
            Properties properties = new Properties();
            properties.load(new InputStreamReader(stream, StandardCharsets.UTF_8));
            return properties;
        }
    }
}
