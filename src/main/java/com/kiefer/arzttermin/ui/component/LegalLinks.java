package com.kiefer.arzttermin.ui.component;

import com.kiefer.arzttermin.ui.i18n.I18n;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.Nav;

/** Shared, permanently visible navigation to the public legal information. */
public class LegalLinks extends Nav {

    public LegalLinks() {
        addClassName("legal-links");
        setAriaLabel(I18n.t("legal.links.aria"));
        add(link("impressum", "legal.links.imprint"),
                link("datenschutz", "legal.links.privacy"),
                link("barrierefreiheit", "legal.links.accessibility"));
    }

    private Anchor link(String route, String key) {
        return new Anchor(route, I18n.t(key));
    }
}
