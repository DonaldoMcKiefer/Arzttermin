package com.kiefer.arzttermin.ui;

import com.kiefer.arzttermin.domain.*;
import com.kiefer.arzttermin.service.PortalException;
import com.kiefer.arzttermin.service.PortalWorkflowService;
import com.kiefer.arzttermin.service.pvs.PvsIntegrationService;
import com.kiefer.arzttermin.service.pvs.dto.PvsIntegrationView;
import com.kiefer.arzttermin.service.pvs.dto.PvsSyncReceipt;
import com.kiefer.arzttermin.service.dto.PortalViews;
import com.kiefer.arzttermin.service.dto.PracticeAppointmentCommand;
import com.kiefer.arzttermin.service.dto.PracticeDoctorCommand;
import com.kiefer.arzttermin.service.dto.PracticeLocationCommand;
import com.kiefer.arzttermin.service.dto.PracticeRoomCommand;
import com.kiefer.arzttermin.service.dto.RecurringSlotConflictDecision;
import com.kiefer.arzttermin.service.dto.RecurringSlotConflictItemView;
import com.kiefer.arzttermin.service.dto.RecurringSlotConflictKind;
import com.kiefer.arzttermin.service.dto.RecurringSlotConflictResolution;
import com.kiefer.arzttermin.service.dto.RecurringSlotConflictView;
import com.kiefer.arzttermin.service.dto.RecurringSlotQuotaCommand;
import com.kiefer.arzttermin.service.dto.RecurringSlotQuotaPreview;
import com.kiefer.arzttermin.service.dto.ReleaseAppointmentCommand;
import com.kiefer.arzttermin.service.dto.SlotCommand;
import com.kiefer.arzttermin.ui.component.StatusBadge;
import com.kiefer.arzttermin.ui.i18n.I18n;
import com.vaadin.flow.component.Composite;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.combobox.MultiSelectComboBox;
import com.vaadin.flow.component.confirmdialog.ConfirmDialog;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.dependency.CssImport;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.*;
import com.vaadin.flow.component.icon.Icon;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.component.radiobutton.RadioButtonGroup;
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.component.timepicker.TimePicker;
import com.vaadin.flow.data.renderer.ComponentRenderer;
import com.vaadin.flow.router.HasDynamicTitle;
import com.vaadin.flow.router.Route;
import jakarta.annotation.security.RolesAllowed;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Route(value = "practice", layout = MainLayout.class)
@RolesAllowed("PRACTICE")
@CssImport("./themes/terminfinder/views/workspaces.css")
public class PracticeView extends Composite<Div> implements HasDynamicTitle {

    private final PortalWorkflowService service;
    private final PvsIntegrationService pvsIntegrationService;
    private final Grid<PortalViews.PracticeAppointmentView> appointmentGrid =
            new Grid<>(PortalViews.PracticeAppointmentView.class, false);
    private final Grid<PortalViews.RecurringSlotQuotaView> quotaGrid =
            new Grid<>(PortalViews.RecurringSlotQuotaView.class, false);
    private final Div quotaEmpty = new Div();
    private final Div appointmentDetail = new Div();
    private final Grid<PortalViews.PracticeSlotView> slotGrid = new Grid<>(PortalViews.PracticeSlotView.class, false);
    private final Div demandNotice = new Div();
    private final Div detail = new Div();
    private final Div resourcesContent = new Div();
    private final Div pvsIntegrationContent = new Div();
    private final MultiSelectComboBox<SupportedLanguage> treatmentLanguages = new MultiSelectComboBox<>();
    private PortalViews.PracticeResourcesView practiceResources;
    private UUID selectedAppointmentId;
    private UUID selectedSlotId;

    public PracticeView(PortalWorkflowService service, PvsIntegrationService pvsIntegrationService) {
        this.service = service;
        this.pvsIntegrationService = pvsIntegrationService;
        Div page = getContent();
        page.addClassNames("content-page", "workspace-page");
        page.add(header(), demandNotice, languageProfile(), practiceResourcesPanel(), pvsIntegrationPanel(),
                calendarNotice(), recurringQuotasPanel(),
                appointmentsPanel(), appointmentDetail, slotsPanel(), detail);
        demandNotice.addClassNames("notice-card", "practice-demand-card");
        appointmentDetail.addClassName("workspace-detail");
        detail.addClassName("workspace-detail");
        configureQuotaGrid();
        configureAppointmentGrid();
        configureSlotGrid();
        refresh();
    }

    @Override
    public String getPageTitle() {
        return I18n.t("practice.page.title");
    }

    private Div header() {
        Div copy = new Div();
        copy.add(new Div(I18n.t("practice.header.eyebrow")), new H1(I18n.t("practice.header.title")),
                new Paragraph(I18n.t("practice.header.intro")));
        copy.getComponentAt(0).addClassName("eyebrow");
        copy.getComponentAt(2).addClassName("page-lead");
        Button add = new Button(I18n.t("practice.header.addSlot"), VaadinIcon.PLUS.create(), event -> openCreateDialog());
        add.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        Div header = new Div(copy, add);
        header.addClassName("workspace-header");
        return header;
    }

    private Div languageProfile() {
        PortalViews.PracticeProfileView profile = service.ownPracticeProfile();
        Div panel = new Div();
        panel.addClassNames("workspace-card", "language-profile-card");

        Div copy = new Div(new H2(I18n.t("practice.languages.title")),
                new Paragraph(I18n.t("practice.languages.intro", profile.name())));
        copy.getComponentAt(1).addClassName("muted");

        treatmentLanguages.setLabel(I18n.t("practice.languages.label"));
        treatmentLanguages.setHelperText(I18n.t("practice.languages.helper"));
        treatmentLanguages.setItems(SupportedLanguage.values());
        treatmentLanguages.setItemLabelGenerator(UiFormat::language);
        treatmentLanguages.setRequiredIndicatorVisible(true);
        treatmentLanguages.setValue(profile.treatmentLanguages());
        treatmentLanguages.addClassName("language-profile-select");

        Button save = new Button(I18n.t("practice.languages.save"), VaadinIcon.CHECK.create(), event -> {
            try {
                Set<SupportedLanguage> selected = Set.copyOf(treatmentLanguages.getSelectedItems());
                if (selected.isEmpty()) {
                    throw new PortalException(I18n.t("practice.languages.required"));
                }
                service.updatePracticeTreatmentLanguages(selected);
                refresh();
                success(I18n.t("practice.languages.saved"));
            } catch (RuntimeException exception) {
                error(I18n.userMessage(exception));
            }
        });
        save.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        Div actions = new Div(save);
        actions.addClassName("language-profile-actions");

        panel.add(copy, treatmentLanguages, actions);
        return panel;
    }

    private Div practiceResourcesPanel() {
        Div panel = new Div();
        panel.addClassNames("workspace-card", "practice-resources-card");
        Div copy = new Div(new H2(I18n.t("practice.resources.title")),
                new Paragraph(I18n.t("practice.resources.intro")));
        copy.getComponentAt(1).addClassName("muted");
        resourcesContent.addClassName("practice-resources-content");
        resourcesContent.getStyle()
                .set("display", "grid")
                .set("grid-template-columns", "repeat(auto-fit, minmax(15rem, 1fr))")
                .set("gap", "var(--lumo-space-m)");
        panel.add(copy, resourcesContent);
        return panel;
    }

    private Div pvsIntegrationPanel() {
        Div panel = new Div();
        panel.addClassNames("workspace-card", "pvs-integration-card");
        Div copy = new Div(new H2(I18n.t("practice.pvs.title")),
                new Paragraph(I18n.t("practice.pvs.intro")));
        copy.getComponentAt(1).addClassName("muted");
        pvsIntegrationContent.addClassName("pvs-integration-content");
        panel.add(copy, pvsIntegrationContent);
        return panel;
    }

    private void refreshPvsIntegration() {
        pvsIntegrationContent.removeAll();
        pvsIntegrationService.ownIntegration()
                .ifPresentOrElse(this::renderPvsIntegration, this::renderPvsRequest);
    }

    private void renderPvsRequest() {
        Div summary = new Div(
                meta(I18n.t("practice.pvs.mode.label"), I18n.t("practice.pvs.mode.notConfigured")),
                meta(I18n.t("practice.pvs.status.label"), I18n.t("practice.pvs.status.notRequested")));
        summary.addClassName("pvs-integration-summary");

        if (!pvsIntegrationService.canRequestActivation()) {
            pvsIntegrationContent.add(summary);
            return;
        }

        ComboBox<PvsProvider> provider = new ComboBox<>(I18n.t("practice.pvs.provider.label"));
        provider.setItems(PvsProvider.values());
        provider.setItemLabelGenerator(this::pvsProviderLabel);
        provider.setPlaceholder(I18n.t("practice.pvs.provider.placeholder"));
        provider.setRequiredIndicatorVisible(true);
        provider.addClassName("pvs-provider-select");

        Button request = new Button(I18n.t("practice.pvs.request"), VaadinIcon.LOCK.create(), event -> {
            if (provider.getValue() == null) {
                error(I18n.t("practice.pvs.validation.provider"));
                provider.focus();
                return;
            }
            requestPvsActivation(provider.getValue());
        });
        request.addClassName("pvs-request-activation");
        request.setAriaLabel(I18n.t("practice.pvs.request"));
        request.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        Div setup = new Div(provider, request);
        setup.addClassName("pvs-integration-setup");
        pvsIntegrationContent.add(summary, setup, pvsAdminNotice());
    }

    private void renderPvsIntegration(PvsIntegrationView integration) {
        Div summary = new Div(
                meta(I18n.t("practice.pvs.provider.label"), pvsProviderLabel(integration.provider())),
                meta(I18n.t("practice.pvs.mode.label"), pvsModeLabel(integration.mode())),
                pvsStatusMeta(integration));
        if (integration.activatedAt() != null || integration.lastSyncAt() != null) {
            summary.add(meta(I18n.t("practice.pvs.lastSync.label"), integration.lastSyncAt() == null
                    ? I18n.t("practice.pvs.lastSync.never")
                    : UiFormat.dateTime(integration.lastSyncAt())));
        }
        if (integration.lastSyncStatus() != null) {
            Div syncStatus = new Div(
                    new Span(I18n.t("practice.pvs.lastSyncStatus.label")),
                    pvsSyncStatusBadge(integration.lastSyncStatus()));
            syncStatus.addClassName("metadata-item");
            summary.add(syncStatus);
        }
        summary.addClassName("pvs-integration-summary");
        pvsIntegrationContent.add(summary);

        if (integration.lastSyncStatus() == PvsSyncRunStatus.FAILED) {
            Div failure = new Div(
                    VaadinIcon.WARNING.create(),
                    new Div(
                            strong(I18n.t("practice.pvs.lastSyncError.title")),
                            new Paragraph(integration.lastSyncMessage() == null
                                    ? I18n.t("practice.pvs.sync.failed")
                                    : integration.lastSyncMessage())));
            failure.addClassNames("notice-card", "pvs-sync-failure");
            pvsIntegrationContent.add(failure);
        }

        switch (integration.status()) {
            case PENDING_APPROVAL -> pvsIntegrationContent.add(
                    pvsStateMessage("practice.pvs.pending.title", "practice.pvs.pending.body"),
                    pvsAdminNotice());
            case ACTIVE -> {
                Paragraph active = new Paragraph(I18n.t("practice.pvs.active.body"));
                active.addClassName("muted");
                Div actions = new Div();
                actions.addClassName("pvs-integration-actions");
                if (integration.canSynchronize()) {
                    Button synchronize = new Button(
                            I18n.t("practice.pvs.sync"),
                            VaadinIcon.REFRESH.create(),
                            event -> synchronizeOwnPvs());
                    synchronize.addClassName("pvs-sync-own");
                    synchronize.setAriaLabel(I18n.t("practice.pvs.sync"));
                    synchronize.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
                    actions.add(synchronize);
                }
                pvsIntegrationContent.add(active, actions);
            }
            case SUSPENDED -> pvsIntegrationContent.add(
                    pvsStateMessage("practice.pvs.status.suspended", "practice.pvs.suspended.body"));
        }
    }

    private Div pvsStatusMeta(PvsIntegrationView integration) {
        Div item = new Div(new Span(I18n.t("practice.pvs.status.label")), pvsStatusBadge(integration.status()));
        item.addClassName("metadata-item");
        return item;
    }

    private Div pvsStateMessage(String titleKey, String bodyKey) {
        Div message = new Div(strong(I18n.t(titleKey)), new Paragraph(I18n.t(bodyKey)));
        message.addClassName("info-block");
        return message;
    }

    private Div pvsAdminNotice() {
        Div notice = new Div(VaadinIcon.SHIELD.create(), new Paragraph(I18n.t("practice.pvs.adminNotice")));
        notice.addClassNames("notice-card", "pvs-admin-notice");
        return notice;
    }

    void requestPvsActivation(PvsProvider provider) {
        try {
            pvsIntegrationService.requestActivation(provider);
            refreshPvsIntegration();
            success(I18n.t("practice.pvs.request.success"));
        } catch (RuntimeException exception) {
            error(I18n.userMessage(exception));
        }
    }

    boolean synchronizeOwnPvs() {
        try {
            PvsSyncReceipt receipt = pvsIntegrationService.synchronizeOwn();
            refresh();
            if (receipt.status() == PvsSyncRunStatus.SUCCEEDED) {
                success(I18n.t("practice.pvs.sync.success"));
                return true;
            } else {
                error(I18n.t("practice.pvs.sync.failed"));
                return false;
            }
        } catch (RuntimeException exception) {
            error(I18n.userMessage(exception));
            return false;
        }
    }

    private String pvsProviderLabel(PvsProvider provider) {
        return I18n.t(provider == PvsProvider.MEDATIXX_HEALTHHUB
                ? "practice.pvs.provider.medatixx"
                : "practice.pvs.provider.tomedo");
    }

    private String pvsModeLabel(PvsIntegrationMode mode) {
        return I18n.t(mode == PvsIntegrationMode.SIMULATION
                ? "practice.pvs.mode.simulation"
                : "practice.pvs.mode.live");
    }

    private StatusBadge pvsStatusBadge(PvsIntegrationStatus status) {
        return switch (status) {
            case PENDING_APPROVAL -> StatusBadge.of(
                    I18n.t("practice.pvs.status.pending"), StatusBadge.Tone.WARNING);
            case ACTIVE -> StatusBadge.of(
                    I18n.t("practice.pvs.status.active"), StatusBadge.Tone.SUCCESS);
            case SUSPENDED -> StatusBadge.of(
                    I18n.t("practice.pvs.status.suspended"), StatusBadge.Tone.NEUTRAL);
        };
    }

    private StatusBadge pvsSyncStatusBadge(PvsSyncRunStatus status) {
        return switch (status) {
            case RUNNING -> StatusBadge.of(
                    I18n.t("practice.pvs.syncStatus.running"), StatusBadge.Tone.INFO);
            case SUCCEEDED -> StatusBadge.of(
                    I18n.t("practice.pvs.syncStatus.succeeded"), StatusBadge.Tone.SUCCESS);
            case FAILED -> StatusBadge.of(
                    I18n.t("practice.pvs.syncStatus.failed"), StatusBadge.Tone.DANGER);
        };
    }

    private void refreshPracticeResources() {
        practiceResources = service.ownPracticeResources();
        resourcesContent.removeAll();
        resourcesContent.add(
                resourceSection(
                        I18n.t("practice.resources.locations.title"),
                        I18n.t("practice.resources.locations.add"),
                        VaadinIcon.MAP_MARKER,
                        practiceResources.locations().stream().map(this::locationResourceItem).toList(),
                        I18n.t("practice.resources.locations.empty"),
                        this::openLocationDialog),
                resourceSection(
                        I18n.t("practice.resources.doctors.title"),
                        I18n.t("practice.resources.doctors.add"),
                        VaadinIcon.DOCTOR,
                        practiceResources.doctors().stream().map(this::doctorResourceItem).toList(),
                        I18n.t("practice.resources.doctors.empty"),
                        this::openDoctorDialog),
                resourceSection(
                        I18n.t("practice.resources.rooms.title"),
                        I18n.t("practice.resources.rooms.add"),
                        VaadinIcon.BUILDING,
                        practiceResources.rooms().stream().map(this::roomResourceItem).toList(),
                        I18n.t("practice.resources.rooms.empty"),
                        this::openRoomDialog));
    }

    private Div resourceSection(
            String title,
            String addLabel,
            VaadinIcon icon,
            List<Div> items,
            String emptyText,
            Runnable addAction) {
        Div section = new Div();
        section.addClassName("practice-resource-section");
        section.getStyle()
                .set("border", "1px solid var(--lumo-contrast-10pct)")
                .set("border-radius", "var(--lumo-border-radius-m)")
                .set("padding", "var(--lumo-space-m)");
        H3 heading = new H3(title);
        heading.getStyle().set("margin", "0");
        Button add = new Button(addLabel, VaadinIcon.PLUS.create(), event -> addAction.run());
        add.addThemeVariants(ButtonVariant.LUMO_SMALL, ButtonVariant.LUMO_TERTIARY);
        Div header = new Div(icon.create(), heading, add);
        header.addClassName("practice-resource-heading");
        header.getStyle()
                .set("display", "flex")
                .set("align-items", "center")
                .set("flex-wrap", "wrap")
                .set("gap", "var(--lumo-space-s)");
        add.getStyle().set("margin-left", "auto");
        Div list = new Div();
        list.addClassName("practice-resource-list");
        list.getStyle().set("display", "grid").set("gap", "var(--lumo-space-xs)");
        if (items.isEmpty()) {
            Paragraph empty = new Paragraph(emptyText);
            empty.addClassName("muted");
            list.add(empty);
        } else {
            items.forEach(list::add);
        }
        section.add(header, list);
        return section;
    }

    private Div locationResourceItem(PortalViews.PracticeLocationView location) {
        String address = location.street() + ", " + location.postalCode() + " " + location.city();
        Div item = resourceItem(location.name(), address);
        if (location.primaryLocation()) {
            Span primary = new Span(I18n.t("practice.resources.locations.primary"));
            primary.getElement().getThemeList().add("badge");
            primary.getElement().getThemeList().add("small");
            item.add(primary);
        }
        return item;
    }

    private Div doctorResourceItem(PortalViews.PracticeDoctorView doctor) {
        return resourceItem(doctor.displayName(), "");
    }

    private Div roomResourceItem(PortalViews.PracticeRoomView room) {
        return resourceItem(room.name(), room.locationName());
    }

    private Div resourceItem(String title, String detailText) {
        Div item = new Div(strong(title));
        item.addClassName("practice-resource-item");
        item.getStyle().set("padding", "var(--lumo-space-xs) 0");
        if (detailText != null && !detailText.isBlank()) {
            Span detailTextSpan = new Span(detailText);
            detailTextSpan.addClassName("muted");
            detailTextSpan.getStyle().set("display", "block");
            item.add(detailTextSpan);
        }
        return item;
    }

    private void openLocationDialog() {
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle(I18n.t("practice.resources.dialog.location.title"));
        dialog.setWidth("min(42rem, calc(100vw - 2rem))");
        TextField name = resourceTextField("practice.resources.field.name", 120);
        TextField street = resourceTextField("practice.resources.field.street", 180);
        TextField postalCode = resourceTextField("practice.resources.field.postalCode", 10);
        TextField city = resourceTextField("practice.resources.field.city", 120);
        Div form = new Div(name, street, postalCode, city);
        form.addClassName("form-grid");
        name.addClassName("full-span");
        street.addClassName("full-span");
        dialog.add(form);

        Button save = new Button(I18n.t("practice.resources.dialog.location.save"), event -> {
            try {
                service.createPracticeLocation(new PracticeLocationCommand(
                        requireText(name.getValue(), name.getLabel()),
                        requireText(street.getValue(), street.getLabel()),
                        requireText(postalCode.getValue(), postalCode.getLabel()),
                        requireText(city.getValue(), city.getLabel())));
                dialog.close();
                refreshPracticeResources();
                success(I18n.t("practice.resources.dialog.location.success"));
            } catch (RuntimeException exception) {
                error(I18n.userMessage(exception));
            }
        });
        save.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        Button close = new Button(I18n.t("practice.common.cancel"), event -> dialog.close());
        dialog.getFooter().add(close, save);
        dialog.open();
        name.focus();
    }

    private void openDoctorDialog() {
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle(I18n.t("practice.resources.dialog.doctor.title"));
        TextField displayName = resourceTextField("practice.resources.field.doctorName", 160);
        displayName.setWidthFull();
        dialog.add(displayName);

        Button save = new Button(I18n.t("practice.resources.dialog.doctor.save"), event -> {
            try {
                service.createPracticeDoctor(new PracticeDoctorCommand(
                        requireText(displayName.getValue(), displayName.getLabel())));
                dialog.close();
                refreshPracticeResources();
                success(I18n.t("practice.resources.dialog.doctor.success"));
            } catch (RuntimeException exception) {
                error(I18n.userMessage(exception));
            }
        });
        save.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        Button close = new Button(I18n.t("practice.common.cancel"), event -> dialog.close());
        dialog.getFooter().add(close, save);
        dialog.open();
        displayName.focus();
    }

    private void openRoomDialog() {
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle(I18n.t("practice.resources.dialog.room.title"));
        ComboBox<PortalViews.PracticeLocationView> location = locationSelector();
        TextField name = resourceTextField("practice.resources.field.roomName", 120);
        Div form = new Div(location, name);
        form.addClassName("form-grid");
        dialog.add(form);

        Button save = new Button(I18n.t("practice.resources.dialog.room.save"), event -> {
            try {
                PortalViews.PracticeLocationView selectedLocation = require(
                        location.getValue(), I18n.t("practice.resources.field.location"));
                service.createPracticeRoom(new PracticeRoomCommand(
                        selectedLocation.id(), requireText(name.getValue(), name.getLabel())));
                dialog.close();
                refreshPracticeResources();
                success(I18n.t("practice.resources.dialog.room.success"));
            } catch (RuntimeException exception) {
                error(I18n.userMessage(exception));
            }
        });
        save.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        Button close = new Button(I18n.t("practice.common.cancel"), event -> dialog.close());
        dialog.getFooter().add(close, save);
        dialog.open();
        name.focus();
    }

    private TextField resourceTextField(String labelKey, int maximumLength) {
        TextField field = new TextField(I18n.t(labelKey));
        field.setRequiredIndicatorVisible(true);
        field.setMaxLength(maximumLength);
        return field;
    }

    private Div calendarNotice() {
        Div notice = new Div();
        notice.addClassNames("notice-card", "calendar-notice");
        Icon icon = VaadinIcon.CALENDAR_CLOCK.create();
        Div text = new Div(strong(I18n.t("practice.calendar.title")),
                new Paragraph(I18n.t("practice.calendar.body")));
        notice.add(icon, text);
        return notice;
    }

    private Div recurringQuotasPanel() {
        Div panel = new Div();
        panel.addClassNames("workspace-card", "recurring-quotas-card");

        Div copy = new Div(new H2(I18n.t("practice.quotas.title")),
                new Paragraph(I18n.t("practice.quotas.intro")));
        copy.getComponentAt(1).addClassName("muted");
        Button add = new Button(I18n.t("practice.quotas.add"), VaadinIcon.PLUS.create(),
                event -> openRecurringQuotaDialog());
        add.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        Div heading = new Div(copy, add);
        heading.addClassName("panel-heading");

        quotaEmpty.add(VaadinIcon.CALENDAR_CLOCK.create(),
                new Div(strong(I18n.t("practice.quotas.empty.title")),
                        new Paragraph(I18n.t("practice.quotas.empty.body"))));
        quotaEmpty.addClassName("empty-state");
        panel.add(heading, quotaGrid, quotaEmpty);
        return panel;
    }

    private void configureQuotaGrid() {
        quotaGrid.addColumn(new ComponentRenderer<>(quota -> {
            Div rule = new Div();
            Span appointment = strong(UiFormat.appointmentType(quota.appointmentType()));
            Span specialty = new Span(UiFormat.specialty(quota.specialty()));
            specialty.getStyle().set("display", "block");
            specialty.addClassName("muted");
            Span summary = new Span(I18n.t("practice.quotas.rule.summary",
                    UiFormat.weekday(quota.weekday()), UiFormat.time(quota.firstStartTime()),
                    quota.slotsPerOccurrence(), quota.durationMinutes()));
            summary.getStyle().set("display", "block");
            Span resources = new Span(resourceSummary(
                    quota.locationName(), quota.doctorName(), quota.roomName()));
            resources.addClassName("muted");
            resources.getStyle().set("display", "block");
            rule.add(appointment, specialty, summary, resources);
            return rule;
        })).setHeader(I18n.t("practice.quotas.column.rule")).setAutoWidth(true).setFlexGrow(1);
        quotaGrid.addColumn(quota -> I18n.t("practice.quotas.period.summary",
                        UiFormat.date(quota.validFrom()), UiFormat.date(quota.validUntil())))
                .setHeader(I18n.t("practice.quotas.column.period")).setAutoWidth(true);
        quotaGrid.addColumn(quota -> I18n.t("practice.quotas.generated.summary",
                        quota.generatedSlotCount(), quota.skippedConflictCount()))
                .setHeader(I18n.t("practice.quotas.column.generated")).setAutoWidth(true);
        quotaGrid.addColumn(new ComponentRenderer<>(this::quotaStatus))
                .setHeader(I18n.t("practice.quotas.column.status")).setAutoWidth(true).setFlexGrow(0);
        quotaGrid.addColumn(new ComponentRenderer<>(quota -> {
            if (quota.status() != RecurringSlotQuotaStatus.ACTIVE
                    || quota.validUntil().isBefore(LocalDate.now())) {
                return new Span("–");
            }
            Button deactivate = new Button(I18n.t("practice.quotas.deactivate.button"),
                    event -> confirmQuotaDeactivation(quota));
            deactivate.addThemeVariants(ButtonVariant.LUMO_ERROR, ButtonVariant.LUMO_TERTIARY);
            return deactivate;
        })).setHeader(I18n.t("practice.quotas.column.actions")).setAutoWidth(true).setFlexGrow(0);
        quotaGrid.setAllRowsVisible(true);
        quotaGrid.addClassNames("workspace-grid", "recurring-quotas-grid");
        quotaGrid.getElement().setAttribute("aria-label", I18n.t("practice.quotas.title"));
    }

    private Div appointmentsPanel() {
        Div panel = new Div();
        panel.addClassName("workspace-card");

        Div copy = new Div(new H2(I18n.t("practice.appointments.title")),
                new Paragraph(I18n.t("practice.appointments.intro")));
        copy.getComponentAt(1).addClassName("muted");
        Button add = new Button(I18n.t("practice.appointments.add"), VaadinIcon.CALENDAR.create(),
                event -> openAppointmentDialog(null));
        add.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        Div heading = new Div(copy, add);
        heading.addClassName("panel-heading");

        panel.add(heading, appointmentGrid);
        return panel;
    }

    private void configureAppointmentGrid() {
        appointmentGrid.addColumn(PortalViews.PracticeAppointmentView::patientReference)
                .setHeader(I18n.t("practice.column.patientReference")).setAutoWidth(true).setFlexGrow(1);
        appointmentGrid.addColumn(appointment -> UiFormat.appointmentType(appointment.appointmentType()))
                .setHeader(I18n.t("practice.column.appointment")).setAutoWidth(true).setFlexGrow(1);
        appointmentGrid.addColumn(appointment -> UiFormat.dateTime(appointment.startsAt()))
                .setHeader(I18n.t("practice.column.time")).setAutoWidth(true);
        appointmentGrid.addColumn(appointment -> resourceSummary(
                        appointment.locationName(), appointment.doctorName(), appointment.roomName()))
                .setHeader(I18n.t("practice.resources.title")).setAutoWidth(true).setFlexGrow(1);
        appointmentGrid.addColumn(appointment -> I18n.t("practice.duration.short", appointment.durationMinutes()))
                .setHeader(I18n.t("practice.column.duration")).setAutoWidth(true).setFlexGrow(0);
        appointmentGrid.addColumn(new ComponentRenderer<>(appointment -> appointmentStatus(appointment.status())))
                .setHeader(I18n.t("practice.column.status")).setAutoWidth(true);
        appointmentGrid.addColumn(new ComponentRenderer<>(appointment -> {
            Button select = new Button(I18n.t("practice.column.open"), event -> selectAppointment(appointment.id()));
            select.addThemeVariants(ButtonVariant.LUMO_TERTIARY_INLINE);
            select.setAriaLabel(I18n.t("practice.column.openAria", appointment.patientReference()));
            return select;
        })).setHeader("").setAutoWidth(true).setFlexGrow(0);
        appointmentGrid.setAllRowsVisible(true);
        appointmentGrid.addClassName("workspace-grid");
    }

    private Div slotsPanel() {
        Div panel = new Div();
        panel.addClassName("workspace-card");
        panel.setId("practice-slots");
        H2 title = new H2(I18n.t("practice.slots.title"));
        Paragraph hint = new Paragraph(I18n.t("practice.slots.intro"));
        hint.addClassName("muted");
        Anchor importCsv = new Anchor(PracticeSlotCsvImportView.ROUTE, I18n.t("practice.csv.link"));
        importCsv.addClassName("csv-import-link");
        Div heading = new Div(new Div(title, hint), importCsv);
        heading.addClassName("panel-heading");
        panel.add(heading, slotGrid);
        return panel;
    }

    private void configureSlotGrid() {
        slotGrid.addColumn(slot -> UiFormat.appointmentType(slot.appointmentType())).setHeader(I18n.t("practice.column.appointment")).setAutoWidth(true).setFlexGrow(1);
        slotGrid.addColumn(slot -> UiFormat.dateTime(slot.startsAt())).setHeader(I18n.t("practice.column.time")).setAutoWidth(true);
        slotGrid.addColumn(slot -> resourceSummary(slot.locationName(), slot.doctorName(), slot.roomName()))
                .setHeader(I18n.t("practice.resources.title")).setAutoWidth(true).setFlexGrow(1);
        slotGrid.addColumn(slot -> UiFormat.billing(slot.acceptedBillingTypes())).setHeader(I18n.t("practice.column.billing")).setAutoWidth(true);
        slotGrid.addColumn(new ComponentRenderer<>(slot -> status(slot.status()))).setHeader(I18n.t("practice.column.status")).setAutoWidth(true);
        slotGrid.addColumn(new ComponentRenderer<>(slot -> {
            Button select = new Button(I18n.t("practice.column.open"), event -> selectSlot(slot.id()));
            select.addThemeVariants(ButtonVariant.LUMO_TERTIARY_INLINE);
            return select;
        })).setHeader("").setAutoWidth(true).setFlexGrow(0);
        slotGrid.setHeight("32rem");
        slotGrid.setPageSize(25);
        slotGrid.addClassNames("workspace-grid", "practice-slot-grid");
    }

    private void refresh() {
        refreshPracticeResources();
        refreshPvsIntegration();
        renderDemandNotice();
        List<PortalViews.RecurringSlotQuotaView> quotas = service.recurringSlotQuotas();
        quotaGrid.setItems(quotas);
        quotaGrid.setVisible(!quotas.isEmpty());
        quotaEmpty.setVisible(quotas.isEmpty());
        List<PortalViews.PracticeAppointmentView> appointments = service.practiceAppointments();
        appointmentGrid.setItems(appointments);
        if (selectedAppointmentId != null) {
            appointments.stream().filter(appointment -> appointment.id().equals(selectedAppointmentId)).findFirst()
                    .ifPresentOrElse(this::renderAppointmentDetail, () -> {
                        selectedAppointmentId = null;
                        appointmentDetail.removeAll();
                    });
        }

        List<PortalViews.PracticeSlotView> slots = service.practiceSlots();
        slotGrid.setItems(slots);
        if (selectedSlotId != null) {
            slots.stream().filter(slot -> slot.id().equals(selectedSlotId)).findFirst()
                    .ifPresentOrElse(this::renderDetail, () -> {
                        selectedSlotId = null;
                        detail.removeAll();
                    });
        }
    }

    private void renderDemandNotice() {
        PortalViews.PracticeDemandView demand = service.ownPracticeDemand();
        demandNotice.removeAll();

        String title;
        String body;
        Button action = null;
        if (demand.availableSlotCount() == 0) {
            title = I18n.t("practice.demand.noSlots.title");
            body = I18n.t("practice.demand.noSlots.body");
            action = new Button(I18n.t("practice.demand.noSlots.action"), VaadinIcon.PLUS.create(),
                    event -> openCreateDialog());
            action.addThemeVariants(ButtonVariant.LUMO_PRIMARY, ButtonVariant.LUMO_SMALL);
        } else if (demand.matchingPatientCount() == 0) {
            title = I18n.t("practice.demand.none.title");
            body = I18n.t("practice.demand.none.body");
        } else if (demand.matchingPatientCount() < 3) {
            title = I18n.t("practice.demand.first.title");
            body = I18n.t("practice.demand.first.body");
        } else {
            title = I18n.t("practice.demand.many.title", demand.matchingPatientCount());
            body = I18n.t("practice.demand.many.body");
        }

        Div copy = new Div(strong(title), new Paragraph(body));
        copy.addClassName("practice-demand-copy");
        demandNotice.add(VaadinIcon.SEARCH.create(), copy);
        if (action != null) {
            demandNotice.add(action);
        }
    }

    private void selectAppointment(UUID id) {
        selectedAppointmentId = id;
        service.practiceAppointments().stream().filter(appointment -> appointment.id().equals(id)).findFirst()
                .ifPresent(this::renderAppointmentDetail);
    }

    private void renderAppointmentDetail(PortalViews.PracticeAppointmentView appointment) {
        appointmentDetail.removeAll();
        Div heading = new Div();
        heading.addClassName("detail-heading");
        Div title = new Div(new H2(UiFormat.appointmentType(appointment.appointmentType())),
                new Paragraph(I18n.t("practice.appointment.summary", UiFormat.dateTime(appointment.startsAt()),
                        appointment.durationMinutes())));
        heading.add(title, appointmentStatus(appointment.status()));
        appointmentDetail.add(heading, appointmentMetadata(appointment));

        if (appointment.status() == PracticeAppointmentStatus.SCHEDULED) {
            if (isFuture(appointment)) {
                appointmentDetail.add(appointmentActions(appointment));
            } else {
                appointmentDetail.add(infoBlock(I18n.t("practice.appointment.past.title"),
                        I18n.t("practice.appointment.past.body")));
            }
        } else if (appointment.status() == PracticeAppointmentStatus.RELEASED) {
            Div released = infoBlock(I18n.t("practice.appointment.released.title"),
                    I18n.t("practice.appointment.released.body"));
            if (appointment.releasedSlotId() != null) {
                Button open = new Button(I18n.t("practice.appointment.released.open"), VaadinIcon.EXTERNAL_LINK.create(),
                        event -> openReleasedSlot(appointment.releasedSlotId()));
                open.addThemeVariants(ButtonVariant.LUMO_PRIMARY, ButtonVariant.LUMO_SMALL);
                released.add(open);
            }
            appointmentDetail.add(released);
        } else {
            appointmentDetail.add(infoBlock(I18n.t("practice.appointment.cancelled.title"),
                    I18n.t("practice.appointment.cancelled.body")));
        }
    }

    private Div appointmentMetadata(PortalViews.PracticeAppointmentView appointment) {
        Div data = new Div();
        data.addClassName("metadata-grid");
        data.add(meta(I18n.t("practice.meta.patientReference"), appointment.patientReference()),
                meta(I18n.t("practice.meta.specialty"), UiFormat.specialty(appointment.specialty())),
                meta(I18n.t("practice.meta.time"), UiFormat.dateTime(appointment.startsAt())),
                meta(I18n.t("practice.meta.duration"), I18n.t("practice.duration.minutes", appointment.durationMinutes())),
                meta(I18n.t("practice.resources.field.location"), resourceValue(appointment.locationName())),
                meta(I18n.t("practice.resources.field.doctor"), resourceValue(appointment.doctorName())),
                meta(I18n.t("practice.resources.field.room"), resourceValue(appointment.roomName())));
        if (appointment.releasedSlotStatus() != null) {
            data.add(meta(I18n.t("practice.meta.portalSlot"), UiFormat.slotStatus(appointment.releasedSlotStatus())));
        }
        return data;
    }

    private Div appointmentActions(PortalViews.PracticeAppointmentView appointment) {
        Button edit = new Button(I18n.t("practice.action.edit"), VaadinIcon.EDIT.create(),
                event -> openAppointmentDialog(appointment));
        Button release = new Button(I18n.t("practice.action.release"), VaadinIcon.CALENDAR_CLOCK.create(),
                event -> openReleaseDialog(appointment));
        release.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        Button cancel = new Button(I18n.t("practice.action.cancel"), VaadinIcon.CLOSE_CIRCLE.create(),
                event -> confirmAppointmentCancellation(appointment));
        cancel.addThemeVariants(ButtonVariant.LUMO_ERROR, ButtonVariant.LUMO_TERTIARY);

        Div actions = new Div(edit, release, cancel);
        actions.addClassName("detail-actions");
        actions.getElement().setAttribute("role", "group");
        actions.getElement().setAttribute("aria-label", I18n.t("practice.action.groupAria"));
        return actions;
    }

    private void openAppointmentDialog(PortalViews.PracticeAppointmentView appointment) {
        boolean editing = appointment != null;
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle(I18n.t(editing
                ? "practice.appointment.dialog.editTitle" : "practice.appointment.dialog.createTitle"));
        dialog.setWidth("min(46rem, calc(100vw - 2rem))");

        TextField patientReference = new TextField(I18n.t("practice.field.patientReference"));
        patientReference.setRequiredIndicatorVisible(true);
        patientReference.setMaxLength(160);
        patientReference.setHelperText(I18n.t("practice.field.patientReference.helper"));
        patientReference.addClassName("full-span");
        ComboBox<Specialty> specialty = new ComboBox<>(I18n.t("practice.field.specialty"));
        specialty.setItems(Specialty.values());
        specialty.setItemLabelGenerator(UiFormat::specialty);
        specialty.setRequiredIndicatorVisible(true);
        ComboBox<AppointmentType> type = new ComboBox<>(I18n.t("practice.field.appointmentType"));
        type.setItems(AppointmentType.values());
        type.setItemLabelGenerator(UiFormat::appointmentType);
        type.setRequiredIndicatorVisible(true);
        DatePicker date = new DatePicker(I18n.t("practice.field.date"));
        date.setLocale(UI.getCurrent().getLocale());
        date.setMin(LocalDate.now());
        date.setRequiredIndicatorVisible(true);
        TimePicker time = new TimePicker(I18n.t("practice.field.time"));
        time.setLocale(UI.getCurrent().getLocale());
        time.setStep(Duration.ofMinutes(15));
        time.setRequiredIndicatorVisible(true);
        IntegerField duration = new IntegerField(I18n.t("practice.field.duration"));
        duration.setMin(5);
        duration.setMax(240);
        duration.setStepButtonsVisible(true);
        duration.setRequiredIndicatorVisible(true);
        ResourceSelectors resources = resourceSelectors(
                editing ? appointment.locationId() : null,
                editing ? appointment.doctorId() : null,
                editing ? appointment.roomId() : null);

        if (editing) {
            patientReference.setValue(appointment.patientReference());
            specialty.setValue(appointment.specialty());
            type.setValue(appointment.appointmentType());
            date.setValue(appointment.startsAt().toLocalDate());
            time.setValue(appointment.startsAt().toLocalTime());
            duration.setValue(appointment.durationMinutes());
        } else {
            specialty.setValue(Specialty.DERMATOLOGY);
            type.setValue(AppointmentType.SKIN_CANCER_SCREENING);
            date.setValue(LocalDate.now().plusDays(1));
            time.setValue(LocalTime.of(10, 30));
            duration.setValue(20);
        }

        Div form = new Div(patientReference, specialty, type,
                resources.location(), resources.doctor(), resources.room(), date, time, duration);
        form.addClassName("form-grid");
        dialog.add(form);

        Button save = new Button(I18n.t(editing
                ? "practice.appointment.dialog.saveEdit" : "practice.appointment.dialog.saveCreate"), event -> {
            try {
                LocalDateTime startsAt = futureDateTime(date, time);
                PracticeAppointmentCommand command = new PracticeAppointmentCommand(
                        requireText(patientReference.getValue(), I18n.t("practice.field.patientReference")),
                        require(specialty.getValue(), I18n.t("practice.field.specialty")),
                        require(type.getValue(), I18n.t("practice.field.appointmentType")),
                        startsAt, require(duration.getValue(), I18n.t("practice.meta.duration")),
                        require(resources.location().getValue(), I18n.t("practice.resources.field.location")).id(),
                        require(resources.doctor().getValue(), I18n.t("practice.resources.field.doctor")).id(),
                        require(resources.room().getValue(), I18n.t("practice.resources.field.room")).id());
                if (editing) {
                    service.updatePracticeAppointment(appointment.id(), command);
                    selectedAppointmentId = appointment.id();
                } else {
                    selectedAppointmentId = service.createPracticeAppointment(command);
                }
                dialog.close();
                refresh();
                success(I18n.t(editing
                        ? "practice.appointment.successUpdated" : "practice.appointment.successCreated"));
            } catch (RuntimeException exception) {
                error(I18n.userMessage(exception));
            }
        });
        save.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        Button close = new Button(I18n.t("practice.common.cancel"), event -> dialog.close());
        dialog.getFooter().add(close, save);
        dialog.open();
        patientReference.focus();
    }

    private void openReleaseDialog(PortalViews.PracticeAppointmentView appointment) {
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle(I18n.t("practice.release.title"));
        dialog.setWidth("min(42rem, calc(100vw - 2rem))");

        Paragraph explanation = new Paragraph(I18n.t("practice.release.intro"));
        explanation.addClassName("dialog-intro");
        MultiSelectComboBox<BillingType> billing = new MultiSelectComboBox<>(I18n.t("practice.field.billing"));
        billing.setItems(BillingType.values());
        billing.setItemLabelGenerator(UiFormat::billingType);
        billing.setRequiredIndicatorVisible(true);
        billing.select(BillingType.STATUTORY);
        Checkbox newPatients = new Checkbox(I18n.t("practice.field.newPatients"), true);
        TextArea costs = new TextArea(I18n.t("practice.field.costs"));
        costs.setPlaceholder(I18n.t("practice.field.costs.placeholder"));
        costs.setMaxLength(300);

        Div form = new Div(billing, newPatients, costs);
        form.addClassName("form-grid");
        billing.addClassName("full-span");
        newPatients.addClassName("full-span");
        costs.addClassName("full-span");
        dialog.add(explanation, form);

        Button release = new Button(I18n.t("practice.release.publish"), event -> {
            try {
                Set<BillingType> selectedBilling = Set.copyOf(billing.getSelectedItems());
                if (selectedBilling.isEmpty()) {
                    throw new PortalException(I18n.t("practice.validation.billingRequired"));
                }
                UUID slotId = service.releasePracticeAppointment(appointment.id(), new ReleaseAppointmentCommand(
                        selectedBilling, newPatients.getValue(), costs.getValue()));
                selectedAppointmentId = appointment.id();
                selectedSlotId = slotId;
                dialog.close();
                refresh();
                success(I18n.t("practice.release.success"));
            } catch (RuntimeException exception) {
                error(I18n.userMessage(exception));
            }
        });
        release.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        Button close = new Button(I18n.t("practice.common.cancel"), event -> dialog.close());
        dialog.getFooter().add(close, release);
        dialog.open();
        billing.focus();
    }

    private void confirmAppointmentCancellation(PortalViews.PracticeAppointmentView appointment) {
        ConfirmDialog dialog = new ConfirmDialog();
        dialog.setHeader(I18n.t("practice.cancelAppointment.header"));
        dialog.setText(I18n.t("practice.cancelAppointment.text", appointment.patientReference()));
        dialog.setCancelable(true);
        dialog.setCancelText(I18n.t("practice.common.keep"));
        dialog.setConfirmText(I18n.t("practice.cancelAppointment.confirm"));
        dialog.setConfirmButtonTheme("error primary");
        dialog.addConfirmListener(event -> runAction(
                () -> service.cancelPracticeAppointment(appointment.id()), I18n.t("practice.cancelAppointment.success")));
        dialog.open();
    }

    private void openReleasedSlot(UUID slotId) {
        selectedSlotId = slotId;
        selectSlot(slotId);
        detail.getElement().executeJs("this.scrollIntoView({behavior: 'smooth', block: 'start'})");
    }

    private void selectSlot(UUID id) {
        selectedSlotId = id;
        service.practiceSlots().stream().filter(slot -> slot.id().equals(id)).findFirst()
                .ifPresent(this::renderDetail);
    }

    private void renderDetail(PortalViews.PracticeSlotView slot) {
        detail.removeAll();
        Div heading = new Div();
        heading.addClassName("detail-heading");
        Div title = new Div(new H2(UiFormat.appointmentType(slot.appointmentType())),
                new Paragraph(I18n.t("practice.slot.summary", UiFormat.specialty(slot.specialty()),
                        UiFormat.dateTime(slot.startsAt()), slot.durationMinutes())));
        heading.add(title, status(slot.status()));
        detail.add(heading, metadata(slot));

        if (slot.status() == SlotStatus.AVAILABLE) {
            renderMatches(slot);
        } else if (slot.status() == SlotStatus.OFFERED) {
            detail.add(infoBlock(I18n.t("practice.offer.sent.title"),
                    I18n.t("practice.offer.sent.body")));
        } else if (slot.status() == SlotStatus.BOOKED) {
            Div booked = infoBlock(I18n.t("practice.booked.title"),
                    I18n.t("practice.booked.body"));
            Button cancel = new Button(I18n.t("practice.booked.cancel"), VaadinIcon.CLOSE_CIRCLE.create(),
                    event -> confirmCancellation(slot));
            cancel.addThemeVariants(ButtonVariant.LUMO_ERROR, ButtonVariant.LUMO_TERTIARY);
            booked.add(cancel);
            detail.add(booked);
        } else {
            detail.add(infoBlock(I18n.t("practice.slot.cancelled.title"),
                    I18n.t("practice.slot.cancelled.body")));
        }
    }

    private Div metadata(PortalViews.PracticeSlotView slot) {
        Div data = new Div();
        data.addClassName("metadata-grid");
        data.add(meta(I18n.t("practice.meta.billing"), UiFormat.billing(slot.acceptedBillingTypes())),
                meta(I18n.t("practice.meta.newPatients"), slot.acceptsNewPatients()
                        ? I18n.t("practice.value.allowed") : I18n.t("practice.value.notAllowed")),
                meta(I18n.t("practice.meta.calendarSource"), I18n.t("practice.calendar.title")),
                meta(I18n.t("practice.meta.costs"), slot.treatmentCostInformation()),
                meta(I18n.t("practice.resources.field.location"), resourceValue(slot.locationName())),
                meta(I18n.t("practice.resources.field.doctor"), resourceValue(slot.doctorName())),
                meta(I18n.t("practice.resources.field.room"), resourceValue(slot.roomName())));
        return data;
    }

    private void renderMatches(PortalViews.PracticeSlotView slot) {
        List<PortalViews.PracticeMatchView> matches = service.matchingRequests(slot.id());
        H3 title = new H3(I18n.t("practice.matches.title"));
        Paragraph privacy = new Paragraph(I18n.t("practice.matches.privacy"));
        privacy.addClassName("muted");
        detail.add(title, privacy);
        if (matches.isEmpty()) {
            detail.add(emptyState(I18n.t("practice.matches.empty.title"),
                    I18n.t("practice.matches.empty.body")));
            return;
        }

        Grid<PortalViews.PracticeMatchView> grid = new Grid<>(PortalViews.PracticeMatchView.class, false);
        grid.addColumn(PortalViews.PracticeMatchView::patientDisplayName).setHeader(I18n.t("practice.column.patient")).setAutoWidth(true);
        grid.addColumn(match -> UiFormat.dateTime(match.createdAt())).setHeader(I18n.t("practice.column.received")).setAutoWidth(true);
        grid.addColumn(match -> match.location() + " · " + match.distanceKm() + " km").setHeader(I18n.t("practice.column.location")).setAutoWidth(true);
        grid.addColumn(match -> UiFormat.billingType(match.billingType())).setHeader(I18n.t("practice.column.billing")).setAutoWidth(true);
        grid.addColumn(match -> match.treatmentLanguage() == null
                        ? I18n.t("practice.language.noPreference") : UiFormat.language(match.treatmentLanguage()))
                .setHeader(I18n.t("practice.column.language")).setAutoWidth(true);
        grid.addColumn(match -> UiFormat.availabilitySummary(
                        match.availabilityMode(), match.windows(), match.dateRangeAvailability()))
                .setHeader(I18n.t("practice.column.window")).setAutoWidth(true);
        grid.addColumn(match -> match.shortNotice()
                ? I18n.t("practice.value.yes") : I18n.t("practice.value.no"))
                .setHeader(I18n.t("practice.column.shortNotice")).setAutoWidth(true);
        grid.addColumn(match -> match.newPatient()
                ? I18n.t("practice.value.newPatient") : I18n.t("practice.value.existingPatient"))
                .setHeader(I18n.t("practice.column.patientStatus")).setAutoWidth(true);
        grid.addColumn(new ComponentRenderer<>(match -> {
            Button offer = new Button(I18n.t("practice.offer.button"), event -> confirmOffer(slot, match));
            offer.addThemeVariants(ButtonVariant.LUMO_PRIMARY, ButtonVariant.LUMO_SMALL);
            return offer;
        })).setHeader("").setAutoWidth(true);
        grid.setItems(matches);
        grid.setAllRowsVisible(true);
        grid.addClassName("workspace-grid");
        detail.add(grid);
    }

    private void confirmOffer(PortalViews.PracticeSlotView slot, PortalViews.PracticeMatchView match) {
        ConfirmDialog dialog = new ConfirmDialog();
        dialog.setHeader(I18n.t("practice.offer.header"));
        dialog.setText(I18n.t("practice.offer.text", match.patientDisplayName()));
        dialog.setCancelable(true);
        dialog.setCancelText(I18n.t("practice.common.back"));
        dialog.setConfirmText(I18n.t("practice.offer.send"));
        dialog.addConfirmListener(event -> runAction(() -> service.offerSlot(slot.id(), match.requestId()),
                I18n.t("practice.offer.success")));
        dialog.open();
    }

    private void confirmCancellation(PortalViews.PracticeSlotView slot) {
        ConfirmDialog dialog = new ConfirmDialog();
        dialog.setHeader(I18n.t("practice.cancelBooking.header"));
        dialog.setText(I18n.t("practice.cancelBooking.text"));
        dialog.setCancelable(true);
        dialog.setCancelText(I18n.t("practice.common.keep"));
        dialog.setConfirmText(I18n.t("practice.cancelBooking.confirm"));
        dialog.setConfirmButtonTheme("error primary");
        dialog.addConfirmListener(event -> runAction(() -> service.cancelBooking(slot.bookingId()),
                I18n.t("practice.cancelBooking.success")));
        dialog.open();
    }

    private void openRecurringQuotaDialog() {
        UUID idempotencyKey = UUID.randomUUID();
        LocalDate today = LocalDate.now();
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle(I18n.t("practice.quotas.dialog.title"));
        dialog.setWidth("min(48rem, calc(100vw - 2rem))");

        Paragraph explanation = new Paragraph(I18n.t("practice.quotas.dialog.intro"));
        explanation.addClassName("dialog-intro");
        ComboBox<Specialty> specialty = new ComboBox<>(I18n.t("practice.field.specialty"));
        specialty.setItems(Specialty.values());
        specialty.setItemLabelGenerator(UiFormat::specialty);
        specialty.setValue(Specialty.DERMATOLOGY);
        specialty.setRequiredIndicatorVisible(true);
        ComboBox<AppointmentType> type = new ComboBox<>(I18n.t("practice.field.appointmentType"));
        type.setItems(AppointmentType.values());
        type.setItemLabelGenerator(UiFormat::appointmentType);
        type.setValue(AppointmentType.SKIN_CANCER_SCREENING);
        type.setRequiredIndicatorVisible(true);
        ComboBox<DayOfWeek> weekday = new ComboBox<>(I18n.t("practice.quotas.field.weekday"));
        weekday.setItems(DayOfWeek.values());
        weekday.setItemLabelGenerator(UiFormat::weekday);
        weekday.setValue(DayOfWeek.MONDAY);
        weekday.setRequiredIndicatorVisible(true);
        TimePicker firstTime = new TimePicker(I18n.t("practice.quotas.field.firstTime"));
        firstTime.setLocale(UI.getCurrent().getLocale());
        firstTime.setStep(Duration.ofMinutes(15));
        firstTime.setValue(LocalTime.of(8, 0));
        firstTime.setRequiredIndicatorVisible(true);
        IntegerField duration = new IntegerField(I18n.t("practice.field.duration"));
        duration.setMin(5);
        duration.setMax(240);
        duration.setStepButtonsVisible(true);
        duration.setValue(20);
        duration.setRequiredIndicatorVisible(true);
        IntegerField slotsPerWeek = new IntegerField(I18n.t("practice.quotas.field.slotsPerWeek"));
        slotsPerWeek.setMin(1);
        slotsPerWeek.setMax(20);
        slotsPerWeek.setStepButtonsVisible(true);
        slotsPerWeek.setValue(3);
        slotsPerWeek.setRequiredIndicatorVisible(true);
        DatePicker validFrom = new DatePicker(I18n.t("practice.quotas.field.validFrom"));
        validFrom.setLocale(UI.getCurrent().getLocale());
        validFrom.setMin(today);
        validFrom.setValue(today.plusDays(1));
        validFrom.setRequiredIndicatorVisible(true);
        DatePicker validUntil = new DatePicker(I18n.t("practice.quotas.field.validUntil"));
        validUntil.setLocale(UI.getCurrent().getLocale());
        validUntil.setMin(validFrom.getValue());
        validUntil.setMax(validFrom.getValue().plusMonths(3));
        validUntil.setValue(validFrom.getValue().plusMonths(3));
        validUntil.setRequiredIndicatorVisible(true);
        validFrom.addValueChangeListener(event -> {
            LocalDate from = event.getValue();
            if (from == null) {
                return;
            }
            validUntil.setMin(from);
            validUntil.setMax(from.plusMonths(3));
            if (validUntil.getValue() == null || validUntil.getValue().isBefore(from)
                    || validUntil.getValue().isAfter(from.plusMonths(3))) {
                validUntil.setValue(from.plusMonths(3));
            }
        });
        MultiSelectComboBox<BillingType> billing = new MultiSelectComboBox<>(I18n.t("practice.field.billing"));
        billing.setItems(BillingType.values());
        billing.setItemLabelGenerator(UiFormat::billingType);
        billing.select(BillingType.STATUTORY);
        billing.setRequiredIndicatorVisible(true);
        Checkbox newPatients = new Checkbox(I18n.t("practice.field.newPatients"), true);
        TextArea costs = new TextArea(I18n.t("practice.field.costs"));
        costs.setPlaceholder(I18n.t("practice.field.costs.placeholder"));
        costs.setMaxLength(300);
        ResourceSelectors resources = resourceSelectors(null, null, null);

        Div form = new Div(specialty, type,
                resources.location(), resources.doctor(), resources.room(),
                weekday, firstTime, duration, slotsPerWeek,
                validFrom, validUntil, billing, newPatients, costs);
        form.addClassName("form-grid");
        billing.addClassName("full-span");
        newPatients.addClassName("full-span");
        costs.addClassName("full-span");
        dialog.add(explanation, form);

        Button save = new Button(I18n.t("practice.quotas.dialog.save"));
        save.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        save.setDisableOnClick(true);
        save.addClickListener(event -> {
            try {
                LocalDate from = require(validFrom.getValue(), I18n.t("practice.quotas.field.validFrom"));
                LocalDate until = require(validUntil.getValue(), I18n.t("practice.quotas.field.validUntil"));
                if (until.isBefore(from)) {
                    throw new PortalException(I18n.t("practice.quotas.validation.range"));
                }
                if (until.isAfter(from.plusMonths(3))) {
                    throw new PortalException(I18n.t("practice.quotas.validation.horizon"));
                }
                RecurringSlotQuotaCommand command = new RecurringSlotQuotaCommand(
                        idempotencyKey,
                        require(specialty.getValue(), I18n.t("practice.field.specialty")),
                        require(type.getValue(), I18n.t("practice.field.appointmentType")),
                        require(weekday.getValue(), I18n.t("practice.quotas.field.weekday")),
                        require(firstTime.getValue(), I18n.t("practice.quotas.field.firstTime")),
                        require(duration.getValue(), I18n.t("practice.meta.duration")),
                        require(slotsPerWeek.getValue(), I18n.t("practice.quotas.field.slotsPerWeek")),
                        from, until, Set.copyOf(billing.getSelectedItems()), newPatients.getValue(), costs.getValue(),
                        require(resources.location().getValue(), I18n.t("practice.resources.field.location")).id(),
                        require(resources.doctor().getValue(), I18n.t("practice.resources.field.doctor")).id(),
                        require(resources.room().getValue(), I18n.t("practice.resources.field.room")).id());
                RecurringSlotQuotaPreview preview = service.previewRecurringSlotQuota(command);
                if (preview.conflicts().isEmpty()) {
                    createRecurringQuota(dialog, save, command, List.of());
                } else {
                    openConflictResolutionDialog(dialog, save, command, preview);
                }
            } catch (RuntimeException exception) {
                save.setEnabled(true);
                error(I18n.userMessage(exception));
            }
        });
        Button close = new Button(I18n.t("practice.common.cancel"), event -> dialog.close());
        dialog.getFooter().add(close, save);
        dialog.open();
    }

    Dialog openConflictResolutionDialog(
            Dialog quotaDialog,
            Button quotaSave,
            RecurringSlotQuotaCommand command,
            RecurringSlotQuotaPreview preview) {
        Dialog conflictDialog = new Dialog();
        conflictDialog.setHeaderTitle(I18n.t("practice.quotas.conflict.title"));
        conflictDialog.setWidth("min(58rem, calc(100vw - 2rem))");

        Paragraph intro = new Paragraph(I18n.t("practice.quotas.conflict.intro"));
        intro.addClassName("dialog-intro");
        Paragraph summary = new Paragraph(I18n.t(
                "practice.quotas.conflict.summary", preview.conflicts().size(), preview.candidateCount()));
        summary.addClassName("muted");

        boolean containsProtectedAppointments = preview.conflicts().stream()
                .anyMatch(conflict -> !conflict.replacementAllowed());
        Div protectedNotice = new Div(
                VaadinIcon.LOCK.create(),
                new Paragraph(I18n.t("practice.quotas.conflict.protected.notice")));
        protectedNotice.addClassNames("notice-card", "quota-conflict-protected-notice");
        protectedNotice.setVisible(containsProtectedAppointments);

        Map<LocalDateTime, RadioButtonGroup<RecurringSlotConflictResolution>> choices = new LinkedHashMap<>();
        Div conflictList = new Div();
        conflictList.addClassName("quota-conflict-list");
        conflictList.getStyle()
                .set("display", "grid")
                .set("gap", "var(--lumo-space-m)")
                .set("max-height", "min(28rem, 55vh)")
                .set("overflow", "auto")
                .set("padding", "var(--lumo-space-xs)");

        preview.conflicts().forEach(conflict ->
                conflictList.add(conflictCard(conflict, choices)));
        conflictDialog.add(intro, summary, protectedNotice, conflictList);

        Button apply = new Button(I18n.t("practice.quotas.conflict.confirm"), event -> {
            List<RecurringSlotConflictDecision> decisions = preview.conflicts().stream()
                    .map(conflict -> conflictDecision(conflict, choices.get(conflict.recurringStartsAt())))
                    .toList();
            try {
                createRecurringQuota(quotaDialog, quotaSave, command, decisions);
                conflictDialog.close();
            } catch (RuntimeException exception) {
                error(I18n.userMessage(exception));
            }
        });
        apply.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        Button back = new Button(I18n.t("practice.quotas.conflict.cancel"), event -> {
            conflictDialog.close();
            quotaSave.setEnabled(true);
        });
        conflictDialog.addDialogCloseActionListener(event -> quotaSave.setEnabled(true));
        conflictDialog.getFooter().add(back, apply);
        conflictDialog.open();
        return conflictDialog;
    }

    private Div conflictCard(
            RecurringSlotConflictView conflict,
            Map<LocalDateTime, RadioButtonGroup<RecurringSlotConflictResolution>> choices) {
        Div card = new Div();
        card.addClassName("quota-conflict-card");
        card.getStyle()
                .set("border", "1px solid var(--lumo-contrast-20pct)")
                .set("border-radius", "var(--lumo-border-radius-m)")
                .set("padding", "var(--lumo-space-m)");

        H3 candidate = new H3(I18n.t(
                "practice.quotas.conflict.candidate",
                UiFormat.dateTime(conflict.recurringStartsAt()),
                conflict.recurringDurationMinutes()));
        candidate.getStyle().set("margin-top", "0");
        Div existing = new Div();
        existing.addClassName("quota-conflict-existing");
        conflict.existingConflicts().forEach(item -> existing.add(conflictItem(item)));
        card.add(candidate, existing);

        if (conflict.replacementAllowed()) {
            RadioButtonGroup<RecurringSlotConflictResolution> decision = new RadioButtonGroup<>();
            decision.setLabel(I18n.t("practice.quotas.conflict.decision.label"));
            decision.setItems(
                    RecurringSlotConflictResolution.SKIP_RECURRING,
                    RecurringSlotConflictResolution.CANCEL_SINGLE_SLOTS);
            decision.setItemLabelGenerator(resolution -> I18n.t(resolution
                    == RecurringSlotConflictResolution.SKIP_RECURRING
                    ? "practice.quotas.conflict.decision.skip"
                    : "practice.quotas.conflict.decision.cancel"));
            decision.setValue(RecurringSlotConflictResolution.SKIP_RECURRING);
            decision.addClassName("quota-conflict-decision");
            choices.put(conflict.recurringStartsAt(), decision);
            card.add(decision);
        } else {
            Paragraph forced = new Paragraph(I18n.t("practice.quotas.conflict.forced"));
            forced.addClassName("strong-text");
            card.add(forced);
        }
        return card;
    }

    private Div conflictItem(RecurringSlotConflictItemView item) {
        String kind = I18n.t(conflictKindKey(item.kind()));
        Div conflict = new Div();
        conflict.addClassName("quota-conflict-item");
        conflict.add(new Span(I18n.t(
                "practice.quotas.conflict.item.summary",
                kind,
                UiFormat.dateTime(item.startsAt()),
                item.durationMinutes())));
        if (item.patientReference() != null && !item.patientReference().isBlank()) {
            Span patient = new Span(I18n.t(
                    "practice.quotas.conflict.patient", item.patientReference()));
            patient.addClassName("muted");
            patient.getStyle().set("display", "block");
            conflict.add(patient);
        }
        return conflict;
    }

    private String conflictKindKey(RecurringSlotConflictKind kind) {
        return switch (kind) {
            case FREE_SINGLE_SLOT -> "practice.quotas.conflict.kind.free";
            case OFFERED_SLOT -> "practice.quotas.conflict.kind.offered";
            case BOOKED_SLOT -> "practice.quotas.conflict.kind.booked";
            case CONFIRMED_PRACTICE_APPOINTMENT -> "practice.quotas.conflict.kind.stock";
            case RECURRING_SLOT -> "practice.quotas.conflict.kind.recurring";
        };
    }

    RecurringSlotConflictDecision conflictDecision(
            RecurringSlotConflictView conflict,
            RadioButtonGroup<RecurringSlotConflictResolution> choice) {
        RecurringSlotConflictResolution resolution = conflict.replacementAllowed() && choice != null
                ? choice.getValue()
                : RecurringSlotConflictResolution.SKIP_RECURRING;
        Set<UUID> expectedSlotIds = resolution == RecurringSlotConflictResolution.CANCEL_SINGLE_SLOTS
                ? conflict.existingConflicts().stream()
                        .filter(RecurringSlotConflictItemView::deletable)
                        .map(RecurringSlotConflictItemView::id)
                        .collect(java.util.stream.Collectors.toUnmodifiableSet())
                : Set.of();
        return new RecurringSlotConflictDecision(
                conflict.recurringStartsAt(), resolution, expectedSlotIds);
    }

    private void createRecurringQuota(
            Dialog quotaDialog,
            Button quotaSave,
            RecurringSlotQuotaCommand command,
            List<RecurringSlotConflictDecision> decisions) {
        try {
            var receipt = service.createRecurringSlotQuota(command, decisions);
            quotaDialog.close();
            refresh();
            success(receipt.alreadyExisted()
                    ? I18n.t("practice.quotas.existing")
                    : I18n.t("practice.quotas.success.created",
                            receipt.generatedSlots(), receipt.skippedConflicts()));
        } catch (RuntimeException exception) {
            quotaSave.setEnabled(true);
            throw exception;
        }
    }

    private void confirmQuotaDeactivation(PortalViews.RecurringSlotQuotaView quota) {
        ConfirmDialog dialog = new ConfirmDialog();
        dialog.setHeader(I18n.t("practice.quotas.deactivate.header"));
        dialog.setText(I18n.t("practice.quotas.deactivate.text"));
        dialog.setCancelable(true);
        dialog.setCancelText(I18n.t("practice.common.keep"));
        dialog.setConfirmText(I18n.t("practice.quotas.deactivate.confirm"));
        dialog.setConfirmButtonTheme("error primary");
        dialog.addConfirmListener(event -> {
            try {
                var result = service.deactivateRecurringSlotQuota(quota.id());
                refresh();
                success(I18n.t("practice.quotas.deactivate.success",
                        result.cancelledAvailableSlots(), result.preservedOfferedOrBookedSlots()));
            } catch (RuntimeException exception) {
                error(I18n.userMessage(exception));
            }
        });
        dialog.open();
    }

    private void openCreateDialog() {
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle(I18n.t("practice.createSlot.title"));
        dialog.setWidth("min(46rem, calc(100vw - 2rem))");

        ComboBox<Specialty> specialty = new ComboBox<>(I18n.t("practice.field.specialty"));
        specialty.setItems(Specialty.values());
        specialty.setItemLabelGenerator(UiFormat::specialty);
        specialty.setValue(Specialty.DERMATOLOGY);
        specialty.setRequiredIndicatorVisible(true);
        ComboBox<AppointmentType> type = new ComboBox<>(I18n.t("practice.field.appointmentType"));
        type.setItems(AppointmentType.values());
        type.setItemLabelGenerator(UiFormat::appointmentType);
        type.setValue(AppointmentType.SKIN_CANCER_SCREENING);
        type.setRequiredIndicatorVisible(true);
        DatePicker date = new DatePicker(I18n.t("practice.field.date"));
        date.setLocale(UI.getCurrent().getLocale());
        date.setMin(LocalDate.now());
        date.setValue(LocalDate.now().plusDays(1));
        date.setRequiredIndicatorVisible(true);
        TimePicker time = new TimePicker(I18n.t("practice.field.time"));
        time.setLocale(UI.getCurrent().getLocale());
        time.setStep(Duration.ofMinutes(15));
        time.setValue(LocalTime.of(10, 30));
        time.setRequiredIndicatorVisible(true);
        IntegerField duration = new IntegerField(I18n.t("practice.field.duration"));
        duration.setMin(5);
        duration.setMax(240);
        duration.setStepButtonsVisible(true);
        duration.setValue(20);
        duration.setRequiredIndicatorVisible(true);
        MultiSelectComboBox<BillingType> billing = new MultiSelectComboBox<>(I18n.t("practice.field.billing"));
        billing.setItems(BillingType.values());
        billing.setItemLabelGenerator(UiFormat::billingType);
        billing.select(BillingType.STATUTORY);
        billing.setRequiredIndicatorVisible(true);
        Checkbox newPatients = new Checkbox(I18n.t("practice.field.newPatients"), true);
        TextArea costs = new TextArea(I18n.t("practice.field.costs"));
        costs.setPlaceholder(I18n.t("practice.field.costs.placeholder"));
        costs.setMaxLength(300);
        ResourceSelectors resources = resourceSelectors(null, null, null);

        Div form = new Div(specialty, type,
                resources.location(), resources.doctor(), resources.room(),
                date, time, duration, billing, newPatients, costs);
        form.addClassName("form-grid");
        billing.addClassName("full-span");
        costs.addClassName("full-span");
        newPatients.addClassName("full-span");
        dialog.add(form);

        Button save = new Button(I18n.t("practice.createSlot.save"), event -> {
            try {
                LocalDateTime startsAt = LocalDateTime.of(
                        require(date.getValue(), I18n.t("practice.field.date")),
                        require(time.getValue(), I18n.t("practice.field.time")));
                service.createSlot(new SlotCommand(
                        require(specialty.getValue(), I18n.t("practice.field.specialty")),
                        require(type.getValue(), I18n.t("practice.field.appointmentType")), startsAt,
                        require(duration.getValue(), I18n.t("practice.meta.duration")), Set.copyOf(billing.getSelectedItems()),
                        newPatients.getValue(), costs.getValue(),
                        require(resources.location().getValue(), I18n.t("practice.resources.field.location")).id(),
                        require(resources.doctor().getValue(), I18n.t("practice.resources.field.doctor")).id(),
                        require(resources.room().getValue(), I18n.t("practice.resources.field.room")).id()));
                dialog.close();
                selectedSlotId = null;
                refresh();
                success(I18n.t("practice.createSlot.success"));
            } catch (RuntimeException exception) {
                error(I18n.userMessage(exception));
            }
        });
        save.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        Button close = new Button(I18n.t("practice.common.cancel"), event -> dialog.close());
        dialog.getFooter().add(close, save);
        dialog.open();
    }

    private void runAction(Runnable action, String successMessage) {
        try {
            action.run();
            refresh();
            success(successMessage);
        } catch (PortalException exception) {
            error(I18n.userMessage(exception));
        }
    }

    private StatusBadge status(SlotStatus status) {
        StatusBadge.Tone tone = switch (status) {
            case AVAILABLE -> StatusBadge.Tone.INFO;
            case OFFERED -> StatusBadge.Tone.WARNING;
            case BOOKED -> StatusBadge.Tone.SUCCESS;
            case CANCELLED -> StatusBadge.Tone.DANGER;
        };
        return StatusBadge.of(UiFormat.slotStatus(status), tone);
    }

    private StatusBadge quotaStatus(PortalViews.RecurringSlotQuotaView quota) {
        if (quota.status() == RecurringSlotQuotaStatus.CANCELLED) {
            return StatusBadge.of(I18n.t("practice.quotas.status.cancelled"), StatusBadge.Tone.NEUTRAL);
        }
        if (quota.validUntil().isBefore(LocalDate.now())) {
            return StatusBadge.of(I18n.t("practice.quotas.status.ended"), StatusBadge.Tone.NEUTRAL);
        }
        return StatusBadge.of(I18n.t("practice.quotas.status.active"), StatusBadge.Tone.SUCCESS);
    }

    private StatusBadge appointmentStatus(PracticeAppointmentStatus status) {
        StatusBadge.Tone tone = switch (status) {
            case SCHEDULED -> StatusBadge.Tone.INFO;
            case RELEASED -> StatusBadge.Tone.SUCCESS;
            case CANCELLED -> StatusBadge.Tone.DANGER;
        };
        String label = switch (status) {
            case SCHEDULED -> I18n.t("practice.status.scheduled");
            case RELEASED -> I18n.t("practice.status.released");
            case CANCELLED -> I18n.t("practice.status.cancelled");
        };
        return StatusBadge.of(label, tone);
    }

    private boolean isFuture(PortalViews.PracticeAppointmentView appointment) {
        return appointment.startsAt().isAfter(LocalDateTime.now());
    }

    private LocalDateTime futureDateTime(DatePicker date, TimePicker time) {
        LocalDateTime startsAt = LocalDateTime.of(
                require(date.getValue(), I18n.t("practice.field.date")),
                require(time.getValue(), I18n.t("practice.field.time")));
        if (!startsAt.isAfter(LocalDateTime.now())) {
            throw new PortalException(I18n.t("practice.validation.future"));
        }
        return startsAt;
    }

    private Div meta(String label, String value) {
        Div item = new Div(new Span(label), strong(value));
        item.addClassName("metadata-item");
        return item;
    }

    private Div infoBlock(String title, String text) {
        Div block = new Div(new H3(title), new Paragraph(text));
        block.addClassName("info-block");
        return block;
    }

    private Div emptyState(String title, String text) {
        Div empty = new Div(VaadinIcon.SEARCH.create(), new Div(strong(title), new Paragraph(text)));
        empty.addClassName("empty-state");
        return empty;
    }

    private ResourceSelectors resourceSelectors(UUID locationId, UUID doctorId, UUID roomId) {
        if (practiceResources == null) {
            practiceResources = service.ownPracticeResources();
        }
        ComboBox<PortalViews.PracticeLocationView> location = locationSelector();
        ComboBox<PortalViews.PracticeDoctorView> doctor = new ComboBox<>(
                I18n.t("practice.resources.field.doctor"));
        List<PortalViews.PracticeDoctorView> doctors = practiceResources.doctors().stream()
                .filter(PortalViews.PracticeDoctorView::active)
                .toList();
        doctor.setItems(doctors);
        doctor.setItemLabelGenerator(PortalViews.PracticeDoctorView::displayName);
        doctor.setRequiredIndicatorVisible(true);

        ComboBox<PortalViews.PracticeRoomView> room = new ComboBox<>(
                I18n.t("practice.resources.field.room"));
        room.setItemLabelGenerator(PortalViews.PracticeRoomView::name);
        room.setRequiredIndicatorVisible(true);

        PortalViews.PracticeLocationView selectedLocation = findLocation(locationId);
        if (selectedLocation == null) {
            selectedLocation = practiceResources.locations().stream()
                    .filter(PortalViews.PracticeLocationView::active)
                    .filter(PortalViews.PracticeLocationView::primaryLocation)
                    .findFirst()
                    .orElseGet(() -> practiceResources.locations().stream()
                            .filter(PortalViews.PracticeLocationView::active)
                            .findFirst().orElse(null));
        }
        if (selectedLocation == null) {
            location.clear();
        } else {
            location.setValue(selectedLocation);
        }
        PortalViews.PracticeDoctorView selectedDoctor = doctors.stream()
                .filter(value -> value.id().equals(doctorId))
                .findFirst()
                .orElse(doctors.isEmpty() ? null : doctors.getFirst());
        if (selectedDoctor == null) {
            doctor.clear();
        } else {
            doctor.setValue(selectedDoctor);
        }
        updateRoomSelector(room, selectedLocation, roomId);
        location.addValueChangeListener(event -> updateRoomSelector(room, event.getValue(), null));
        return new ResourceSelectors(location, doctor, room);
    }

    private ComboBox<PortalViews.PracticeLocationView> locationSelector() {
        if (practiceResources == null) {
            practiceResources = service.ownPracticeResources();
        }
        ComboBox<PortalViews.PracticeLocationView> location = new ComboBox<>(
                I18n.t("practice.resources.field.location"));
        List<PortalViews.PracticeLocationView> locations = practiceResources.locations().stream()
                .filter(PortalViews.PracticeLocationView::active)
                .toList();
        location.setItems(locations);
        location.setItemLabelGenerator(value -> value.name() + " · " + value.city());
        location.setRequiredIndicatorVisible(true);
        PortalViews.PracticeLocationView defaultLocation = locations.stream()
                .filter(PortalViews.PracticeLocationView::primaryLocation)
                .findFirst()
                .orElse(locations.isEmpty() ? null : locations.getFirst());
        if (defaultLocation != null) {
            location.setValue(defaultLocation);
        }
        return location;
    }

    private PortalViews.PracticeLocationView findLocation(UUID id) {
        if (id == null || practiceResources == null) {
            return null;
        }
        return practiceResources.locations().stream()
                .filter(PortalViews.PracticeLocationView::active)
                .filter(location -> location.id().equals(id))
                .findFirst()
                .orElse(null);
    }

    private void updateRoomSelector(
            ComboBox<PortalViews.PracticeRoomView> room,
            PortalViews.PracticeLocationView location,
            UUID preferredRoomId) {
        List<PortalViews.PracticeRoomView> rooms = location == null || practiceResources == null
                ? List.of()
                : practiceResources.rooms().stream()
                        .filter(PortalViews.PracticeRoomView::active)
                        .filter(value -> value.locationId().equals(location.id()))
                        .toList();
        room.setItems(rooms);
        room.setEnabled(location != null);
        PortalViews.PracticeRoomView selectedRoom = rooms.stream()
                .filter(value -> value.id().equals(preferredRoomId))
                .findFirst()
                .orElse(rooms.isEmpty() ? null : rooms.getFirst());
        if (selectedRoom == null) {
            room.clear();
        } else {
            room.setValue(selectedRoom);
        }
    }

    private String resourceSummary(String location, String doctor, String room) {
        return I18n.t("practice.resources.summary",
                resourceValue(location), resourceValue(doctor), resourceValue(room));
    }

    private String resourceValue(String value) {
        return value == null || value.isBlank() ? "–" : value;
    }

    private <T> T require(T value, String label) {
        if (value == null) throw new PortalException(I18n.t("practice.validation.required", label));
        return value;
    }

    private String requireText(String value, String label) {
        if (value == null || value.isBlank()) {
            throw new PortalException(I18n.t("practice.validation.required", label));
        }
        return value.strip();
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
        Notification notification = Notification.show(message == null ? I18n.t("practice.error.fallback") : message,
                5000, Notification.Position.TOP_CENTER);
        notification.addThemeVariants(NotificationVariant.LUMO_ERROR);
    }

    private record ResourceSelectors(
            ComboBox<PortalViews.PracticeLocationView> location,
            ComboBox<PortalViews.PracticeDoctorView> doctor,
            ComboBox<PortalViews.PracticeRoomView> room) {
    }
}
