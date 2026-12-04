package com.kiefer.arzttermin.ui;

import com.kiefer.arzttermin.service.PracticeOnboardingException;
import com.kiefer.arzttermin.service.PracticeOnboardingService;
import com.kiefer.arzttermin.service.PracticeOnboardingService.EmployeeView;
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
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.textfield.EmailField;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.HasDynamicTitle;
import com.vaadin.flow.router.Route;
import jakarta.annotation.security.RolesAllowed;
import org.springframework.security.access.AccessDeniedException;

@Route(value = "practice/team", layout = MainLayout.class)
@RolesAllowed("PRACTICE")
@CssImport("./themes/terminfinder/views/workspaces.css")
public class PracticeTeamView extends Composite<Div> implements BeforeEnterObserver, HasDynamicTitle {

    private final PracticeOnboardingService onboarding;
    private final Div list = new Div();
    private final Div status = new Div();
    private final EmailField email = new EmailField(I18n.t("practice.team.email"));

    public PracticeTeamView(PracticeOnboardingService onboarding) {
        this.onboarding = onboarding;
        Div page = getContent();
        page.addClassNames("content-page", "workspace-page", "practice-account-page");

        Button invite = new Button(I18n.t("practice.team.invite"), event -> invite());
        invite.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        email.setRequiredIndicatorVisible(true);
        email.setMaxLength(100);
        email.getElement().setAttribute("autocomplete", "off");

        Div actions = new Div(email, invite);
        actions.addClassName("practice-account-actions");
        Div invitation = new Div(new H2(I18n.t("practice.team.invite_heading")),
                new Paragraph(I18n.t("practice.team.invite_help")), actions);
        invitation.addClassName("workspace-card");

        Div team = new Div(new H2(I18n.t("practice.team.members")), list);
        team.addClassName("workspace-card");
        list.addClassName("practice-account-list");
        status.getElement().setAttribute("role", "status");
        status.getElement().setAttribute("aria-atomic", "true");
        page.add(new H1(I18n.t("practice.team.title")), invitation, status, team);
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        if (!onboarding.canManageEmployees()) {
            event.forwardTo("practice");
            return;
        }
        refresh();
    }

    private void refresh() {
        list.removeAll();
        onboarding.listEmployees().forEach(member -> list.add(memberRow(member)));
    }

    private Div memberRow(EmployeeView member) {
        Span identity = new Span(member.name() == null || member.name().isBlank()
                ? member.email() : member.name() + " · " + member.email());
        identity.addClassName("practice-account-identity");
        Div details = new Div(identity, new Span(I18n.t(member.administrator()
                ? "practice.team.admin" : "practice.team.employee") + " · "
                + I18n.t("practice.team.status." + member.status())));
        details.addClassName("practice-account-member");

        Div buttons = new Div();
        buttons.addClassName("practice-account-actions");
        if (!member.administrator()) {
            switch (member.status()) {
                case "INVITED", "EXPIRED" -> buttons.add(
                        new Button(I18n.t("practice.team.resend"), event -> runAction(
                                () -> onboarding.resendInvitation(member.id()), "practice.team.sent")),
                        new Button(I18n.t("practice.team.withdraw"), event -> confirmRevoke(member)));
                case "ACTIVE" -> buttons.add(new Button(I18n.t("practice.team.revoke"),
                        event -> confirmRevoke(member)));
                case "REVOKED" -> buttons.add(new Button(I18n.t("practice.team.reinvite"), event -> runAction(
                        () -> onboarding.inviteEmployee(member.email()), "practice.team.sent")));
                default -> { }
            }
        }
        Div row = new Div(details, buttons);
        row.addClassName("practice-account-row");
        return row;
    }

    private void invite() {
        if (email.isInvalid() || email.isEmpty()) {
            email.setErrorMessage(I18n.t("practice.team.invalid_email"));
            email.setInvalid(true);
            email.focus();
            return;
        }
        runAction(() -> {
            onboarding.inviteEmployee(email.getValue());
            email.clear();
        }, "practice.team.sent");
    }

    private void confirmRevoke(EmployeeView member) {
        ConfirmDialog dialog = new ConfirmDialog();
        dialog.setHeader(I18n.t("practice.team.revoke"));
        dialog.setText(I18n.t("practice.team.revoke_confirm", member.email()));
        dialog.setCancelable(true);
        dialog.setCancelText(I18n.t("practice.account.cancel"));
        dialog.setConfirmText(I18n.t("practice.team.revoke"));
        dialog.setConfirmButtonTheme("error primary");
        dialog.addConfirmListener(event -> runAction(
                () -> onboarding.revokeEmployee(member.id()), "practice.team.revoked"));
        dialog.open();
    }

    private void runAction(Runnable action, String successKey) {
        try {
            action.run();
            refresh();
            status.setText(I18n.t(successKey));
        } catch (PracticeOnboardingException exception) {
            status.setText(I18n.t("onboarding.error." + exception.getCode()));
        } catch (AccessDeniedException exception) {
            list.removeAll();
            status.setText(I18n.t("practice.account.denied"));
        }
    }

    @Override
    public String getPageTitle() {
        return I18n.t("practice.team.title") + " | " + BrandLogo.NAME;
    }
}
