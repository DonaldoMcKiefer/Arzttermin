package com.kiefer.arzttermin.ui;

import com.kiefer.arzttermin.domain.ContactChannel;
import com.kiefer.arzttermin.domain.ContactResponse;
import com.kiefer.arzttermin.service.PortalException;
import com.kiefer.arzttermin.service.PortalWorkflowService;
import com.kiefer.arzttermin.service.SessionAuditService;
import com.kiefer.arzttermin.service.dto.ContactCommand;
import com.kiefer.arzttermin.service.dto.PortalViews;
import com.kiefer.arzttermin.service.dto.SessionAuditView;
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

    private final PortalWorkflowService service;
    private final SessionAuditService sessionAuditService;
    private final Grid<PortalViews.StaffDemandView> demandGrid =
            new Grid<>(PortalViews.StaffDemandView.class, false);
    private final Grid<PortalViews.StaffRequestView> grid = new Grid<>(PortalViews.StaffRequestView.class, false);
    private final Grid<SessionAuditView> sessionGrid = new Grid<>(SessionAuditView.class, false);
    private final Div detail = new Div();
    private final Div searchWorkspace = new Div();
    private final Div sessionWorkspace = new Div();
    private final Div sessionEmptyState = new Div();
    private final Div sessionPagination = new Div();
    private final Span sessionPageLabel = new Span();
    private final Button previousSessionPage = new Button();
    private final Button nextSessionPage = new Button();
    private UUID selectedRequestId;
    private int sessionPageIndex;

    public StaffView(PortalWorkflowService service, SessionAuditService sessionAuditService) {
        this.service = service;
        this.sessionAuditService = sessionAuditService;
        Div page = getContent();
        page.addClassNames("content-page", "workspace-page");
        detail.addClassName("workspace-detail");
        configureDemandGrid();
        configureGrid();
        configureSessionGrid();
        searchWorkspace.addClassName("staff-tab-content");
        searchWorkspace.add(demandCockpit(), worklist(), detail);
        sessionWorkspace.addClassName("staff-tab-content");
        sessionWorkspace.add(sessionLog());
        sessionWorkspace.setVisible(false);
        page.add(header(), workspaceTabs(), searchWorkspace, sessionWorkspace);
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
        Tabs tabs = new Tabs(searches, sessions);
        tabs.addClassName("staff-workspace-tabs");
        tabs.setWidthFull();
        tabs.addSelectedChangeListener(event -> {
            boolean showSessions = event.getSelectedTab() == sessions;
            searchWorkspace.setVisible(!showSessions);
            sessionWorkspace.setVisible(showSessions);
            if (showSessions) {
                sessionPageIndex = 0;
                refreshSessions();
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
