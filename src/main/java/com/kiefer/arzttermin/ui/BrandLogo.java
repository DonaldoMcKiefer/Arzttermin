package com.kiefer.arzttermin.ui;

import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Image;
import com.vaadin.flow.server.streams.DownloadHandler;

/** Shared logo asset for the public site and authenticated portal. */
public class BrandLogo extends Div {

    public static final String NAME = "arzttermin.help";

    public BrandLogo() {
        addClassName("brand-lockup");

        Image logo = new Image(DownloadHandler.forClassResource(
                BrandLogo.class, "/logo2.png", "arzttermin-help-logo.png"), NAME);
        logo.addClassName("brand-logo-image");
        add(logo);
    }
}
