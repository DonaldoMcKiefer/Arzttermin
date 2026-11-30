package com.kiefer.arzttermin.ui;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.html.Image;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class BrandLogoTest {

    @Test
    void wordmarkUsesTheProvidedAccessibleLogoAsset() {
        UI.setCurrent(new UI());
        try {
            BrandLogo logo = new BrandLogo();

            List<Component> logoParts = logo.getChildren().toList();
            assertThat(logoParts).singleElement().isInstanceOf(Image.class);
            Image image = (Image) logoParts.getFirst();
            assertThat(image.getAlt()).contains(BrandLogo.NAME);
            assertThat(image.getElement().getClassList()).contains("brand-logo-image");
            assertThat(BrandLogo.class.getResource("/logo2.png")).isNotNull();
        } finally {
            UI.setCurrent(null);
        }
    }
}
