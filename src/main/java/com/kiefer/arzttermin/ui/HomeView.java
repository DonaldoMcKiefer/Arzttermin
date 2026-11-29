package com.kiefer.arzttermin.ui;

import com.kiefer.arzttermin.ui.i18n.I18n;
import com.vaadin.flow.component.Composite;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.router.HasDynamicTitle;
import com.vaadin.flow.router.Route;
import jakarta.annotation.security.PermitAll;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

@Route(value = "overview", layout = MainLayout.class)
@PermitAll
public class HomeView extends Composite<Div> implements HasDynamicTitle {

    public HomeView() {
        Div page = getContent();
        page.addClassNames("content-page", "home-view");

        Div eyebrow = new Div(I18n.t("home.eyebrow"));
        eyebrow.addClassName("eyebrow");
        H1 title = new H1(I18n.t("home.greeting"));
        Paragraph intro = new Paragraph(I18n.t("home.intro"));
        intro.addClassName("page-lead");

        Div hero = new Div(eyebrow, title, intro, createRoleCard());
        hero.addClassName("home-hero");

        Div info = new Div();
        info.addClassName("pilot-info-card");
        H2 infoTitle = new H2(I18n.t("home.safe.title"));
        Paragraph infoCopy = new Paragraph(I18n.t("home.safe.copy"));
        info.add(VaadinIcon.SHIELD.create(), new Div(infoTitle, infoCopy));

        page.add(hero, info);
    }

    private Div createRoleCard() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        boolean practice = hasRole(authentication, "PRACTICE");
        boolean staff = hasRole(authentication, "STAFF");

        String heading;
        String text;
        String buttonLabel;
        String target;
        if (practice) {
            heading = I18n.t("home.practice.title");
            text = I18n.t("home.practice.copy");
            buttonLabel = I18n.t("home.practice.button");
            target = "practice";
        } else if (staff) {
            heading = I18n.t("home.staff.title");
            text = I18n.t("home.staff.copy");
            buttonLabel = I18n.t("home.staff.button");
            target = "staff";
        } else {
            heading = I18n.t("home.patient.title");
            text = I18n.t("home.patient.copy");
            buttonLabel = I18n.t("home.patient.button");
            target = "patient";
        }

        Div card = new Div();
        card.addClassName("role-entry-card");
        H2 title = new H2(heading);
        Paragraph copy = new Paragraph(text);
        Button button = new Button(buttonLabel);
        button.addClassName("primary-action");
        button.addClickListener(event -> UI.getCurrent().navigate(target));
        card.add(title, copy, button);
        return card;
    }

    private boolean hasRole(Authentication authentication, String role) {
        return authentication.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_" + role));
    }

    @Override
    public String getPageTitle() {
        return I18n.t("home.title");
    }
}
