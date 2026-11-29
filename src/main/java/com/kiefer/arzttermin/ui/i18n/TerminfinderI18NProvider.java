package com.kiefer.arzttermin.ui.i18n;

import com.kiefer.arzttermin.domain.SupportedLanguage;
import com.vaadin.flow.i18n.I18NProvider;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

@Component
public class TerminfinderI18NProvider implements I18NProvider {

    @Override
    public List<Locale> getProvidedLocales() {
        return Arrays.stream(SupportedLanguage.values())
                .map(SupportedLanguage::toLocale)
                .toList();
    }

    @Override
    public String getTranslation(String key, Locale locale, Object... params) {
        return I18n.translate(key, locale, params);
    }
}
