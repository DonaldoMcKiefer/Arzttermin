package com.kiefer.arzttermin.ui;

import com.kiefer.arzttermin.domain.ContactChannel;
import com.kiefer.arzttermin.domain.ContactResponse;
import com.kiefer.arzttermin.domain.PvsIntegrationMode;
import com.kiefer.arzttermin.domain.PvsIntegrationStatus;
import com.kiefer.arzttermin.domain.PvsProvider;
import com.kiefer.arzttermin.domain.PvsSyncRunStatus;
import com.kiefer.arzttermin.service.PortalException;
import com.kiefer.arzttermin.service.PortalWorkflowService;
import com.kiefer.arzttermin.service.SessionAuditService;
import com.kiefer.arzttermin.service.dto.ContactCommand;
import com.kiefer.arzttermin.service.dto.PortalViews;
import com.kiefer.arzttermin.service.dto.SessionAuditView;
import com.kiefer.arzttermin.service.pvs.PvsIntegrationService;
import com.kiefer.arzttermin.service.pvs.dto.PvsIntegrationAdminView;
import com.kiefer.arzttermin.service.pvs.dto.PvsSyncReceipt;
import com.kiefer.arzttermin.ui.component.StatusBadge;
import com.kiefer.arzttermin.ui.i18n.I18n;
import com.vaadin.flow.component.Composite;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.dependency.CssImport;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.*;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.component.tabs.Tab;
import com.vaadin.flow.component.tabs.Tabs;
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.component.timepicker.TimePicker;
import com.vaadin.flow.data.renderer.ComponentRenderer;
import com.vaadin.flow.router.HasDynamicTitle;
import com.vaadin.flow.router.Route;
import jakarta.annotation.security.RolesAllowed;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

@Route(value = "staff", layout = MainLayout.class)
@RolesAllowed("STAFF")
@CssImport("./themes/terminfinder/views/workspaces.css")
public class StaffView extends Composite<Div> implements HasDynamicTitle {

    private static final int SESSION_PAGE_SIZE = 20;
    private static final int PVS_PAGE_SIZE = 20;

    private final PortalWorkflowService service;
    private final SessionAuditService sessionAuditService;
    private final PvsIntegrationService pvsIntegrationService;
    private final Grid<PortalViews.StaffDemandView> demandGrid =
            new Grid<>(PortalViews.StaffDemandView.class, false);
    private final Grid<PortalViews.StaffRequestView> grid = new Grid<>(PortalViews.StaffRequestView.class, false);
    private final Grid<SessionAuditView> sessionGrid = new Grid<>(SessionAuditView.class, false);
    private final Grid<PvsIntegrationAdminView> pvsIntegrationGrid =
            new Grid<>(PvsIntegrationAdminView.class, false);
    private final Div detail = new Div();
    private final Div searchWorkspace = new Div();
    private final Div sessionWorkspace = new Div();
    private final Div pvsWorkspace = new Div();
    private final Div sessionEmptyState = new Div();
    private final Div sessionPagination = new Div();
    private final Span sessionPageLabel = new Span();
    private final Button previousSessionPage = new Button();
    private final Button nextSessionPage = new Button();
    private final Div pvsEmptyState = new Div();
    private final Div pvsPagination = new Div();
    private final Span pvsPageLabel = new Span();
    private final Button previousPvsPage = new Button();
    private final Button nextPvsPage = new Button();
    private UUID selectedRequestId;
    private int sessionPageIndex;
    private int pvsPageIndex;

    public StaffView(
            PortalWorkflowService service,
            SessionAuditService sessionAuditService,
            PvsIntegrationService pvsIntegrationService) {
        this.service = service;
        this.sessionAuditService = sessionAuditService;
        this.pvsIntegrationService = pvsIntegrationService;
        Div page = getContent();
        page.addClassNames("content-page", "workspace-page");
        detail.addClassName("workspace-detail");
        configureDemandGrid();
        configureGrid();
        configureSessionGrid();
        configurePvsIntegrationGrid();
        searchWorkspace.addClassName("staff-tab-content");
        searchWorkspace.add(demandCockpit(), worklist(), detail);
        sessionWorkspace.addClassName("staff-tab-content");
        sessionWorkspace.add(sessionLog());
        sessionWorkspace.setVisible(false);
        pvsWorkspace.addClassName("staff-tab-content");
        pvsWorkspace.add(pvsIntegrationManagement());
        pvsWorkspace.setVisible(false);
        page.add(header(), workspaceTabs(), searchWorkspace, sessionWorkspace, pvsWorkspace);
        refresh();
    }

    @Override
    public String getPageTitle() {
        return I18n.t("staff.page.title");
    }

    private Div header() {
        Div header = new Div();
        header.addClassName("workspace-header");
        Div copy = new Div(new Div(I18n.t("staff.header.eyebrow")), new H1(I18n.t("staff.header.title")),
                new Paragraph(I18n.t("staff.header.intro")));
        copy.getComponentAt(0).addClassName("eyebrow");
        copy.getComponentAt(2).addClassName("page-lead");
        header.add(copy);
        return header;
    }

    private Tabs workspaceTabs() {
        Tab searches = new Tab(I18n.t("staff.tabs.searches"));
        Tab sessions = new Tab(I18n.t("staff.tabs.sessions"));
        Tab pvsIntegrations = new Tab(I18n.t("staff.tabs.pvs"));
        Tabs tabs = new Tabs(searches, sessions, pvsIntegrations);
        tabs.addClassName("staff-workspace-tabs");
        tabs.setWidthFull();
        tabs.addSelectedChangeListener(event -> {
            boolean showSessions = event.getSelectedTab() == sessions;
            boolean showPvsIntegrations = event.getSelectedTab() == pvsIntegrations;
            searchWorkspace.setVisible(!showSessions && !showPvsIntegrations);
            sessionWorkspace.setVisible(showSessions);
            pvsWorkspace.setVisible(showPvsIntegrations);
            if (showSessions) {
                sessionPageIndex = 0;
                refreshSessions();
            } else if (showPvsIntegrations) {
                pvsPageIndex = 0;
                refreshPvsIntegrations();
            }
        });
        return tabs;
    }

    private Div demandCockpit() {
        Div panel = new Div(new H2(I18n.t("staff.demand.title")),
                new Paragraph(I18n.t("staff.demand.intro")), demandGrid);
        panel.addClassNames("workspace-card", "demand-cockpit");
        panel.getComponentAt(1).addClassName("muted");
        return panel;
    }

    private void configureDemandGrid() {
        demandGrid.addColumn(demand -> UiFormat.specialty(demand.specialty()))
                .setHeader(I18n.t("staff.demand.column.specialty")).setAutoWidth(true).setFlexGrow(1);
        demandGrid.addColumn(demand -> UiFormat.appointmentType(demand.appointmentType()))
                .setHeader(I18n.t("staff.demand.column.appointmentType")).setAutoWidth(true).setFlexGrow(1);
        demandGrid.addColumn(demand -> demand.postalCode() + " " + demand.location())
                .setHeader(I18n.t("staff.demand.column.location")).setAutoWidth(true).setFlexGrow(1);
        demandGrid.addColumn(PortalViews.StaffDemandView::patientCount)
                .setHeader(I18n.t("staff.demand.column.patients")).setAutoWidth(true).setFlexGrow(0);
        demandGrid.addColumn(PortalViews.StaffDemandView::shortNoticePatientCount)
                .setHeader(I18n.t("staff.demand.column.shortNotice")).setAutoWidth(true).setFlexGrow(0);
        demandGrid.addColumn(demand -> UiFormat.dateTime(demand.oldestRequestAt()))
                .setHeader(I18n.t("staff.demand.column.oldest")).setAutoWidth(true).setFlexGrow(0);
        demandGrid.setAllRowsVisible(true);
        demandGrid.addClassName("workspace-grid");
    }

    private Div worklist() {
        Div panel = new Div(new H2(I18n.t("staff.worklist.title")),
                new Paragraph(I18n.t("staff.worklist.intro")), grid);
        panel.addClassName("workspace-card");
        panel.getComponentAt(1).addClassName("muted");
        return panel;
    }

    private void configureGrid() {
        grid.addColumn(PortalViews.StaffRequestView::patientDisplayName).setHeader(I18n.t("staff.column.patient")).setAutoWidth(true);
        grid.addColumn(item -> UiFormat.specialty(item.specialty())).setHeader(I18n.t("staff.column.specialty")).setAutoWidth(true);
        grid.addColumn(item -> UiFormat.appointmentType(item.appointmentType())).setHeader(I18n.t("staff.column.appointmentType")).setAutoWidth(true);
        grid.addColumn(PortalViews.StaffRequestView::location).setHeader(I18n.t("staff.column.location")).setAutoWidth(true);
        grid.addColumn(item -> item.treatmentLanguage() == null
                        ? I18n.t("staff.language.noPreference") : UiFormat.language(item.treatmentLanguage()))
                .setHeader(I18n.t("staff.column.language")).setAutoWidth(true);
        grid.addColumn(item -> UiFormat.date(item.neededBy())).setHeader(I18n.t("staff.column.neededBy")).setAutoWidth(true);
        grid.addColumn(new ComponentRenderer<>(item -> StatusBadge.of(
                UiFormat.personalStatus(item.personalSearchStatus()), statusTone(item))))
                .setHeader(I18n.t("staff.column.status")).setAutoWidth(true);
        grid.addColumn(new ComponentRenderer<>(item -> {
            Button open = new Button(I18n.t("staff.column.open"), event -> select(item.requestId()));
            open.addThemeVariants(ButtonVariant.LUMO_TERTIARY_INLINE);
            return open;
        })).setHeader("").setAutoWidth(true);
        grid.setAllRowsVisible(true);
        grid.addClassName("workspace-grid");
    }

    private Div sessionLog() {
        Button refresh = new Button(
                I18n.t("staff.sessions.refresh"),
                VaadinIcon.REFRESH.create(),
                event -> refreshSessions());
        refresh.addThemeVariants(ButtonVariant.LUMO_TERTIARY);

        Div copy = new Div(
                new H2(I18n.t("staff.sessions.title")),
                new Paragraph(I18n.t("staff.sessions.intro")));
        copy.getComponentAt(1).addClassName("muted");
        Div heading = new Div(copy, refresh);
        heading.addClassName("panel-heading");

        sessionEmptyState.add(
                VaadinIcon.CLOCK.create(),
                new Div(
                        strong(I18n.t("staff.sessions.empty.title")),
                        new Paragraph(I18n.t("staff.sessions.empty.body"))));
        sessionEmptyState.addClassName("empty-state");
        sessionEmptyState.setVisible(false);

        previousSessionPage.setText(I18n.t("staff.sessions.pagination.previous"));
        previousSessionPage.addClassName("session-page-previous");
        previousSessionPage.addClickListener(event -> changeSessionPage(-1));
        previousSessionPage.addThemeVariants(ButtonVariant.LUMO_TERTIARY);
        nextSessionPage.setText(I18n.t("staff.sessions.pagination.next"));
        nextSessionPage.addClassName("session-page-next");
        nextSessionPage.addClickListener(event -> changeSessionPage(1));
        nextSessionPage.addThemeVariants(ButtonVariant.LUMO_TERTIARY);
        sessionPagination.add(previousSessionPage, sessionPageLabel, nextSessionPage);
        sessionPageLabel.addClassName("session-page-label");
        sessionPagination.addClassName("session-pagination");
        sessionPagination.setVisible(false);

        Div panel = new Div(heading, sessionGrid, sessionEmptyState, sessionPagination);
        panel.addClassNames("workspace-card", "session-audit-card");
        return panel;
    }

    private void configureSessionGrid() {
        sessionGrid.addColumn(item -> item.username() == null
                        ? I18n.t("staff.sessions.user.anonymous") : item.username())
                .setHeader(I18n.t("staff.sessions.column.user"))
                .setAutoWidth(true)
                .setFlexGrow(1);
        sessionGrid.addColumn(item -> UiFormat.dateTime(item.startedAt()))
                .setHeader(I18n.t("staff.sessions.column.started"))
                .setAutoWidth(true)
                .setFlexGrow(0);
        sessionGrid.addColumn(item -> UiFormat.dateTime(item.authenticatedAt()))
                .setHeader(I18n.t("staff.sessions.column.authenticated"))
                .setAutoWidth(true)
                .setFlexGrow(0);
        sessionGrid.addColumn(item -> UiFormat.dateTime(item.lastSeenAt()))
                .setHeader(I18n.t("staff.sessions.column.lastSeen"))
                .setAutoWidth(true)
                .setFlexGrow(0);
        sessionGrid.addColumn(item -> UiFormat.dateTime(item.endedAt()))
                .setHeader(I18n.t("staff.sessions.column.ended"))
                .setAutoWidth(true)
                .setFlexGrow(0);
        sessionGrid.addColumn(new ComponentRenderer<>(item -> {
            boolean active = item.status() == SessionAuditView.Status.OPEN;
            return StatusBadge.of(
                    I18n.t(active
                            ? "staff.sessions.status.active"
                            : "staff.sessions.status.ended"),
                    active ? StatusBadge.Tone.SUCCESS : StatusBadge.Tone.NEUTRAL);
        })).setHeader(I18n.t("staff.sessions.column.status"))
                .setAutoWidth(true)
                .setFlexGrow(0);
        sessionGrid.addClassNames("workspace-grid", "session-audit-grid");
        sessionGrid.setPageSize(SESSION_PAGE_SIZE);
        sessionGrid.getElement().setAttribute("aria-label", I18n.t("staff.sessions.title"));
    }

    private Div pvsIntegrationManagement() {
        Button refresh = new Button(
                I18n.t("staff.pvs.refresh"),
                VaadinIcon.REFRESH.create(),
                event -> refreshPvsIntegrations());
        refresh.addClassName("pvs-admin-refresh");
        refresh.addThemeVariants(ButtonVariant.LUMO_TERTIARY);

        Div copy = new Div(
                new H2(I18n.t("staff.pvs.title")),
                new Paragraph(I18n.t("staff.pvs.intro")));
        copy.getComponentAt(1).addClassName("muted");
        Div heading = new Div(copy, refresh);
        heading.addClassName("panel-heading");

        pvsEmptyState.add(
                VaadinIcon.EXCHANGE.create(),
                new Div(
                        strong(I18n.t("staff.pvs.empty.title")),
                        new Paragraph(I18n.t("staff.pvs.empty.body"))));
        pvsEmptyState.addClassName("empty-state");
        pvsEmptyState.setVisible(false);

        previousPvsPage.setText(I18n.t("staff.pvs.pagination.previous"));
        previousPvsPage.addClassName("pvs-page-previous");
        previousPvsPage.addClickListener(event -> changePvsPage(-1));
        previousPvsPage.addThemeVariants(ButtonVariant.LUMO_TERTIARY);
        nextPvsPage.setText(I18n.t("staff.pvs.pagination.next"));
        nextPvsPage.addClassName("pvs-page-next");
        nextPvsPage.addClickListener(event -> changePvsPage(1));
        nextPvsPage.addThemeVariants(ButtonVariant.LUMO_TERTIARY);
        pvsPageLabel.addClassName("pvs-page-label");
        pvsPagination.add(previousPvsPage, pvsPageLabel, nextPvsPage);
        pvsPagination.addClassNames("session-pagination", "pvs-admin-pagination");
        previousPvsPage.addClassName("session-page-previous");
        nextPvsPage.addClassName("session-page-next");
        pvsPageLabel.addClassName("session-page-label");
        pvsPagination.setVisible(false);

        Div panel = new Div(heading, pvsIntegrationGrid, pvsEmptyState, pvsPagination);
        panel.addClassNames("workspace-card", "pvs-admin-card");
        return panel;
    }

    private void configurePvsIntegrationGrid() {
        pvsIntegrationGrid.addColumn(new ComponentRenderer<>(item -> {
            Div practice = new Div(strong(item.practiceName()), new Span(item.practiceUsername()));
            practice.getComponentAt(1).addClassName("muted");
            return practice;
        })).setHeader(I18n.t("staff.pvs.column.practice")).setAutoWidth(true).setFlexGrow(1);
        pvsIntegrationGrid.addColumn(item -> pvsProviderLabel(item.provider()))
                .setHeader(I18n.t("staff.pvs.column.provider")).setAutoWidth(true).setFlexGrow(0);
        pvsIntegrationGrid.addColumn(item -> pvsModeLabel(item.mode()))
                .setHeader(I18n.t("staff.pvs.column.mode")).setAutoWidth(true).setFlexGrow(0);
        pvsIntegrationGrid.addColumn(new ComponentRenderer<>(item -> pvsStatusBadge(item.status())))
                .setHeader(I18n.t("staff.pvs.column.status")).setAutoWidth(true).setFlexGrow(0);
        pvsIntegrationGrid.addColumn(item -> UiFormat.dateTime(item.requestedAt()))
                .setHeader(I18n.t("staff.pvs.column.requested")).setAutoWidth(true).setFlexGrow(0);
        pvsIntegrationGrid.addColumn(item -> UiFormat.dateTime(item.activatedAt()))
                .setHeader(I18n.t("staff.pvs.column.activated")).setAutoWidth(true).setFlexGrow(0);
        pvsIntegrationGrid.addColumn(new ComponentRenderer<>(this::pvsLastSync))
                .setHeader(I18n.t("staff.pvs.column.lastSync")).setAutoWidth(true).setFlexGrow(0);
        pvsIntegrationGrid.addColumn(new ComponentRenderer<>(this::pvsIntegrationActions))
                .setHeader(I18n.t("staff.pvs.column.actions")).setAutoWidth(true).setFlexGrow(0);
        pvsIntegrationGrid.addClassNames("workspace-grid", "pvs-admin-grid");
        pvsIntegrationGrid.setPageSize(PVS_PAGE_SIZE);
        pvsIntegrationGrid.getElement().setAttribute("aria-label", I18n.t("staff.pvs.title"));
    }

    private Div pvsLastSync(PvsIntegrationAdminView integration) {
        Div content = new Div();
        content.addClassName("pvs-last-sync");
        if (integration.lastSyncAt() == null) {
            content.add(new Span(I18n.t("staff.pvs.lastSync.never")));
            return content;
        }
        content.add(new Span(UiFormat.dateTime(integration.lastSyncAt())));
        if (integration.lastSyncStatus() != null) {
            content.add(pvsSyncStatusBadge(integration.lastSyncStatus()));
        }
        if (integration.lastSyncMessage() != null && !integration.lastSyncMessage().isBlank()) {
            Span message = new Span(integration.lastSyncMessage());
            message.addClassName("pvs-last-sync-message");
            message.getElement().setAttribute("title", integration.lastSyncMessage());
            content.add(message);
        }
        return content;
    }

    Div pvsIntegrationActions(PvsIntegrationAdminView integration) {
        Div actions = new Div();
        actions.addClassName("pvs-admin-actions");
        if (integration.canActivate()) {
            Button activate = new Button(
                    I18n.t("staff.pvs.action.activate"),
                    event -> openPvsActivationDialog(integration));
            activate.addClassName("pvs-activate-integration");
            activate.setAriaLabel(I18n.t(
                    "staff.pvs.action.activateAria", integration.practiceName()));
            activate.addThemeVariants(ButtonVariant.LUMO_PRIMARY, ButtonVariant.LUMO_SMALL);
            actions.add(activate);
        }
        if (integration.canSynchronize()) {
            Button synchronize = new Button(
                    I18n.t("staff.pvs.action.sync"),
                    VaadinIcon.REFRESH.create(),
                    event -> synchronizePvsIntegration(integration.id()));
            synchronize.addClassName("pvs-sync-integration");
            synchronize.setAriaLabel(I18n.t(
                    "staff.pvs.action.syncAria", integration.practiceName()));
            synchronize.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_SMALL);
            actions.add(synchronize);
        }
        if (integration.canSwitchToLive()) {
            Button switchToLive = new Button(
                    I18n.t("staff.pvs.action.switchToLive"),
                    VaadinIcon.POWER_OFF.create(),
                    event -> openPvsLiveSwitchDialog(integration));
            switchToLive.addClassName("pvs-switch-live");
            switchToLive.setAriaLabel(I18n.t(
                    "staff.pvs.action.switchToLiveAria", integration.practiceName()));
            switchToLive.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_SMALL);
            actions.add(switchToLive);
        }
        if (actions.getChildren().findAny().isEmpty()) {
            actions.add(new Span("–"));
        }
        return actions;
    }

    Dialog openPvsActivationDialog(PvsIntegrationAdminView integration) {
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle(I18n.t("staff.pvs.activate.title"));
        dialog.setWidth("min(38rem, calc(100vw - 2rem))");
        Paragraph body = new Paragraph(I18n.t("staff.pvs.activate.body", integration.practiceName()));
        body.addClassName("dialog-intro");
        Div security = new Div(
                VaadinIcon.LOCK.create(),
                new Paragraph(I18n.t("staff.pvs.activate.security")));
        security.addClassName("notice-card");
        dialog.add(body, security);

        TextField externalReference = null;
        if (integration.mode() == PvsIntegrationMode.LIVE) {
            externalReference = new TextField(I18n.t("staff.pvs.activate.reference"));
            externalReference.setHelperText(I18n.t("staff.pvs.activate.reference.helper"));
            externalReference.setRequiredIndicatorVisible(true);
            externalReference.setMaxLength(160);
            externalReference.setWidthFull();
            externalReference.addClassName("pvs-external-reference");
            if (integration.externalPracticeReference() != null) {
                externalReference.setValue(integration.externalPracticeReference());
            }
            dialog.add(externalReference);
        }

        TextField referenceField = externalReference;
        Button cancel = new Button(I18n.t("staff.pvs.activate.cancel"), event -> dialog.close());
        Button activate = new Button(I18n.t("staff.pvs.activate.confirm"), event -> {
            String reference = referenceField == null ? null : referenceField.getValue();
            if (referenceField != null && (reference == null || reference.isBlank())) {
                referenceField.setInvalid(true);
                referenceField.setErrorMessage(I18n.t("staff.pvs.activate.reference.required"));
                referenceField.focus();
                return;
            }
            if (activatePvsIntegration(integration, reference)) {
                dialog.close();
            }
        });
        activate.addClassName("pvs-confirm-activation");
        activate.setAriaLabel(I18n.t(
                "staff.pvs.action.activateAria", integration.practiceName()));
        activate.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        dialog.getFooter().add(cancel, activate);
        dialog.open();
        if (referenceField != null) {
            referenceField.focus();
        }
        return dialog;
    }

    Dialog openPvsLiveSwitchDialog(PvsIntegrationAdminView integration) {
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle(I18n.t("staff.pvs.switchToLive.title"));
        dialog.setWidth("min(38rem, calc(100vw - 2rem))");
        Paragraph body = new Paragraph(I18n.t(
                "staff.pvs.switchToLive.body", integration.practiceName()));
        body.addClassName("dialog-intro");
        Div security = new Div(
                VaadinIcon.LOCK.create(),
                new Paragraph(I18n.t("staff.pvs.activate.security")));
        security.addClassName("notice-card");
        TextField externalReference = new TextField(I18n.t("staff.pvs.activate.reference"));
        externalReference.setHelperText(I18n.t("staff.pvs.activate.reference.helper"));
        externalReference.setRequiredIndicatorVisible(true);
        externalReference.setMaxLength(160);
        externalReference.setWidthFull();
        externalReference.addClassName("pvs-external-reference");
        dialog.add(body, security, externalReference);

        Button cancel = new Button(I18n.t("staff.pvs.activate.cancel"), event -> dialog.close());
        Button confirm = new Button(I18n.t("staff.pvs.switchToLive.confirm"), event -> {
            String reference = externalReference.getValue();
            if (reference == null || reference.isBlank()) {
                externalReference.setInvalid(true);
                externalReference.setErrorMessage(I18n.t("staff.pvs.activate.reference.required"));
                externalReference.focus();
                return;
            }
            if (switchPvsIntegrationToLive(integration.id(), reference)) {
                dialog.close();
            }
        });
        confirm.addClassName("pvs-confirm-live-switch");
        confirm.setAriaLabel(I18n.t(
                "staff.pvs.action.switchToLiveAria", integration.practiceName()));
        confirm.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        dialog.getFooter().add(cancel, confirm);
        dialog.open();
        externalReference.focus();
        return dialog;
    }

    boolean activatePvsIntegration(PvsIntegrationAdminView integration, String externalReference) {
        try {
            if (integration.mode() == PvsIntegrationMode.LIVE) {
                pvsIntegrationService.activate(integration.id(), externalReference);
            } else {
                pvsIntegrationService.activate(integration.id());
            }
            refreshPvsIntegrations();
            success(I18n.t("staff.pvs.activate.success"));
            return true;
        } catch (RuntimeException exception) {
            error(I18n.userMessage(exception));
            return false;
        }
    }

    boolean switchPvsIntegrationToLive(UUID integrationId, String externalReference) {
        try {
            pvsIntegrationService.switchToLive(integrationId, externalReference);
            refreshPvsIntegrations();
            success(I18n.t("staff.pvs.switchToLive.success"));
            return true;
        } catch (RuntimeException exception) {
            error(I18n.userMessage(exception));
            return false;
        }
    }

    boolean synchronizePvsIntegration(UUID integrationId) {
        try {
            PvsSyncReceipt receipt = pvsIntegrationService.synchronize(integrationId);
            refreshPvsIntegrations();
            if (receipt.status() == PvsSyncRunStatus.SUCCEEDED) {
                success(I18n.t("staff.pvs.sync.success"));
                return true;
            } else {
                error(I18n.t("staff.pvs.sync.failed"));
                return false;
            }
        } catch (RuntimeException exception) {
            error(I18n.userMessage(exception));
            return false;
        }
    }

    private void refreshPvsIntegrations() {
        try {
            Page<PvsIntegrationAdminView> integrations = pvsIntegrationService.findIntegrations(
                    PageRequest.of(pvsPageIndex, PVS_PAGE_SIZE));
            if (pvsPageIndex > 0 && integrations.getTotalPages() <= pvsPageIndex) {
                pvsPageIndex = Math.max(0, integrations.getTotalPages() - 1);
                integrations = pvsIntegrationService.findIntegrations(
                        PageRequest.of(pvsPageIndex, PVS_PAGE_SIZE));
            }
            pvsIntegrationGrid.setItems(integrations.getContent());
            boolean empty = integrations.getTotalElements() == 0;
            pvsIntegrationGrid.setVisible(!empty);
            pvsEmptyState.setVisible(empty);
            pvsPagination.setVisible(!empty);
            int totalPages = Math.max(1, integrations.getTotalPages());
            pvsPageLabel.setText(I18n.t(
                    "staff.pvs.pagination",
                    pvsPageIndex + 1,
                    totalPages,
                    integrations.getTotalElements()));
            previousPvsPage.setEnabled(integrations.hasPrevious());
            nextPvsPage.setEnabled(integrations.hasNext());
        } catch (RuntimeException exception) {
            error(I18n.userMessage(exception));
        }
    }

    private void changePvsPage(int delta) {
        pvsPageIndex = Math.max(0, pvsPageIndex + delta);
        refreshPvsIntegrations();
    }

    private String pvsProviderLabel(PvsProvider provider) {
        return I18n.t(provider == PvsProvider.MEDATIXX_HEALTHHUB
                ? "staff.pvs.provider.medatixx"
                : "staff.pvs.provider.tomedo");
    }

    private String pvsModeLabel(PvsIntegrationMode mode) {
        return I18n.t(mode == PvsIntegrationMode.SIMULATION
                ? "staff.pvs.mode.simulation"
                : "staff.pvs.mode.live");
    }

    private StatusBadge pvsStatusBadge(PvsIntegrationStatus status) {
        return switch (status) {
            case PENDING_APPROVAL -> StatusBadge.of(
                    I18n.t("staff.pvs.status.pending"), StatusBadge.Tone.WARNING);
            case ACTIVE -> StatusBadge.of(
                    I18n.t("staff.pvs.status.active"), StatusBadge.Tone.SUCCESS);
            case SUSPENDED -> StatusBadge.of(
                    I18n.t("staff.pvs.status.suspended"), StatusBadge.Tone.NEUTRAL);
        };
    }

    private StatusBadge pvsSyncStatusBadge(PvsSyncRunStatus status) {
        return switch (status) {
            case RUNNING -> StatusBadge.of(
                    I18n.t("staff.pvs.syncStatus.running"), StatusBadge.Tone.INFO);
            case SUCCEEDED -> StatusBadge.of(
                    I18n.t("staff.pvs.syncStatus.succeeded"), StatusBadge.Tone.SUCCESS);
            case FAILED -> StatusBadge.of(
                    I18n.t("staff.pvs.syncStatus.failed"), StatusBadge.Tone.DANGER);
        };
    }

    private void refresh() {
        demandGrid.setItems(service.staffDemandCockpit());
        List<PortalViews.StaffRequestView> items = service.personalSearchWorklist();
        grid.setItems(items);
        if (selectedRequestId != null) {
            items.stream().filter(item -> item.requestId().equals(selectedRequestId)).findFirst()
                    .ifPresentOrElse(this::renderDetail, () -> detail.removeAll());
        }
    }

    private void refreshSessions() {
        try {
            Page<SessionAuditView> sessions = sessionAuditService.findSessions(
                    PageRequest.of(sessionPageIndex, SESSION_PAGE_SIZE));
            if (sessionPageIndex > 0 && sessions.getTotalPages() <= sessionPageIndex) {
                sessionPageIndex = Math.max(0, sessions.getTotalPages() - 1);
                sessions = sessionAuditService.findSessions(
                        PageRequest.of(sessionPageIndex, SESSION_PAGE_SIZE));
            }
            sessionGrid.setItems(sessions.getContent());
            boolean empty = sessions.getTotalElements() == 0;
            sessionGrid.setVisible(!empty);
            sessionEmptyState.setVisible(empty);
            sessionPagination.setVisible(!empty);
            int totalPages = Math.max(1, sessions.getTotalPages());
            sessionPageLabel.setText(I18n.t(
                    "staff.sessions.pagination",
                    sessionPageIndex + 1,
                    totalPages,
                    sessions.getTotalElements()));
            previousSessionPage.setEnabled(sessions.hasPrevious());
            nextSessionPage.setEnabled(sessions.hasNext());
        } catch (RuntimeException exception) {
            error(I18n.userMessage(exception));
        }
    }

    private void changeSessionPage(int delta) {
        sessionPageIndex = Math.max(0, sessionPageIndex + delta);
        refreshSessions();
    }

    private void select(UUID requestId) {
        selectedRequestId = requestId;
        service.personalSearchWorklist().stream().filter(item -> item.requestId().equals(requestId)).findFirst()
                .ifPresent(this::renderDetail);
    }

    private void renderDetail(PortalViews.StaffRequestView item) {
        detail.removeAll();
        Div title = new Div(new H2(item.patientDisplayName() + " · "
                + UiFormat.appointmentType(item.appointmentType())),
                new Paragraph(I18n.t("staff.detail.requestFrom", UiFormat.dateTime(item.createdAt()))));
        Div heading = new Div(title, StatusBadge.of(UiFormat.personalStatus(item.personalSearchStatus()), statusTone(item)));
        heading.addClassName("detail-heading");
        detail.add(heading);

        Div metadata = new Div(
                meta(I18n.t("staff.meta.specialty"), UiFormat.specialty(item.specialty())),
                meta(I18n.t("staff.meta.searchArea"), item.location() + " · " + item.radiusKm() + " km"),
                meta(I18n.t("staff.meta.billing"), UiFormat.billingType(item.billingType())),
                meta(I18n.t("staff.meta.language"), item.treatmentLanguage() == null
                        ? I18n.t("staff.language.noPreference") : UiFormat.language(item.treatmentLanguage())),
                meta(I18n.t("staff.meta.availability"), UiFormat.availabilitySummary(
                        item.availabilityMode(), item.windows(), item.dateRangeAvailability())),
                meta(I18n.t("staff.meta.neededBy"), UiFormat.date(item.neededBy())));
        metadata.addClassName("metadata-grid");
        detail.add(metadata);

        Div contactHeading = new Div(new H3(I18n.t("staff.contacts.title")),
                new Button(I18n.t("staff.contacts.add"), VaadinIcon.PLUS.create(), event -> openContactDialog(item)));
        contactHeading.addClassName("section-heading");
        ((Button) contactHeading.getComponentAt(1)).addThemeVariants(ButtonVariant.LUMO_PRIMARY, ButtonVariant.LUMO_SMALL);
        detail.add(contactHeading);
        if (item.contacts().isEmpty()) {
            detail.add(emptyState());
        } else {
            Grid<PortalViews.ContactView> contacts = new Grid<>(PortalViews.ContactView.class, false);
            contacts.addColumn(PortalViews.ContactView::practiceName).setHeader(I18n.t("staff.contacts.column.practice")).setAutoWidth(true);
            contacts.addColumn(contact -> UiFormat.dateTime(contact.contactedAt())).setHeader(I18n.t("staff.contacts.column.contacted")).setAutoWidth(true);
            contacts.addColumn(contact -> UiFormat.contactChannel(contact.channel())).setHeader(I18n.t("staff.contacts.column.channel")).setAutoWidth(true);
            contacts.addColumn(contact -> UiFormat.contactResponse(contact.response())).setHeader(I18n.t("staff.contacts.column.response")).setAutoWidth(true);
            contacts.addColumn(PortalViews.ContactView::note).setHeader(I18n.t("staff.contacts.column.note")).setFlexGrow(1);
            contacts.setItems(item.contacts());
            contacts.setAllRowsVisible(true);
            contacts.addClassName("workspace-grid");
            detail.add(contacts);
        }
    }

    private void openContactDialog(PortalViews.StaffRequestView item) {
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle(I18n.t("staff.dialog.title"));
        dialog.setWidth("min(42rem, calc(100vw - 2rem))");
        TextField practice = new TextField(I18n.t("staff.dialog.practice"));
        practice.setRequired(true);
        DatePicker date = new DatePicker(I18n.t("staff.dialog.date"));
        date.setLocale(UI.getCurrent().getLocale());
        date.setValue(LocalDate.now());
        TimePicker time = new TimePicker(I18n.t("staff.dialog.time"));
        time.setLocale(UI.getCurrent().getLocale());
        time.setStep(Duration.ofMinutes(15));
        time.setValue(LocalTime.now().withSecond(0).withNano(0));
        ComboBox<ContactChannel> channel = new ComboBox<>(I18n.t("staff.dialog.channel"));
        channel.setItems(ContactChannel.values());
        channel.setItemLabelGenerator(UiFormat::contactChannel);
        channel.setValue(ContactChannel.PHONE);
        ComboBox<ContactResponse> response = new ComboBox<>(I18n.t("staff.dialog.response"));
        response.setItems(ContactResponse.values());
        response.setItemLabelGenerator(UiFormat::contactResponse);
        response.setValue(ContactResponse.NO_RESPONSE);
        TextArea note = new TextArea(I18n.t("staff.dialog.note"));
        note.setMaxLength(1000);
        note.setPlaceholder(I18n.t("staff.dialog.note.placeholder"));

        Div form = new Div(practice, date, time, channel, response, note);
        form.addClassName("form-grid");
        practice.addClassName("full-span");
        note.addClassName("full-span");
        dialog.add(form);

        Button save = new Button(I18n.t("staff.dialog.save"), event -> {
            try {
                LocalDateTime contactedAt = LocalDateTime.of(
                        require(date.getValue(), I18n.t("staff.dialog.date")),
                        require(time.getValue(), I18n.t("staff.dialog.time")));
                if (contactedAt.isAfter(LocalDateTime.now())) {
                    throw new PortalException(I18n.t("staff.validation.futureContact"));
                }
                service.addPracticeContact(item.requestId(), new ContactCommand(
                        practice.getValue(), contactedAt,
                        require(channel.getValue(), I18n.t("staff.dialog.channel")),
                        require(response.getValue(), I18n.t("staff.dialog.response")), note.getValue()));
                dialog.close();
                refresh();
                success(I18n.t("staff.dialog.success"));
            } catch (RuntimeException exception) {
                error(I18n.userMessage(exception));
            }
        });
        save.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        dialog.getFooter().add(new Button(I18n.t("staff.dialog.cancel"), event -> dialog.close()), save);
        dialog.open();
    }

    private StatusBadge.Tone statusTone(PortalViews.StaffRequestView item) {
        return switch (item.personalSearchStatus()) {
            case NEW -> StatusBadge.Tone.INFO;
            case IN_PROGRESS, WAITING_FOR_PRACTICE -> StatusBadge.Tone.WARNING;
            case COMPLETED -> StatusBadge.Tone.SUCCESS;
            case NOT_APPLICABLE -> StatusBadge.Tone.NEUTRAL;
        };
    }

    private Div meta(String label, String value) {
        Div item = new Div(new Span(label), strong(value));
        item.addClassName("metadata-item");
        return item;
    }

    private Div emptyState() {
        Div empty = new Div(VaadinIcon.PHONE.create(),
                new Div(strong(I18n.t("staff.empty.title")), new Paragraph(I18n.t("staff.empty.body"))));
        empty.addClassName("empty-state");
        return empty;
    }

    private <T> T require(T value, String label) {
        if (value == null) throw new PortalException(I18n.t("staff.validation.required", label));
        return value;
    }

    private Span strong(String text) {
        Span span = new Span(text);
        span.addClassName("strong-text");
        return span;
    }

    private void success(String message) {
        Notification notification = Notification.show(message, 3500, Notification.Position.TOP_CENTER);
        notification.addThemeVariants(NotificationVariant.LUMO_SUCCESS);
    }

    private void error(String message) {
        Notification notification = Notification.show(message == null ? I18n.t("staff.error.fallback") : message,
                5000, Notification.Position.TOP_CENTER);
        notification.addThemeVariants(NotificationVariant.LUMO_ERROR);
    }
}
