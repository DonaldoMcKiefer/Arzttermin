package com.kiefer.arzttermin.ui.i18n;

import com.kiefer.arzttermin.domain.SupportedLanguage;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.server.VaadinSession;

import java.text.MessageFormat;
import java.util.List;
import java.util.Locale;
import java.util.MissingResourceException;
import java.util.ResourceBundle;

/** Shared translation and locale handling for the Vaadin UI. */
public final class I18n {

    public static final String SESSION_LANGUAGE_ATTRIBUTE = "terminfinder.interface-language";

    private static final List<String> BUNDLE_NAMES = List.of(
            "i18n.common",
            "i18n.legal",
            "i18n.patient",
            "i18n.practice",
            "i18n.practice_signup",
            "i18n.practice_team",
            "i18n.staff",
            "training.csv-import.messages");
    private static final ResourceBundle.Control NO_DEFAULT_LOCALE_FALLBACK =
            ResourceBundle.Control.getNoFallbackControl(ResourceBundle.Control.FORMAT_PROPERTIES);
    private static final List<SupportedLanguage> INTERFACE_LANGUAGES = List.of(
            SupportedLanguage.GERMAN,
            SupportedLanguage.ENGLISH,
            SupportedLanguage.TURKISH,
            SupportedLanguage.ARABIC,
            SupportedLanguage.UKRAINIAN,
            SupportedLanguage.RUSSIAN);

    private I18n() {
    }

    public static String t(String key, Object... arguments) {
        return translate(key, currentLocale(), arguments);
    }

    /** Keeps detailed legacy German messages while avoiding German error text in other locales. */
    public static String userMessage(Throwable throwable) {
        if (currentLanguage() == SupportedLanguage.GERMAN
                && throwable != null
                && throwable.getMessage() != null
                && !throwable.getMessage().isBlank()) {
            return throwable.getMessage();
        }
        return t("common.action_failed");
    }

    public static String translate(String key, Locale locale, Object... arguments) {
        Locale effectiveLocale = SupportedLanguage.fromLocale(locale).toLocale();
        String pattern = findPattern(key, effectiveLocale);
        if (arguments == null || arguments.length == 0) {
            return pattern;
        }
        return new MessageFormat(pattern, effectiveLocale).format(arguments);
    }

    public static Locale currentLocale() {
        UI ui = UI.getCurrent();
        return ui == null
                ? SupportedLanguage.GERMAN.toLocale()
                : sessionLanguage(ui).toLocale();
    }

    public static SupportedLanguage currentLanguage() {
        return SupportedLanguage.fromLocale(currentLocale());
    }

    public static List<SupportedLanguage> interfaceLanguages() {
        return INTERFACE_LANGUAGES;
    }

    public static void changeLanguage(SupportedLanguage language) {
        UI ui = UI.getCurrent();
        if (ui == null || !INTERFACE_LANGUAGES.contains(language)) {
            return;
        }
        VaadinSession session = ui.getSession();
        session.setAttribute(SESSION_LANGUAGE_ATTRIBUTE, language.name());
        session.setLocale(language.toLocale());
        applyToUi(ui, language);
        ui.getPage().reload();
    }

    public static SupportedLanguage sessionLanguage(UI ui) {
        VaadinSession session = ui.getSession();
        if (session == null) {
            return SupportedLanguage.fromLocale(ui.getLocale());
        }
        Object stored = session.getAttribute(SESSION_LANGUAGE_ATTRIBUTE);
        if (stored instanceof String name) {
            try {
                SupportedLanguage language = SupportedLanguage.valueOf(name);
                if (INTERFACE_LANGUAGES.contains(language)) {
                    return language;
                }
            } catch (IllegalArgumentException ignored) {
                // Fall back to the product default below.
            }
        }
        return SupportedLanguage.GERMAN;
    }

    public static void applyToUi(UI ui, SupportedLanguage language) {
        ui.getSession().setLocale(language.toLocale());
        ui.setLocale(language.toLocale());
        ui.getElement().setAttribute("lang", language.getLanguageTag());
        ui.getElement().setAttribute("dir", language.isRtl() ? "rtl" : "ltr");
        ui.getPage().executeJs(
                "document.documentElement.lang = $0; document.documentElement.dir = $1;",
                language.getLanguageTag(), language.isRtl() ? "rtl" : "ltr");
    }

    private static String findPattern(String key, Locale locale) {
        for (String bundleName : BUNDLE_NAMES) {
            try {
                ResourceBundle bundle = ResourceBundle.getBundle(
                        bundleName, locale, NO_DEFAULT_LOCALE_FALLBACK);
                if (bundle.containsKey(key)) {
                    return bundle.getString(key);
                }
            } catch (MissingResourceException ignored) {
                // Feature-specific bundles are optional while a view is not present.
            }
        }
        return key;
    }
}
