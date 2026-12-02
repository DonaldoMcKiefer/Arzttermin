package com.kiefer.arzttermin.ui.component;

import com.kiefer.arzttermin.ui.BrandLogo;
import com.kiefer.arzttermin.ui.i18n.I18n;
import com.kiefer.arzttermin.ui.i18n.LanguageSelector;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.Composite;
import com.vaadin.flow.component.Text;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Footer;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Header;
import com.vaadin.flow.component.html.ListItem;
import com.vaadin.flow.component.html.Main;
import com.vaadin.flow.component.html.Nav;
import com.vaadin.flow.component.html.OrderedList;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Section;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.html.UnorderedList;

/** Common semantic shell and safe rendering helpers for public legal pages. */
public abstract class LegalPage extends Composite<Div> {

    private final Main main = new Main();

    protected LegalPage(String eyebrowKey, String headingKey, String introKey) {
        Div page = getContent();
        page.addClassName("legal-page");

        Anchor skipLink = new Anchor("#legal-main", I18n.t("legal.skip_to_content"));
        skipLink.addClassName("legal-skip-link");

        Header header = new Header();
        header.addClassName("legal-header");
        Anchor brand = new Anchor("/", new BrandLogo());
        brand.setAriaLabel(BrandLogo.NAME);
        brand.addClassName("legal-brand-link");
        Div headerActions = new Div(
                new Anchor("/", I18n.t("legal.back")),
                new LanguageSelector());
        headerActions.addClassName("legal-header-actions");
        header.add(brand, headerActions);

        main.setId("legal-main");
        main.addClassName("legal-main");
        Div eyebrow = new Div(I18n.t(eyebrowKey));
        eyebrow.addClassName("eyebrow");
        Div lead = new Div(eyebrow, new H1(I18n.t(headingKey)), new Paragraph(I18n.t(introKey)));
        lead.addClassName("legal-lead");
        main.add(lead);

        Footer footer = new Footer();
        footer.addClassName("legal-footer");
        Nav links = new LegalLinks();
        footer.add(new Span(I18n.t("legal.footer.copy")), links);

        page.add(skipLink, header, main, footer);
    }

    protected void addSection(String headingKey, Component... content) {
        Section section = new Section();
        section.addClassName("legal-section");
        section.add(new H2(I18n.t(headingKey)));
        section.add(content);
        main.add(section);
    }

    protected Paragraph paragraph(String key, Object... arguments) {
        return new Paragraph(I18n.t(key, arguments));
    }

    protected Div warning(String key) {
        Div warning = new Div(I18n.t(key));
        warning.addClassName("legal-warning");
        warning.getElement().setAttribute("role", "status");
        warning.getElement().setAttribute("aria-live", "polite");
        return warning;
    }

    protected Div field(String labelKey, String value) {
        return field(labelKey, textOrPlaceholder(value));
    }

    protected Div optionalField(String labelKey, String value) {
        return hasText(value) ? field(labelKey, new Text(value)) : new Div();
    }

    protected Div emailField(String labelKey, String email) {
        Component value = hasText(email)
                ? new Anchor("mailto:" + email, email)
                : new Text(I18n.t("legal.value.not_configured"));
        return field(labelKey, value);
    }

    protected Div phoneField(String labelKey, String phone) {
        Component value = hasText(phone)
                ? new Anchor("tel:" + phone.replaceAll("[^+0-9]", ""), phone)
                : new Text(I18n.t("legal.value.not_configured"));
        return field(labelKey, value);
    }

    protected Div contactField(String labelKey, String contact) {
        Component value;
        if (!hasText(contact)) {
            value = new Text(I18n.t("legal.value.not_configured"));
        } else if (contact.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
            value = new Anchor("mailto:" + contact, contact);
        } else {
            value = new Text(contact);
        }
        return field(labelKey, value);
    }

    protected Anchor externalLink(String href, String labelKey) {
        Anchor link = new Anchor(href, I18n.t(labelKey));
        link.addClassName("legal-external-link");
        return link;
    }

    protected UnorderedList bulletList(String... itemKeys) {
        UnorderedList list = new UnorderedList();
        for (String itemKey : itemKeys) {
            list.add(new ListItem(I18n.t(itemKey)));
        }
        return list;
    }

    protected OrderedList numberedList(String... itemKeys) {
        OrderedList list = new OrderedList();
        for (String itemKey : itemKeys) {
            list.add(new ListItem(I18n.t(itemKey)));
        }
        return list;
    }

    private Div field(String labelKey, Component value) {
        Div field = new Div();
        field.addClassName("legal-field");
        Span label = new Span(I18n.t(labelKey));
        label.addClassName("legal-field-label");
        Div renderedValue = new Div(value);
        renderedValue.addClassName("legal-field-value");
        field.add(label, renderedValue);
        return field;
    }

    private Component textOrPlaceholder(String value) {
        return new Text(hasText(value) ? value : I18n.t("legal.value.not_configured"));
    }

    protected static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
