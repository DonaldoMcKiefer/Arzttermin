package com.kiefer.arzttermin.ui;

import com.vaadin.flow.component.page.AppShellConfigurator;
import com.vaadin.flow.component.page.Meta;
import com.vaadin.flow.component.page.Viewport;
import com.vaadin.flow.component.dependency.CssImport;
import com.vaadin.flow.server.AppShellSettings;

@CssImport("./themes/terminfinder/styles.css")
@Viewport("width=device-width, initial-scale=1")
@Meta(name = "theme-color", content = "#075f5a")
@Meta(name = "description", content = "arzttermin.help – lokales Demo-Portal für kurzfristig freie Arzttermine")
public class AppShell implements AppShellConfigurator {

    @Override
    public void configurePage(AppShellSettings settings) {
        settings.addFavIcon("icon", "icons/favicon-32x32.png", "32x32");
        settings.addFavIcon("apple-touch-icon", "icons/apple-touch-icon.png", "180x180");
    }
}
