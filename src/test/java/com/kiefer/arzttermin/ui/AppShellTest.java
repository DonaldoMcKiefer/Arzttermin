package com.kiefer.arzttermin.ui;

import com.vaadin.flow.server.AppShellSettings;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class AppShellTest {

    @Test
    void registersTheGeneratedBrowserAndAppleIcons() {
        AppShellSettings settings = mock(AppShellSettings.class);

        new AppShell().configurePage(settings);

        verify(settings).addFavIcon("icon", "icons/favicon-32x32.png", "32x32");
        verify(settings).addFavIcon("apple-touch-icon", "icons/apple-touch-icon.png", "180x180");
    }

    @Test
    void faviconAssetsHaveTheExpectedDimensionsAndTransparency() throws IOException {
        assertImage("favicon-32x32.png", 32);
        assertImage("apple-touch-icon.png", 180);
        assertImage("favicon-512x512.png", 512);
    }

    private void assertImage(String fileName, int size) throws IOException {
        String path = "/META-INF/resources/icons/" + fileName;
        try (InputStream stream = AppShell.class.getResourceAsStream(path)) {
            assertThat(stream).as(path).isNotNull();
            BufferedImage image = ImageIO.read(stream);
            assertThat(image).isNotNull();
            assertThat(image.getWidth()).isEqualTo(size);
            assertThat(image.getHeight()).isEqualTo(size);
            assertThat(image.getColorModel().hasAlpha()).isTrue();
        }
    }
}
