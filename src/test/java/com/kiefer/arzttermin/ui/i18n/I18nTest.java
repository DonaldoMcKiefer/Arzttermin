package com.kiefer.arzttermin.ui.i18n;

import com.kiefer.arzttermin.domain.SupportedLanguage;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.server.VaadinSession;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class I18nTest {

    @AfterEach
    void clearCurrentUi() {
        UI.setCurrent(null);
    }

    @Test
    void storedSelectionWinsOverTheBrowserLocale() {
        UI ui = uiWithLanguage("GERMAN", Locale.ENGLISH);
        UI.setCurrent(ui);

        assertThat(I18n.sessionLanguage(ui)).isEqualTo(SupportedLanguage.GERMAN);
        assertThat(I18n.currentLocale()).isEqualTo(Locale.GERMAN);
    }

    @Test
    void germanIsTheDefaultUntilTheUserSelectsAnotherLanguage() {
        UI ui = uiWithLanguage(null, Locale.ENGLISH);
        UI.setCurrent(ui);

        assertThat(I18n.sessionLanguage(ui)).isEqualTo(SupportedLanguage.GERMAN);
        assertThat(I18n.currentLocale()).isEqualTo(Locale.GERMAN);
    }

    @Test
    void anotherStoredLanguageRemainsSelectedAcrossReloads() {
        UI ui = uiWithLanguage("ENGLISH", Locale.GERMAN);
        UI.setCurrent(ui);

        assertThat(I18n.sessionLanguage(ui)).isEqualTo(SupportedLanguage.ENGLISH);
        assertThat(I18n.currentLocale()).isEqualTo(Locale.ENGLISH);
    }

    @Test
    void storedArabicSelectionRemainsSelectedAcrossReloads() {
        UI ui = uiWithLanguage("ARABIC", SupportedLanguage.ARABIC.toLocale());
        UI.setCurrent(ui);

        assertThat(I18n.sessionLanguage(ui)).isEqualTo(SupportedLanguage.ARABIC);
        assertThat(I18n.currentLocale()).isEqualTo(SupportedLanguage.ARABIC.toLocale());
    }

    @Test
    void detachedUiFallsBackToItsLocaleForFormattingTestsAndPreviews() {
        UI ui = new UI();
        ui.setLocale(Locale.ENGLISH);

        assertThat(I18n.sessionLanguage(ui)).isEqualTo(SupportedLanguage.ENGLISH);
    }

    @Test
    void germanBaseBundleDoesNotFallBackToEnglishJvmLocale() {
        Locale previousDefault = Locale.getDefault();
        try {
            Locale.setDefault(Locale.ENGLISH);

            assertThat(I18n.translate("landing.hero.title", Locale.GERMAN))
                    .isEqualTo("Freie Arzttermine finden die Menschen, die sie brauchen.");
            assertThat(I18n.translate("landing.nav.login", Locale.GERMAN))
                    .isEqualTo("Anmelden");
        } finally {
            Locale.setDefault(previousDefault);
        }
    }

    private UI uiWithLanguage(String storedLanguage, Locale uiLocale) {
        UI ui = mock(UI.class);
        VaadinSession session = mock(VaadinSession.class);
        when(ui.getSession()).thenReturn(session);
        when(ui.getLocale()).thenReturn(uiLocale);
        when(session.getAttribute(I18n.SESSION_LANGUAGE_ATTRIBUTE)).thenReturn(storedLanguage);
        return ui;
    }
}
