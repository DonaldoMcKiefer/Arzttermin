package com.kiefer.arzttermin.ui;

import com.kiefer.arzttermin.domain.*;
import com.kiefer.arzttermin.service.PortalException;
import com.kiefer.arzttermin.service.PortalWorkflowService;
import com.kiefer.arzttermin.service.dto.PortalViews;
import com.kiefer.arzttermin.service.dto.PracticeAppointmentCommand;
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
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.component.timepicker.TimePicker;
import com.vaadin.flow.data.renderer.ComponentRenderer;
import com.vaadin.flow.router.HasDynamicTitle;
import com.vaadin.flow.router.Route;
import jakarta.annotation.security.RolesAllowed;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Route(value = "practice", layout = MainLayout.class)
@RolesAllowed("PRACTICE")
@CssImport("./themes/terminfinder/views/workspaces.css")
public class PracticeView extends Composite<Div> implements HasDynamicTitle {

    private final PortalWorkflowService service;
    private final Grid<PortalViews.PracticeAppointmentView> appointmentGrid =
            new Grid<>(PortalViews.PracticeAppointmentView.class, false);
    private final Div appointmentDetail = new Div();
    private final Grid<PortalViews.PracticeSlotView> slotGrid = new Grid<>(PortalViews.PracticeSlotView.class, false);
    private final Div demandNotice = new Div();
    private final Div detail = new Div();
    private final MultiSelectComboBox<SupportedLanguage> treatmentLanguages = new MultiSelectComboBox<>();
    private UUID selectedAppointmentId;
    private UUID selectedSlotId;

    public PracticeView(PortalWorkflowService service) {
        this.service = service;
        Div page = getContent();
        page.addClassNames("content-page", "workspace-page");
        page.add(header(), demandNotice, languageProfile(), calendarNotice(),
                appointmentsPanel(), appointmentDetail, slotsPanel(), detail);
        demandNotice.addClassNames("notice-card", "practice-demand-card");
        appointmentDetail.addClassName("workspace-detail");
        detail.addClassName("workspace-detail");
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

    private Div calendarNotice() {
        Div notice = new Div();
        notice.addClassNames("notice-card", "calendar-notice");
        Icon icon = VaadinIcon.CALENDAR_CLOCK.create();
        Div text = new Div(strong(I18n.t("practice.calendar.title")),
                new Paragraph(I18n.t("practice.calendar.body")));
        notice.add(icon, text);
        return notice;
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
        H2 title = new H2(I18n.t("practice.slots.title"));
        Paragraph hint = new Paragraph(I18n.t("practice.slots.intro"));
        hint.addClassName("muted");
        panel.add(title, hint, slotGrid);
        return panel;
    }

    private void configureSlotGrid() {
        slotGrid.addColumn(slot -> UiFormat.appointmentType(slot.appointmentType())).setHeader(I18n.t("practice.column.appointment")).setAutoWidth(true).setFlexGrow(1);
        slotGrid.addColumn(slot -> UiFormat.dateTime(slot.startsAt())).setHeader(I18n.t("practice.column.time")).setAutoWidth(true);
        slotGrid.addColumn(slot -> UiFormat.billing(slot.acceptedBillingTypes())).setHeader(I18n.t("practice.column.billing")).setAutoWidth(true);
        slotGrid.addColumn(new ComponentRenderer<>(slot -> status(slot.status()))).setHeader(I18n.t("practice.column.status")).setAutoWidth(true);
        slotGrid.addColumn(new ComponentRenderer<>(slot -> {
            Button select = new Button(I18n.t("practice.column.open"), event -> selectSlot(slot.id()));
            select.addThemeVariants(ButtonVariant.LUMO_TERTIARY_INLINE);
            return select;
        })).setHeader("").setAutoWidth(true).setFlexGrow(0);
        slotGrid.setAllRowsVisible(true);
        slotGrid.addClassName("workspace-grid");
    }

    private void refresh() {
        renderDemandNotice();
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
                meta(I18n.t("practice.meta.duration"), I18n.t("practice.duration.minutes", appointment.durationMinutes())));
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

        Div form = new Div(patientReference, specialty, type, date, time, duration);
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
                        startsAt, require(duration.getValue(), I18n.t("practice.meta.duration")));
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
                meta(I18n.t("practice.meta.costs"), slot.treatmentCostInformation()));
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

        Div form = new Div(specialty, type, date, time, duration, billing, newPatients, costs);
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
                        newPatients.getValue(), costs.getValue()));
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
}
