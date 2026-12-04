package com.kiefer.arzttermin.ui;

import com.kiefer.arzttermin.service.PracticeOnboardingException;
import com.kiefer.arzttermin.service.PracticeOnboardingService;
import com.kiefer.arzttermin.service.PracticeOnboardingService.ApplicationView;
import com.kiefer.arzttermin.ui.i18n.I18n;
import com.vaadin.flow.component.Composite;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.dependency.CssImport;
import com.vaadin.flow.component.confirmdialog.ConfirmDialog;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.HasDynamicTitle;
import com.vaadin.flow.router.Route;
import jakarta.annotation.security.RolesAllowed;

@Route(value = "staff/praxisfreigaben", layout = MainLayout.class)
@RolesAllowed("STAFF")
@CssImport("./themes/terminfinder/views/workspaces.css")
public class PracticeReviewView extends Composite<Div> implements BeforeEnterObserver, HasDynamicTitle {

    private final PracticeOnboardingService onboarding;
    private final Div requests = new Div();
    private final Div status = new Div();

    public PracticeReviewView(PracticeOnboardingService onboarding) {
        this.onboarding = onboarding;
        Div page = getContent();
        page.addClassNames("content-page", "workspace-page", "practice-account-page");
        Button refresh = new Button(I18n.t("practice.review.refresh"), event -> refresh());
        Div heading = new Div(new H1(I18n.t("practice.review.title")), refresh);
        heading.addClassName("practice-account-row");
        requests.addClassName("practice-account-list");
        status.getElement().setAttribute("role", "status");
        status.getElement().setAttribute("aria-atomic", "true");
        page.add(heading, new Paragraph(I18n.t("practice.review.intro")), status, requests);
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        refresh();
    }

    private void refresh() {
        requests.removeAll();
        var applications = onboarding.pendingApplications();
        if (applications.isEmpty()) {
            requests.add(new Paragraph(I18n.t("practice.review.empty")));
            return;
        }
        applications.forEach(application -> requests.add(requestCard(application)));
    }

    private Div requestCard(ApplicationView application) {
        Button approve = new Button(I18n.t("practice.review.approve"), event -> review(application, true));
        approve.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        Button reject = new Button(I18n.t("practice.review.reject"), event -> review(application, false));
        Div actions = new Div(approve, reject);
        actions.addClassName("practice-account-actions");
        Div card = new Div(new H2(application.practiceName()),
                new Paragraph(application.street() + ", " + application.postalCode() + " " + application.city()),
                new Paragraph(I18n.t("practice.review.submitted_phone", application.practicePhone())),
                new Paragraph(I18n.t("practice.review.contact", application.applicantName(),
                        application.applicantRole(), application.email())),
                new Paragraph(UiFormat.dateTime(application.submittedAt())), actions);
        card.addClassName("workspace-card");
        return card;
    }

    private void review(ApplicationView application, boolean approve) {
        String action = approve ? "practice.review.approve" : "practice.review.reject";
        ConfirmDialog dialog = new ConfirmDialog();
        dialog.setHeader(I18n.t(action));
        dialog.setText(I18n.t(action + "_confirm", application.practiceName(), application.applicantName()));
        dialog.setCancelable(true);
        dialog.setCancelText(I18n.t("practice.account.cancel"));
        dialog.setConfirmText(I18n.t(action));
        if (!approve) {
            dialog.setConfirmButtonTheme("error primary");
        }
        dialog.addConfirmListener(event -> {
            try {
                if (approve) {
                    onboarding.approve(application.id());
                } else {
                    onboarding.reject(application.id());
                }
                status.setText(I18n.t(action + "_success"));
            } catch (PracticeOnboardingException exception) {
                status.setText(I18n.t("onboarding.error." + exception.getCode()));
            }
            refresh();
        });
        dialog.open();
    }

    @Override
    public String getPageTitle() {
        return I18n.t("practice.review.title") + " | " + BrandLogo.NAME;
    }
}
