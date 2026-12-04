package com.kiefer.arzttermin.ui;

import com.kiefer.arzttermin.ui.i18n.I18n;
import com.kiefer.arzttermin.ui.i18n.LanguageSelector;
import com.kiefer.arzttermin.ui.component.LegalLinks;
import com.vaadin.flow.component.Composite;
import com.vaadin.flow.component.dependency.CssImport;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Footer;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Header;
import com.vaadin.flow.component.html.Main;
import com.vaadin.flow.component.html.Nav;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Section;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.Icon;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.HasDynamicTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.server.auth.AnonymousAllowed;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

@Route("")
@AnonymousAllowed
@CssImport("./themes/terminfinder/views/landing-view.css")
public class LandingView extends Composite<Div> implements BeforeEnterObserver, HasDynamicTitle {

    public LandingView() {
        Div page = getContent();
        page.addClassName("landing-page");
        page.add(header(), mainContent(), footer());
    }

    private Header header() {
        Header header = new Header();
        header.addClassName("landing-header");

        Div content = new Div();
        content.addClassName("landing-header-content");

        Anchor brand = new Anchor("", new BrandLogo());
        brand.addClassName("landing-brand-link");
        brand.setAriaLabel(BrandLogo.NAME);

        Nav navigation = new Nav();
        navigation.addClassName("landing-navigation");
        navigation.setAriaLabel(I18n.t("landing.nav.aria"));
        navigation.add(link("#how-it-works", I18n.t("landing.nav.how")),
                link("#for-practices", I18n.t("landing.nav.practices")));

        Div actions = new Div(new LanguageSelector());
        actions.addClassName("landing-header-actions");
        Anchor login = link("login", I18n.t("landing.nav.login"));
        login.addClassName("landing-login-link");
        Anchor signup = link("registrieren", I18n.t("landing.nav.signup"));
        signup.addClassName("landing-signup-link");
        actions.add(login, signup);

        content.add(brand, navigation, actions);
        header.add(content);
        return header;
    }

    private Main mainContent() {
        Main main = new Main();
        main.addClassName("landing-main");
        main.add(hero(), roles(), process(), practiceSection(), safetySection());
        return main;
    }

    private Section hero() {
        Section section = new Section();
        section.addClassName("landing-hero");

        Div copy = new Div();
        copy.addClassName("landing-hero-copy");
        Div eyebrow = new Div(I18n.t("landing.hero.eyebrow"));
        eyebrow.addClassName("eyebrow");
        H1 title = new H1(I18n.t("landing.hero.title"));
        Paragraph intro = new Paragraph(I18n.t("landing.hero.copy"));

        Div actions = new Div();
        actions.addClassName("landing-hero-actions");
        Anchor primary = link("registrieren", I18n.t("landing.hero.primary"));
        primary.addClassNames("landing-button", "landing-button-primary");
        Anchor secondary = link("#how-it-works", I18n.t("landing.hero.secondary"));
        secondary.addClassNames("landing-button", "landing-button-secondary");
        actions.add(primary, secondary);
        copy.add(eyebrow, title, intro, actions);

        Div preview = new Div();
        preview.addClassName("landing-flow-preview");
        Div previewLabel = new Div(I18n.t("landing.preview.label"));
        previewLabel.addClassName("landing-preview-label");
        preview.add(previewLabel,
                flowRow("1", VaadinIcon.SEARCH, I18n.t("landing.how.search.title"),
                        I18n.t("landing.how.search.copy")),
                flowRow("2", VaadinIcon.CALENDAR_CLOCK, I18n.t("landing.how.offer.title"),
                        I18n.t("landing.how.offer.copy")),
                flowRow("3", VaadinIcon.CHECK_CIRCLE, I18n.t("landing.how.confirm.title"),
                        I18n.t("landing.how.confirm.copy")));

        section.add(copy, preview);
        return section;
    }

    private Section roles() {
        Section section = sectionHeading("landing.roles.eyebrow", "landing.roles.title", "landing.roles.copy");
        section.addClassName("landing-roles");

        Div cards = new Div();
        cards.addClassName("landing-role-grid");
        cards.add(roleCard(VaadinIcon.SEARCH, I18n.t("landing.role.patient.title"),
                        I18n.t("landing.role.patient.copy")),
                roleCard(VaadinIcon.CALENDAR, I18n.t("landing.role.practice.title"),
                        I18n.t("landing.role.practice.copy")),
                roleCard(VaadinIcon.USERS, I18n.t("landing.role.staff.title"),
                        I18n.t("landing.role.staff.copy")));
        section.add(cards);
        return section;
    }

    private Section process() {
        Section section = sectionHeading("landing.how.eyebrow", "landing.how.title", "landing.how.copy");
        section.setId("how-it-works");
        section.addClassName("landing-process");

        Div steps = new Div();
        steps.addClassName("landing-process-grid");
        steps.add(processStep("1", I18n.t("landing.how.search.title"), I18n.t("landing.how.search.copy")),
                processStep("2", I18n.t("landing.how.offer.title"), I18n.t("landing.how.offer.copy")),
                processStep("3", I18n.t("landing.how.confirm.title"), I18n.t("landing.how.confirm.copy")));
        section.add(steps);
        return section;
    }

    private Section practiceSection() {
        Section section = new Section();
        section.setId("for-practices");
        section.addClassName("landing-practice-section");

        Div copy = new Div();
        Div eyebrow = new Div(I18n.t("landing.practice.eyebrow"));
        eyebrow.addClassName("eyebrow");
        copy.add(eyebrow, new H2(I18n.t("landing.practice.title")),
                new Paragraph(I18n.t("landing.practice.copy")));

        Div benefits = new Div();
        benefits.addClassName("landing-benefits");
        benefits.add(benefit(I18n.t("landing.practice.control")),
                benefit(I18n.t("landing.practice.demand")),
                benefit(I18n.t("landing.practice.process")));

        Anchor register = link(PracticeSignupView.ROUTE, I18n.t("onboarding.signup.heading"));
        register.addClassNames("landing-button", "landing-button-primary");
        Anchor login = link("login", I18n.t("signup.login.cta"));
        login.addClassNames("landing-button", "landing-button-secondary");
        Div actions = new Div(register, login);
        actions.addClassName("landing-hero-actions");
        copy.add(benefits, actions);

        Div signal = new Div();
        signal.addClassName("landing-demand-card");
        Icon icon = VaadinIcon.CHART.create();
        icon.getElement().setAttribute("aria-label", I18n.t("landing.demand.title"));
        Div signalCopy = new Div(new Span(I18n.t("landing.demand.label")),
                new H3(I18n.t("landing.demand.title")),
                new Paragraph(I18n.t("landing.demand.copy")));
        signal.add(icon, signalCopy);

        section.add(copy, signal);
        return section;
    }

    private Section safetySection() {
        Section section = new Section();
        section.addClassName("landing-safety");
        Icon icon = VaadinIcon.SHIELD.create();
        icon.getElement().setAttribute("aria-label", I18n.t("landing.safe.title"));
        section.add(icon, new Div(new H2(I18n.t("landing.safe.title")),
                new Paragraph(I18n.t("landing.safe.copy"))));
        return section;
    }

    private Footer footer() {
        Footer footer = new Footer();
        footer.addClassName("landing-footer");
        Div content = new Div();
        content.addClassName("landing-footer-content");
        content.add(new BrandLogo(), new Paragraph(I18n.t("landing.footer.copy")),
                link("registrieren", I18n.t("landing.footer.signup")),
                link("login", I18n.t("landing.footer.login")),
                new LegalLinks());
        footer.add(content);
        return footer;
    }

    private Section sectionHeading(String eyebrowKey, String titleKey, String copyKey) {
        Section section = new Section();
        Div heading = new Div();
        heading.addClassName("landing-section-heading");
        Div eyebrow = new Div(I18n.t(eyebrowKey));
        eyebrow.addClassName("eyebrow");
        heading.add(eyebrow, new H2(I18n.t(titleKey)), new Paragraph(I18n.t(copyKey)));
        section.add(heading);
        return section;
    }

    private Div roleCard(VaadinIcon iconType, String title, String copy) {
        Div card = new Div();
        card.addClassName("landing-role-card");
        Icon icon = iconType.create();
        icon.getElement().setAttribute("aria-label", title);
        card.add(icon, new H3(title), new Paragraph(copy));
        return card;
    }

    private Div processStep(String number, String title, String copy) {
        Div step = new Div();
        step.addClassName("landing-process-step");
        Span index = new Span(number);
        index.addClassName("landing-step-index");
        step.add(index, new H3(title), new Paragraph(copy));
        return step;
    }

    private Div flowRow(String number, VaadinIcon iconType, String title, String copy) {
        Div row = new Div();
        row.addClassName("landing-flow-row");
        Span index = new Span(number);
        index.addClassName("landing-flow-index");
        Icon icon = iconType.create();
        icon.getElement().setAttribute("aria-hidden", "true");
        row.add(index, icon, new Div(new H3(title), new Paragraph(copy)));
        return row;
    }

    private Div benefit(String copy) {
        Div benefit = new Div();
        benefit.addClassName("landing-benefit");
        Icon icon = VaadinIcon.CHECK.create();
        icon.getElement().setAttribute("aria-hidden", "true");
        benefit.add(icon, new Span(copy));
        return benefit;
    }

    private Anchor link(String href, String text) {
        return new Anchor(href, text);
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.isAuthenticated()
                && !"anonymousUser".equals(authentication.getName())) {
            event.forwardTo("overview");
        }
    }

    @Override
    public String getPageTitle() {
        return I18n.t("landing.title");
    }
}
