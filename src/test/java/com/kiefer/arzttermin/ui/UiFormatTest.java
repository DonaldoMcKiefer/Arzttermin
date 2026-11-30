package com.kiefer.arzttermin.ui;

import com.kiefer.arzttermin.domain.SupportedLanguage;
import com.vaadin.flow.component.UI;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class UiFormatTest {

    @AfterEach
    void clearCurrentUi() {
        UI.setCurrent(null);
    }

    @Test
    void formatsPortalFeesAsEurosInEverySupportedLocale() {
        UI ui = new UI();
        UI.setCurrent(ui);

        for (SupportedLanguage language : SupportedLanguage.values()) {
            ui.setLocale(language.toLocale());

            assertThat(UiFormat.euros(500))
                    .as("EUR fee in %s", language)
                    .matches(".*(?:€|EUR).*")
                    .doesNotContain("¤");
        }
    }

    @Test
    void formatsAuditInstantsInTheBusinessTimeZone() {
        UI ui = new UI();
        UI.setCurrent(ui);
        ui.setLocale(SupportedLanguage.GERMAN.toLocale());

        assertThat(UiFormat.dateTime(Instant.parse("2026-11-30T10:15:00Z")))
                .contains("30.11.2026", "11:15");
        assertThat(UiFormat.dateTime((Instant) null)).isEqualTo("–");
    }

    @Test
    void formatsWeekdaysForTheSelectedInterfaceLanguage() {
        UI ui = new UI();
        UI.setCurrent(ui);

        ui.setLocale(SupportedLanguage.GERMAN.toLocale());
        assertThat(UiFormat.weekday(DayOfWeek.MONDAY)).isEqualTo("Montag");

        ui.setLocale(SupportedLanguage.ENGLISH.toLocale());
        assertThat(UiFormat.weekday(DayOfWeek.MONDAY)).isEqualTo("Monday");
        assertThat(UiFormat.weekday(null)).isEqualTo("–");
    }
}
