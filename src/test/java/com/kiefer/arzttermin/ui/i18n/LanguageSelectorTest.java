package com.kiefer.arzttermin.ui.i18n;

import com.kiefer.arzttermin.domain.SupportedLanguage;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class LanguageSelectorTest {

    @Test
    void everyOptionCombinesItsFlagWithTheNativeLanguageName() {
        assertThat(LanguageSelector.selectorLabel(SupportedLanguage.GERMAN)).isEqualTo("🇩🇪 Deutsch");
        assertThat(LanguageSelector.selectorLabel(SupportedLanguage.ENGLISH)).isEqualTo("🇬🇧 English");
        assertThat(LanguageSelector.selectorLabel(SupportedLanguage.TURKISH)).isEqualTo("🇹🇷 Türkçe");
        assertThat(LanguageSelector.selectorLabel(SupportedLanguage.ARABIC)).isEqualTo("🇸🇦 العربية");
        assertThat(LanguageSelector.selectorLabel(SupportedLanguage.UKRAINIAN)).isEqualTo("🇺🇦 Українська");
        assertThat(LanguageSelector.selectorLabel(SupportedLanguage.RUSSIAN)).isEqualTo("🇷🇺 Русский");
    }

    @Test
    void selectorConfiguresLabelsForItsValueAndDropdownItems() {
        LanguageSelector selector = new LanguageSelector();

        assertThat(selector.getItemLabelGenerator().apply(SupportedLanguage.GERMAN))
                .isEqualTo("🇩🇪 Deutsch");
        assertThat(selector.getItemRenderer()).isNotNull();
        assertThat(selector.getListDataView().getItems())
                .containsExactlyElementsOf(I18n.interfaceLanguages())
                .contains(SupportedLanguage.ARABIC);
    }
}
