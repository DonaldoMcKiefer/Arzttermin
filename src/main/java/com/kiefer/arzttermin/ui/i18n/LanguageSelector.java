package com.kiefer.arzttermin.ui.i18n;

import com.kiefer.arzttermin.domain.SupportedLanguage;
import com.vaadin.flow.component.select.Select;

import java.util.Arrays;

public class LanguageSelector extends Select<SupportedLanguage> {

    public LanguageSelector() {
        setItems(Arrays.asList(SupportedLanguage.values()));
        setItemLabelGenerator(SupportedLanguage::getNativeLabel);
        setValue(I18n.currentLanguage());
        setAriaLabel(I18n.t("language.selector"));
        addClassName("language-selector");
        addValueChangeListener(event -> {
            if (event.isFromClient() && event.getValue() != null) {
                I18n.changeLanguage(event.getValue());
            }
        });
    }
}
