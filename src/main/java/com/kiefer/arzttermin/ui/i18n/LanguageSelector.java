package com.kiefer.arzttermin.ui.i18n;

import com.kiefer.arzttermin.domain.SupportedLanguage;
import com.vaadin.flow.component.select.Select;

import java.util.Map;

public class LanguageSelector extends Select<SupportedLanguage> {

    private static final Map<SupportedLanguage, String> FLAGS = Map.of(
            SupportedLanguage.GERMAN, "🇩🇪",
            SupportedLanguage.ENGLISH, "🇬🇧",
            SupportedLanguage.TURKISH, "🇹🇷",
            SupportedLanguage.ARABIC, "🇸🇦",
            SupportedLanguage.UKRAINIAN, "🇺🇦",
            SupportedLanguage.RUSSIAN, "🇷🇺");

    public LanguageSelector() {
        setItems(I18n.interfaceLanguages());
        setTextRenderer(LanguageSelector::selectorLabel);
        setItemLabelGenerator(LanguageSelector::selectorLabel);
        setValue(I18n.currentLanguage());
        setAriaLabel(I18n.t("language.selector"));
        addClassName("language-selector");
        addValueChangeListener(event -> {
            if (event.isFromClient() && event.getValue() != null) {
                I18n.changeLanguage(event.getValue());
            }
        });
    }

    static String selectorLabel(SupportedLanguage language) {
        return FLAGS.get(language) + "\u00a0" + language.getNativeLabel();
    }
}
