package com.kiefer.arzttermin.domain;

import java.util.Arrays;
import java.util.Locale;

public enum SupportedLanguage {
    GERMAN("de", "Deutsch", false),
    ENGLISH("en", "English", false),
    TURKISH("tr", "Türkçe", false),
    ARABIC("ar", "العربية", true),
    UKRAINIAN("uk", "Українська", false),
    RUSSIAN("ru", "Русский", false);

    private final String languageTag;
    private final String nativeLabel;
    private final boolean rightToLeft;

    SupportedLanguage(String languageTag, String nativeLabel, boolean rightToLeft) {
        this.languageTag = languageTag;
        this.nativeLabel = nativeLabel;
        this.rightToLeft = rightToLeft;
    }

    public String getLanguageTag() {
        return languageTag;
    }

    public String getNativeLabel() {
        return nativeLabel;
    }

    public boolean isRtl() {
        return rightToLeft;
    }

    public Locale toLocale() {
        return Locale.forLanguageTag(languageTag);
    }

    public static SupportedLanguage fromLocale(Locale locale) {
        if (locale == null) {
            return GERMAN;
        }
        return Arrays.stream(values())
                .filter(language -> language.languageTag.equalsIgnoreCase(locale.getLanguage()))
                .findFirst()
                .orElse(GERMAN);
    }
}
