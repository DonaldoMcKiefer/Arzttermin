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

    private static final List<String> BUNDLES = List.of(
            "i18n/common", "i18n/legal", "i18n/patient", "i18n/practice", "i18n/practice_signup",
            "i18n/practice_team", "i18n/staff", "training/csv-import/messages");
    private static final List<String> LANGUAGE_SUFFIXES = List.of("", "_en", "_tr", "_ar", "_uk", "_ru");
    private static final List<String> PUBLIC_EXPERIENCE_KEYS = List.of(
            "landing.title",
            "landing.hero.title",
            "landing.nav.login",
            "landing.role.patient.title",
            "landing.role.practice.title",
            "landing.role.staff.title",
            "login.roles.title",
            "login.role.patient.copy",
            "login.role.practice.copy",
            "login.role.staff.copy",
            "login.back",
            "legal.links.imprint",
            "legal.links.privacy",
            "legal.links.accessibility",
            "legal.imprint.heading",
            "legal.privacy.heading",
            "legal.accessibility.heading",
            "onboarding.signup.heading",
            "onboarding.confirm.heading",
            "onboarding.invite.heading");
    private static final List<String> BRANDED_TITLE_KEYS = List.of(
            "landing.title",
            "login.title",
            "home.title",
            "patient.page.title",
            "practice.page.title",
            "staff.page.title",
            "legal.imprint.title",
            "legal.privacy.title",
            "legal.accessibility.title",
            "onboarding.signup.title",
            "onboarding.confirm.title",
            "onboarding.invite.title");

    @Test
    void everyTranslationBundleHasTheSameCompleteKeySet() throws IOException {
        for (String bundle : BUNDLES) {
            Properties german = load(bundle, "");
            assertThat(german).as("German base bundle %s", bundle).isNotEmpty();

            for (String suffix : LANGUAGE_SUFFIXES) {
                Properties localized = load(bundle, suffix);
                assertThat(localized.stringPropertyNames())
                        .as("Keys in %s%s.properties", bundle, suffix)
                        .containsExactlyInAnyOrderElementsOf(german.stringPropertyNames());
                assertThat(localized.stringPropertyNames())
                        .allSatisfy(key -> assertThat(localized.getProperty(key))
                                .as("Value for %s in %s%s", key, bundle, suffix)
                                .isNotBlank());
            }
        }
    }

    @Test
    void translationsStayCompleteForAllSixInterfaceLanguages() {
        for (SupportedLanguage language : SupportedLanguage.values()) {
            assertThat(I18n.translate("login.welcome", language.toLocale()))
                    .isNotBlank()
                    .isNotEqualTo("login.welcome");
            assertThat(I18n.translate("training.csv.title", language.toLocale()))
                    .isNotBlank()
                    .isNotEqualTo("training.csv.title");
            for (String key : PUBLIC_EXPERIENCE_KEYS) {
                assertThat(I18n.translate(key, language.toLocale()))
                        .as("Translation of %s for %s", key, language)
                        .isNotBlank()
                        .isNotEqualTo(key);
            }
            for (String key : BRANDED_TITLE_KEYS) {
                assertThat(I18n.translate(key, language.toLocale()))
                        .as("Brand in %s for %s", key, language)
                        .contains("arzttermin.help");
            }
            assertThat(SupportedLanguage.fromLocale(language.toLocale())).isEqualTo(language);
        }

        assertThat(SupportedLanguage.ARABIC.isRtl()).isTrue();
        assertThat(SupportedLanguage.fromLocale(Locale.FRENCH)).isEqualTo(SupportedLanguage.GERMAN);
        assertThat(new TerminfinderI18NProvider().getProvidedLocales())
                .containsExactlyElementsOf(I18n.interfaceLanguages().stream()
                        .map(SupportedLanguage::toLocale)
                        .toList())
                .contains(SupportedLanguage.ARABIC.toLocale());
    }

    private Properties load(String bundle, String suffix) throws IOException {
        String resource = bundle + suffix + ".properties";
        try (InputStream stream = getClass().getClassLoader().getResourceAsStream(resource)) {
            assertThat(stream).as("Translation resource %s", resource).isNotNull();
            Properties properties = new Properties();
            properties.load(new InputStreamReader(stream, StandardCharsets.UTF_8));
            return properties;
        }
    }
}
