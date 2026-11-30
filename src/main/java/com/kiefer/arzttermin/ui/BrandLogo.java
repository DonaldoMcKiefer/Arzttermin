package com.kiefer.arzttermin.ui;

import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;

/** Shared, code-native wordmark for the public site and authenticated portal. */
public class BrandLogo extends Div {

    public static final String NAME = "arzttermin.help";

    public BrandLogo() {
        addClassName("brand-lockup");
        getElement().setAttribute("role", "img");
        getElement().setAttribute("aria-label", NAME);

        Div mark = new Div("+");
        mark.addClassName("brand-mark");

        Span name = new Span(NAME);
        name.addClassName("brand-name");

        add(mark, name);
    }
}
