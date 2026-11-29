package com.kiefer.arzttermin.ui;

import com.kiefer.arzttermin.domain.SupportedLanguage;
import com.vaadin.flow.component.UI;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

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
}
