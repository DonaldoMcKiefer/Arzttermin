package com.kiefer.arzttermin.ui;

import com.kiefer.arzttermin.domain.*;
import com.kiefer.arzttermin.service.PortalException;
import com.kiefer.arzttermin.service.PortalWorkflowService;
import com.kiefer.arzttermin.service.dto.PortalViews;
import com.kiefer.arzttermin.service.dto.PracticeAppointmentCommand;
import com.kiefer.arzttermin.service.dto.ReleaseAppointmentCommand;
import com.kiefer.arzttermin.service.dto.SlotCommand;
import com.kiefer.arzttermin.ui.component.StatusBadge;
import com.vaadin.flow.component.Composite;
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
import com.vaadin.flow.router.PageTitle;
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
@PageTitle("Praxis-Termine | Terminfinder")
@RolesAllowed("PRACTICE")
@CssImport("./themes/terminfinder/views/workspaces.css")
public class PracticeView extends Composite<Div> {

    private final PortalWorkflowService service;
    private final Grid<PortalViews.PracticeAppointmentView> appointmentGrid =
            new Grid<>(PortalViews.PracticeAppointmentView.class, false);
    private final Div appointmentDetail = new Div();
    private final Grid<PortalViews.PracticeSlotView> slotGrid = new Grid<>(PortalViews.PracticeSlotView.class, false);
    private final Div detail = new Div();
    private UUID selectedAppointmentId;
    private UUID selectedSlotId;

    public PracticeView(PortalWorkflowService service) {
        this.service = service;
        Div page = getContent();
        page.addClassNames("content-page", "workspace-page");
        page.add(header(), calendarNotice(), appointmentsPanel(), appointmentDetail, slotsPanel(), detail);
        appointmentDetail.addClassName("workspace-detail");
        detail.addClassName("workspace-detail");
        configureAppointmentGrid();
        configureSlotGrid();
        refresh();
    }

    private Div header() {
        Div copy = new Div();
        copy.add(new Div("PRAXISANSICHT"), new H1("Termine verwalten und Ausfälle neu vergeben"),
                new Paragraph("Pflegen Sie Bestandstermine und geben Sie frei gewordene Zeiten direkt für passende Anfragen frei."));
        copy.getComponentAt(0).addClassName("eyebrow");
        copy.getComponentAt(2).addClassName("page-lead");
        Button add = new Button("Freien Termin anlegen", VaadinIcon.PLUS.create(), event -> openCreateDialog());
        add.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        Div header = new Div(copy, add);
        header.addClassName("workspace-header");
        return header;
    }

    private Div calendarNotice() {
        Div notice = new Div();
        notice.addClassNames("notice-card", "calendar-notice");
        Icon icon = VaadinIcon.CALENDAR_CLOCK.create();
        Div text = new Div(strong("Lokaler Demo-Kalender"),
                new Paragraph("Keine Praxissoftware verbunden. Termine werden für den Pilotbetrieb manuell verwaltet."));
        notice.add(icon, text);
        return notice;
    }

    private Div appointmentsPanel() {
        Div panel = new Div();
        panel.addClassName("workspace-card");

        Div copy = new Div(new H2("Bestandstermine"),
                new Paragraph("Verwalten Sie geplante Termine oder geben Sie einen ausgefallenen Termin als freien Portal-Termin frei."));
        copy.getComponentAt(1).addClassName("muted");
        Button add = new Button("Bestandstermin anlegen", VaadinIcon.CALENDAR.create(),
                event -> openAppointmentDialog(null));
        add.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        Div heading = new Div(copy, add);
        heading.addClassName("panel-heading");

        panel.add(heading, appointmentGrid);
        return panel;
    }

    private void configureAppointmentGrid() {
        appointmentGrid.addColumn(PortalViews.PracticeAppointmentView::patientReference)
                .setHeader("Patientenreferenz").setAutoWidth(true).setFlexGrow(1);
        appointmentGrid.addColumn(appointment -> appointment.appointmentType().getLabel())
                .setHeader("Termin").setAutoWidth(true).setFlexGrow(1);
        appointmentGrid.addColumn(appointment -> UiFormat.dateTime(appointment.startsAt()))
                .setHeader("Zeitpunkt").setAutoWidth(true);
        appointmentGrid.addColumn(appointment -> appointment.durationMinutes() + " Min.")
                .setHeader("Dauer").setAutoWidth(true).setFlexGrow(0);
        appointmentGrid.addColumn(new ComponentRenderer<>(appointment -> appointmentStatus(appointment.status())))
                .setHeader("Status").setAutoWidth(true);
        appointmentGrid.addColumn(new ComponentRenderer<>(appointment -> {
            Button select = new Button("Öffnen", event -> selectAppointment(appointment.id()));
            select.addThemeVariants(ButtonVariant.LUMO_TERTIARY_INLINE);
            select.setAriaLabel("Bestandstermin von " + appointment.patientReference() + " öffnen");
            return select;
        })).setHeader("").setAutoWidth(true).setFlexGrow(0);
        appointmentGrid.setAllRowsVisible(true);
        appointmentGrid.addClassName("workspace-grid");
    }

    private Div slotsPanel() {
        Div panel = new Div();
        panel.addClassName("workspace-card");
        H2 title = new H2("Freigegebene Termine");
        Paragraph hint = new Paragraph("Wählen Sie einen freien Termin, um passende Anfragen zu sehen.");
        hint.addClassName("muted");
        panel.add(title, hint, slotGrid);
        return panel;
    }

    private void configureSlotGrid() {
        slotGrid.addColumn(slot -> slot.appointmentType().getLabel()).setHeader("Termin").setAutoWidth(true).setFlexGrow(1);
        slotGrid.addColumn(slot -> UiFormat.dateTime(slot.startsAt())).setHeader("Zeitpunkt").setAutoWidth(true);
        slotGrid.addColumn(slot -> UiFormat.billing(slot.acceptedBillingTypes())).setHeader("Abrechnung").setAutoWidth(true);
        slotGrid.addColumn(new ComponentRenderer<>(slot -> status(slot.status()))).setHeader("Status").setAutoWidth(true);
        slotGrid.addColumn(new ComponentRenderer<>(slot -> {
            Button select = new Button("Öffnen", event -> selectSlot(slot.id()));
            select.addThemeVariants(ButtonVariant.LUMO_TERTIARY_INLINE);
            return select;
        })).setHeader("").setAutoWidth(true).setFlexGrow(0);
        slotGrid.setAllRowsVisible(true);
        slotGrid.addClassName("workspace-grid");
    }

    private void refresh() {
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

    private void selectAppointment(UUID id) {
        selectedAppointmentId = id;
        service.practiceAppointments().stream().filter(appointment -> appointment.id().equals(id)).findFirst()
                .ifPresent(this::renderAppointmentDetail);
    }

    private void renderAppointmentDetail(PortalViews.PracticeAppointmentView appointment) {
        appointmentDetail.removeAll();
        Div heading = new Div();
        heading.addClassName("detail-heading");
        Div title = new Div(new H2(appointment.appointmentType().getLabel()),
                new Paragraph("Bestandstermin · " + UiFormat.dateTime(appointment.startsAt())
                        + " · " + appointment.durationMinutes() + " Minuten"));
        heading.add(title, appointmentStatus(appointment.status()));
        appointmentDetail.add(heading, appointmentMetadata(appointment));

        if (appointment.status() == PracticeAppointmentStatus.SCHEDULED) {
            if (isFuture(appointment)) {
                appointmentDetail.add(appointmentActions(appointment));
            } else {
                appointmentDetail.add(infoBlock("Vergangener Bestandstermin",
                        "Vergangene Termine bleiben zur Nachvollziehbarkeit sichtbar und können nicht mehr geändert werden."));
            }
        } else if (appointment.status() == PracticeAppointmentStatus.RELEASED) {
            Div released = infoBlock("Als freier Termin veröffentlicht",
                    "Der Ausfall wurde in die Liste der freigegebenen Portal-Termine übernommen.");
            if (appointment.releasedSlotId() != null) {
                Button open = new Button("Freigegebenen Termin öffnen", VaadinIcon.EXTERNAL_LINK.create(),
                        event -> openReleasedSlot(appointment.releasedSlotId()));
                open.addThemeVariants(ButtonVariant.LUMO_PRIMARY, ButtonVariant.LUMO_SMALL);
                released.add(open);
            }
            appointmentDetail.add(released);
        } else {
            appointmentDetail.add(infoBlock("Bestandstermin abgesagt",
                    "Der Termin ist abgeschlossen und kann nicht mehr bearbeitet oder freigegeben werden."));
        }
    }

    private Div appointmentMetadata(PortalViews.PracticeAppointmentView appointment) {
        Div data = new Div();
        data.addClassName("metadata-grid");
        data.add(meta("Patientenreferenz", appointment.patientReference()),
                meta("Fachrichtung", appointment.specialty().getLabel()),
                meta("Zeitpunkt", UiFormat.dateTime(appointment.startsAt())),
                meta("Dauer", appointment.durationMinutes() + " Minuten"));
        if (appointment.releasedSlotStatus() != null) {
            data.add(meta("Portal-Termin", UiFormat.slotStatus(appointment.releasedSlotStatus())));
        }
        return data;
    }

    private Div appointmentActions(PortalViews.PracticeAppointmentView appointment) {
        Button edit = new Button("Bearbeiten", VaadinIcon.EDIT.create(),
                event -> openAppointmentDialog(appointment));
        Button release = new Button("Ausfall als freien Termin freigeben", VaadinIcon.CALENDAR_CLOCK.create(),
                event -> openReleaseDialog(appointment));
        release.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        Button cancel = new Button("Bestandstermin absagen", VaadinIcon.CLOSE_CIRCLE.create(),
                event -> confirmAppointmentCancellation(appointment));
        cancel.addThemeVariants(ButtonVariant.LUMO_ERROR, ButtonVariant.LUMO_TERTIARY);

        Div actions = new Div(edit, release, cancel);
        actions.addClassName("detail-actions");
        actions.getElement().setAttribute("role", "group");
        actions.getElement().setAttribute("aria-label", "Aktionen für diesen Bestandstermin");
        return actions;
    }

    private void openAppointmentDialog(PortalViews.PracticeAppointmentView appointment) {
        boolean editing = appointment != null;
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle(editing ? "Bestandstermin bearbeiten" : "Bestandstermin anlegen");
        dialog.setWidth("min(46rem, calc(100vw - 2rem))");

        TextField patientReference = new TextField("Patientenreferenz");
        patientReference.setRequiredIndicatorVisible(true);
        patientReference.setMaxLength(160);
        patientReference.setHelperText("Kürzel oder interne Referenz; keine medizinischen Angaben");
        patientReference.addClassName("full-span");
        ComboBox<Specialty> specialty = new ComboBox<>("Fachrichtung");
        specialty.setItems(Specialty.values());
        specialty.setItemLabelGenerator(Specialty::getLabel);
        specialty.setRequiredIndicatorVisible(true);
        ComboBox<AppointmentType> type = new ComboBox<>("Terminart");
        type.setItems(AppointmentType.values());
        type.setItemLabelGenerator(AppointmentType::getLabel);
        type.setRequiredIndicatorVisible(true);
        DatePicker date = new DatePicker("Datum");
        date.setLocale(UiFormat.GERMAN);
        date.setMin(LocalDate.now());
        date.setRequiredIndicatorVisible(true);
        TimePicker time = new TimePicker("Uhrzeit");
        time.setStep(Duration.ofMinutes(15));
        time.setRequiredIndicatorVisible(true);
        IntegerField duration = new IntegerField("Dauer (Minuten)");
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

        Button save = new Button(editing ? "Änderungen speichern" : "Bestandstermin anlegen", event -> {
            try {
                LocalDateTime startsAt = futureDateTime(date, time);
                PracticeAppointmentCommand command = new PracticeAppointmentCommand(
                        requireText(patientReference.getValue(), "Patientenreferenz"),
                        require(specialty.getValue(), "Fachrichtung"), require(type.getValue(), "Terminart"),
                        startsAt, require(duration.getValue(), "Dauer"));
                if (editing) {
                    service.updatePracticeAppointment(appointment.id(), command);
                    selectedAppointmentId = appointment.id();
                } else {
                    selectedAppointmentId = service.createPracticeAppointment(command);
                }
                dialog.close();
                refresh();
                success(editing ? "Bestandstermin wurde aktualisiert." : "Bestandstermin wurde angelegt.");
            } catch (RuntimeException exception) {
                error(exception.getMessage());
            }
        });
        save.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        Button close = new Button("Abbrechen", event -> dialog.close());
        dialog.getFooter().add(close, save);
        dialog.open();
        patientReference.focus();
    }

    private void openReleaseDialog(PortalViews.PracticeAppointmentView appointment) {
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle("Ausfall als freien Termin freigeben");
        dialog.setWidth("min(42rem, calc(100vw - 2rem))");

        Paragraph explanation = new Paragraph("Der Bestandstermin wird abgeschlossen und mit demselben Zeitpunkt und derselben Terminart als freier Portal-Termin veröffentlicht.");
        explanation.addClassName("dialog-intro");
        MultiSelectComboBox<BillingType> billing = new MultiSelectComboBox<>("Akzeptierte Abrechnungsarten");
        billing.setItems(BillingType.values());
        billing.setItemLabelGenerator(BillingType::getLabel);
        billing.setRequiredIndicatorVisible(true);
        billing.select(BillingType.STATUTORY);
        Checkbox newPatients = new Checkbox("Neupatientinnen und Neupatienten zulassen", true);
        TextArea costs = new TextArea("Hinweis zu möglichen Behandlungskosten");
        costs.setPlaceholder("Leer lassen für einen passenden Standardhinweis");
        costs.setMaxLength(300);

        Div form = new Div(billing, newPatients, costs);
        form.addClassName("form-grid");
        billing.addClassName("full-span");
        newPatients.addClassName("full-span");
        costs.addClassName("full-span");
        dialog.add(explanation, form);

        Button release = new Button("Freien Termin veröffentlichen", event -> {
            try {
                Set<BillingType> selectedBilling = Set.copyOf(billing.getSelectedItems());
                if (selectedBilling.isEmpty()) {
                    throw new PortalException("Mindestens eine Abrechnungsart ist erforderlich.");
                }
                UUID slotId = service.releasePracticeAppointment(appointment.id(), new ReleaseAppointmentCommand(
                        selectedBilling, newPatients.getValue(), costs.getValue()));
                selectedAppointmentId = appointment.id();
                selectedSlotId = slotId;
                dialog.close();
                refresh();
                success("Der Ausfall wurde als freier Termin veröffentlicht.");
            } catch (RuntimeException exception) {
                error(exception.getMessage());
            }
        });
        release.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        Button close = new Button("Abbrechen", event -> dialog.close());
        dialog.getFooter().add(close, release);
        dialog.open();
        billing.focus();
    }

    private void confirmAppointmentCancellation(PortalViews.PracticeAppointmentView appointment) {
        ConfirmDialog dialog = new ConfirmDialog();
        dialog.setHeader("Bestandstermin absagen?");
        dialog.setText("Der Termin von " + appointment.patientReference()
                + " wird als abgesagt markiert und nicht als freier Termin veröffentlicht.");
        dialog.setCancelable(true);
        dialog.setCancelText("Behalten");
        dialog.setConfirmText("Bestandstermin absagen");
        dialog.setConfirmButtonTheme("error primary");
        dialog.addConfirmListener(event -> runAction(
                () -> service.cancelPracticeAppointment(appointment.id()), "Bestandstermin wurde abgesagt."));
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
        Div title = new Div(new H2(slot.appointmentType().getLabel()),
                new Paragraph(slot.specialty().getLabel() + " · " + UiFormat.dateTime(slot.startsAt())
                        + " · " + slot.durationMinutes() + " Minuten"));
        heading.add(title, status(slot.status()));
        detail.add(heading, metadata(slot));

        if (slot.status() == SlotStatus.AVAILABLE) {
            renderMatches(slot);
        } else if (slot.status() == SlotStatus.OFFERED) {
            detail.add(infoBlock("Angebot versendet",
                    "Der Platz ist bis zur Annahme, Ablehnung oder zum Ablauf der Frist reserviert. Danach kann er erneut angeboten werden."));
        } else if (slot.status() == SlotStatus.BOOKED) {
            Div booked = infoBlock("Verbindlich gebucht",
                    "Praxisangebot und Patientenannahme liegen vor. Genau eine Portalgebühr wurde erzeugt.");
            Button cancel = new Button("Termin durch Praxis absagen", VaadinIcon.CLOSE_CIRCLE.create(),
                    event -> confirmCancellation(slot));
            cancel.addThemeVariants(ButtonVariant.LUMO_ERROR, ButtonVariant.LUMO_TERTIARY);
            booked.add(cancel);
            detail.add(booked);
        } else {
            detail.add(infoBlock("Termin abgesagt",
                    "Die Suche des Patienten wurde wieder geöffnet. Eine bezahlte Gebühr ist zur Erstattung vorgemerkt."));
        }
    }

    private Div metadata(PortalViews.PracticeSlotView slot) {
        Div data = new Div();
        data.addClassName("metadata-grid");
        data.add(meta("Abrechnung", UiFormat.billing(slot.acceptedBillingTypes())),
                meta("Neupatienten", slot.acceptsNewPatients() ? "Zugelassen" : "Nicht zugelassen"),
                meta("Kalenderquelle", slot.calendarSourceLabel()),
                meta("Behandlungskosten", slot.treatmentCostInformation()));
        return data;
    }

    private void renderMatches(PortalViews.PracticeSlotView slot) {
        List<PortalViews.PracticeMatchView> matches = service.matchingRequests(slot.id());
        H3 title = new H3("Passende offene Anfragen");
        Paragraph privacy = new Paragraph("Älteste Anfrage zuerst. Portaltarif und Portalgebühr sind für die Auswahl bewusst nicht sichtbar.");
        privacy.addClassName("muted");
        detail.add(title, privacy);
        if (matches.isEmpty()) {
            detail.add(emptyState("Noch keine passende Anfrage", "Der Termin bleibt frei und kann später erneut geprüft werden."));
            return;
        }

        Grid<PortalViews.PracticeMatchView> grid = new Grid<>(PortalViews.PracticeMatchView.class, false);
        grid.addColumn(PortalViews.PracticeMatchView::patientDisplayName).setHeader("Patient:in").setAutoWidth(true);
        grid.addColumn(match -> UiFormat.dateTime(match.createdAt())).setHeader("Eingang").setAutoWidth(true);
        grid.addColumn(match -> match.location() + " · " + match.distanceKm() + " km").setHeader("Ort").setAutoWidth(true);
        grid.addColumn(match -> match.billingType().getLabel()).setHeader("Abrechnung").setAutoWidth(true);
        grid.addColumn(match -> formatWindows(match.windows())).setHeader("Passendes Zeitfenster").setAutoWidth(true);
        grid.addColumn(match -> match.shortNotice() ? "Ja" : "Nein").setHeader("Kurzfristig").setAutoWidth(true);
        grid.addColumn(match -> match.newPatient() ? "Neupatient:in" : "Bestand").setHeader("Patientenstatus").setAutoWidth(true);
        grid.addColumn(new ComponentRenderer<>(match -> {
            Button offer = new Button("Termin anbieten", event -> confirmOffer(slot, match));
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
        dialog.setHeader("Termin verbindlich anbieten?");
        dialog.setText("Das Angebot geht an " + match.patientDisplayName() + ". Während der Angebotsfrist ist der Platz reserviert.");
        dialog.setCancelable(true);
        dialog.setCancelText("Zurück");
        dialog.setConfirmText("Angebot senden");
        dialog.addConfirmListener(event -> runAction(() -> service.offerSlot(slot.id(), match.requestId()),
                "Angebot wurde versendet."));
        dialog.open();
    }

    private void confirmCancellation(PortalViews.PracticeSlotView slot) {
        ConfirmDialog dialog = new ConfirmDialog();
        dialog.setHeader("Gebuchten Termin absagen?");
        dialog.setText("Die Patientensuche wird wieder geöffnet. Die simuliert bezahlte Portalgebühr wird zur Erstattung vorgemerkt.");
        dialog.setCancelable(true);
        dialog.setCancelText("Behalten");
        dialog.setConfirmText("Termin absagen");
        dialog.setConfirmButtonTheme("error primary");
        dialog.addConfirmListener(event -> runAction(() -> service.cancelBooking(slot.bookingId()),
                "Termin abgesagt; Erstattung ist vorgemerkt."));
        dialog.open();
    }

    private void openCreateDialog() {
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle("Termin manuell freigeben");
        dialog.setWidth("min(46rem, calc(100vw - 2rem))");

        ComboBox<Specialty> specialty = new ComboBox<>("Fachrichtung");
        specialty.setItems(Specialty.values());
        specialty.setItemLabelGenerator(Specialty::getLabel);
        specialty.setValue(Specialty.DERMATOLOGY);
        specialty.setRequiredIndicatorVisible(true);
        ComboBox<AppointmentType> type = new ComboBox<>("Terminart");
        type.setItems(AppointmentType.values());
        type.setItemLabelGenerator(AppointmentType::getLabel);
        type.setValue(AppointmentType.SKIN_CANCER_SCREENING);
        type.setRequiredIndicatorVisible(true);
        DatePicker date = new DatePicker("Datum");
        date.setLocale(UiFormat.GERMAN);
        date.setMin(LocalDate.now());
        date.setValue(LocalDate.now().plusDays(1));
        date.setRequiredIndicatorVisible(true);
        TimePicker time = new TimePicker("Uhrzeit");
        time.setStep(Duration.ofMinutes(15));
        time.setValue(LocalTime.of(10, 30));
        time.setRequiredIndicatorVisible(true);
        IntegerField duration = new IntegerField("Dauer (Minuten)");
        duration.setMin(5);
        duration.setMax(240);
        duration.setStepButtonsVisible(true);
        duration.setValue(20);
        duration.setRequiredIndicatorVisible(true);
        MultiSelectComboBox<BillingType> billing = new MultiSelectComboBox<>("Akzeptierte Abrechnungsarten");
        billing.setItems(BillingType.values());
        billing.setItemLabelGenerator(BillingType::getLabel);
        billing.select(BillingType.STATUTORY);
        billing.setRequiredIndicatorVisible(true);
        Checkbox newPatients = new Checkbox("Neupatientinnen und Neupatienten zulassen", true);
        TextArea costs = new TextArea("Hinweis zu möglichen Behandlungskosten");
        costs.setPlaceholder("Leer lassen für einen passenden Standardhinweis");
        costs.setMaxLength(300);

        Div form = new Div(specialty, type, date, time, duration, billing, newPatients, costs);
        form.addClassName("form-grid");
        billing.addClassName("full-span");
        costs.addClassName("full-span");
        newPatients.addClassName("full-span");
        dialog.add(form);

        Button save = new Button("Termin freigeben", event -> {
            try {
                LocalDateTime startsAt = LocalDateTime.of(require(date.getValue(), "Datum"), require(time.getValue(), "Uhrzeit"));
                service.createSlot(new SlotCommand(
                        require(specialty.getValue(), "Fachrichtung"), require(type.getValue(), "Terminart"), startsAt,
                        require(duration.getValue(), "Dauer"), Set.copyOf(billing.getSelectedItems()),
                        newPatients.getValue(), costs.getValue()));
                dialog.close();
                selectedSlotId = null;
                refresh();
                success("Termin wurde im lokalen Demo-Kalender freigegeben.");
            } catch (RuntimeException exception) {
                error(exception.getMessage());
            }
        });
        save.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        Button close = new Button("Abbrechen", event -> dialog.close());
        dialog.getFooter().add(close, save);
        dialog.open();
    }

    private void runAction(Runnable action, String successMessage) {
        try {
            action.run();
            refresh();
            success(successMessage);
        } catch (PortalException exception) {
            error(exception.getMessage());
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
            case SCHEDULED -> "Geplant";
            case RELEASED -> "Freigegeben";
            case CANCELLED -> "Abgesagt";
        };
        return StatusBadge.of(label, tone);
    }

    private boolean isFuture(PortalViews.PracticeAppointmentView appointment) {
        return appointment.startsAt().isAfter(LocalDateTime.now());
    }

    private LocalDateTime futureDateTime(DatePicker date, TimePicker time) {
        LocalDateTime startsAt = LocalDateTime.of(
                require(date.getValue(), "Datum"), require(time.getValue(), "Uhrzeit"));
        if (!startsAt.isAfter(LocalDateTime.now())) {
            throw new PortalException("Der Bestandstermin muss in der Zukunft liegen.");
        }
        return startsAt;
    }

    private Div meta(String label, String value) {
        Div item = new Div(new Span(label), strong(value));
        item.addClassName("metadata-item");
        return item;
    }

    private String formatWindows(List<AvailabilityWindow> windows) {
        return String.join("; ", windows.stream()
                .map(window -> window.getStart().format(UiFormat.DATE_TIME)
                        + " bis " + window.getEnd().format(UiFormat.TIME) + " Uhr")
                .toList());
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
        if (value == null) throw new PortalException(label + " ist erforderlich.");
        return value;
    }

    private String requireText(String value, String label) {
        if (value == null || value.isBlank()) {
            throw new PortalException(label + " ist erforderlich.");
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
        Notification notification = Notification.show(message == null ? "Die Aktion konnte nicht ausgeführt werden." : message,
                5000, Notification.Position.TOP_CENTER);
        notification.addThemeVariants(NotificationVariant.LUMO_ERROR);
    }
}
