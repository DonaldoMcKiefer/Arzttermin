package com.kiefer.arzttermin.ui;

import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Image;
import com.vaadin.flow.server.StreamResource;

import java.io.InputStream;

/** Shared, code-native wordmark for the public site and authenticated portal. */
public class BrandLogo extends Div {

    public static final String NAME = "arzttermin.help";

    public BrandLogo() {
        addClassName("brand-lockup");

        StreamResource resource = new StreamResource(
                "arzttermin-help-logo.png", BrandLogo::openLogoStream);
        resource.setContentType("image/png");
        Image logo = new Image(resource, NAME);
        logo.addClassName("brand-logo-image");
        add(logo);
    }

    private static InputStream openLogoStream() {
        InputStream stream = BrandLogo.class.getResourceAsStream("/logo.png");
        if (stream == null) {
            throw new IllegalStateException("Classpath resource /logo.png is missing");
        }
        return stream;
    }
}
