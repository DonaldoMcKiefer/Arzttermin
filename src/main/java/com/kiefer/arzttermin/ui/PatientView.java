package com.kiefer.arzttermin.ui;

import com.kiefer.arzttermin.domain.AppointmentType;
import com.kiefer.arzttermin.domain.AvailabilityMode;
import com.kiefer.arzttermin.domain.AvailabilityWindow;
import com.kiefer.arzttermin.domain.BillingType;
import com.kiefer.arzttermin.domain.BookingStatus;
import com.kiefer.arzttermin.domain.DateRangeAvailability;
import com.kiefer.arzttermin.domain.FeeStatus;
import com.kiefer.arzttermin.domain.OfferStatus;
import com.kiefer.arzttermin.domain.SearchRequestStatus;
import com.kiefer.arzttermin.domain.ServiceTier;
import com.kiefer.arzttermin.domain.Specialty;
import com.kiefer.arzttermin.domain.SupportedLanguage;
import com.kiefer.arzttermin.service.PortalException;
import com.kiefer.arzttermin.service.PortalWorkflowService;
import com.kiefer.arzttermin.service.dto.PortalViews;
import com.kiefer.arzttermin.service.dto.SearchRequestCommand;
import com.kiefer.arzttermin.ui.component.StatusBadge;
import com.kiefer.arzttermin.ui.i18n.I18n;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.Composite;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.checkbox.CheckboxGroup;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.confirmdialog.ConfirmDialog;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.dependency.CssImport;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.radiobutton.RadioButtonGroup;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.component.timepicker.TimePicker;
import com.vaadin.flow.router.HasDynamicTitle;
import com.vaadin.flow.router.Route;
import jakarta.annotation.security.RolesAllowed;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static com.kiefer.arzttermin.ui.i18n.I18n.t;

@Route(value = "patient", layout = MainLayout.class)
@RolesAllowed("PATIENT")
@CssImport("./themes/terminfinder/views/patient-view.css")
public class PatientView extends Composite<Div> implements HasDynamicTitle {

    private final PortalWorkflowService workflow;

    private final ComboBox<Specialty> specialty = new ComboBox<>(t("patient.form.specialty"));
    private final ComboBox<AppointmentType> appointmentType = new ComboBox<>(t("patient.form.appointment_type"));
    private final ComboBox<SupportedLanguage> treatmentLanguage =
            new ComboBox<>(t("patient.form.treatment_language"));
    private final TextField city = new TextField(t("patient.form.city"));
    private final TextField postalCode = new TextField(t("patient.form.postal_code"));
    private final IntegerField radius = new IntegerField(t("patient.form.radius"));
    private final Checkbox shortNotice = new Checkbox(t("patient.form.short_notice"));
    private final Checkbox newPatient = new Checkbox(t("patient.form.new_patient"));
    private final RadioButtonGroup<BillingType> billingType = new RadioButtonGroup<>();
    private final RadioButtonGroup<ServiceTier> serviceTier = new RadioButtonGroup<>();
    private final DatePicker neededBy = new DatePicker(t("patient.form.needed_by"));
    private final RadioButtonGroup<AvailabilityMode> availabilityMode = new RadioButtonGroup<>();
    private final Div specificDatesPanel = new Div();
    private final Div dateRangePanel = new Div();
    private final Div windowsContainer = new Div();
    private final List<WindowRow> windowRows = new ArrayList<>();
    private final Button addWindowButton = new Button(t("patient.form.add_window"), VaadinIcon.PLUS.create());
    private final DatePicker rangeDateFrom = new DatePicker(t("patient.range.date_from"));
    private final DatePicker rangeDateTo = new DatePicker(t("patient.range.date_to"));
    private final CheckboxGroup<DayOfWeek> rangeWeekdays = new CheckboxGroup<>();
    private final TimePicker rangeTimeFrom = new TimePicker(t("patient.range.time_from"));
    private final TimePicker rangeTimeTo = new TimePicker(t("patient.range.time_to"));
    private final Button createRequestButton = new Button(t("patient.form.submit"), VaadinIcon.SEARCH.create());
    private final Div costPreview = new Div();

    private final Div availabilitiesContent = new Div();
    private final Div requestsContent = new Div();
    private final Div offersContent = new Div();
    private final Div bookingsContent = new Div();
    private final Span availabilityCount = new Span();
    private final Span requestCount = new Span();
    private final Span offerCount = new Span();
    private final Span bookingCount = new Span();

    public PatientView(PortalWorkflowService workflow) {
        this.workflow = workflow;
        Div page = getContent();
        page.addClassNames("content-page", "patient-view");
        page.add(createPageHeader(), createSearchForm(), createResultsArea());
        configureFields();
        addWindowRow(false);
        updateCostPreview();
        refreshData();
    }

    @Override
    public String getPageTitle() {
        return t("patient.page.title");
    }

    private Component createPageHeader() {
        Div copy = new Div();
        Div eyebrow = new Div(t("patient.header.eyebrow"));
        eyebrow.addClassName("eyebrow");
        H1 title = new H1(t("patient.header.title"));
        Paragraph intro = new Paragraph(t("patient.header.intro"));
        intro.addClassName("page-lead");
        copy.add(eyebrow, title, intro);

        Button reload = new Button(t("patient.action.refresh"), VaadinIcon.REFRESH.create());
        reload.addClassName("refresh-button");
        reload.addClickListener(event -> refreshData());

        Div header = new Div(copy, reload);
        header.addClassName("patient-page-header");
        return header;
    }

    private Component createSearchForm() {
        Div card = new Div();
        card.addClassName("patient-search-card");

        Div heading = new Div();
        heading.addClassName("section-heading");
        Div icon = iconTile(VaadinIcon.SEARCH);
        Div text = new Div();
        H2 title = new H2(t("patient.search.title"));
        Paragraph subtitle = new Paragraph(t("patient.search.subtitle"));
        text.add(title, subtitle);
        heading.add(icon, text);

        Div basics = new Div(specialty, appointmentType, treatmentLanguage, city, postalCode, radius);
        basics.addClassNames("patient-form-grid", "patient-basics-grid");

        Div availability = formSection(
                t("patient.search.availability.title"),
                t("patient.search.availability.subtitle"),
                createAvailabilitySelection());

        Div flexibility = new Div(shortNotice, newPatient);
        flexibility.addClassName("patient-checkboxes");
        availability.add(flexibility);

        Div billing = formSection(
                t("patient.search.billing.title"),
                t("patient.search.billing.subtitle"),
                billingType);
        billing.addClassName("required-section");

        Div tariffFields = new Div(serviceTier, neededBy);
        tariffFields.addClassName("tariff-fields");
        Div tariff = formSection(
                t("patient.search.service.title"),
                t("patient.search.service.subtitle"),
                tariffFields);

        costPreview.addClassName("cost-preview");
        Div actions = new Div(costPreview, createRequestButton);
        actions.addClassName("search-form-actions");

        card.add(heading, basics, availability, billing, tariff, actions);
        return card;
    }

    private Component createAvailabilitySelection() {
        specificDatesPanel.addClassNames("availability-panel", "specific-dates-panel");
        specificDatesPanel.add(windowsContainer, addWindowButton);

        Div dates = new Div(rangeDateFrom, rangeDateTo);
        dates.addClassName("range-date-fields");
        Div times = new Div(rangeTimeFrom, rangeTimeTo);
        times.addClassName("range-time-fields");
        Paragraph helper = new Paragraph(t("patient.range.helper"));
        helper.addClassName("range-helper");
        dateRangePanel.addClassNames("availability-panel", "date-range-panel");
        dateRangePanel.add(dates, rangeWeekdays, times, helper);

        Div selection = new Div(availabilityMode, specificDatesPanel, dateRangePanel);
        selection.addClassName("availability-selection");
        return selection;
    }

    private Component createResultsArea() {
        availabilitiesContent.addClassName("patient-card-list");
        requestsContent.addClassName("patient-card-list");
        offersContent.addClassName("patient-card-list");
        bookingsContent.addClassName("patient-card-list");

        Div availabilities = resultSection(
                t("patient.results.availabilities.title"),
                t("patient.results.availabilities.subtitle"),
                VaadinIcon.CALENDAR, availabilityCount, availabilitiesContent);
        Div requests = resultSection(
                t("patient.results.requests.title"), t("patient.results.requests.subtitle"),
                VaadinIcon.CLIPBOARD_TEXT, requestCount, requestsContent);
        Div offers = resultSection(
                t("patient.results.offers.title"), t("patient.results.offers.subtitle"),
                VaadinIcon.CALENDAR_CLOCK, offerCount, offersContent);
        Div bookings = resultSection(
                t("patient.results.bookings.title"), t("patient.results.bookings.subtitle"),
                VaadinIcon.CHECK_CIRCLE, bookingCount, bookingsContent);

        Div results = new Div(availabilities, offers, bookings, requests);
        results.addClassName("patient-results");
        return results;
    }

    private Div resultSection(String title, String subtitle, VaadinIcon iconType, Span count, Div content) {
        Div section = new Div();
        section.addClassName("patient-result-section");

        Div heading = new Div();
        heading.addClassName("result-heading");
        Div titleWrap = new Div();
        H2 h2 = new H2(title);
        Paragraph paragraph = new Paragraph(subtitle);
        titleWrap.add(h2, paragraph);
        count.addClassName("result-count");
        heading.add(iconTile(iconType), titleWrap, count);

        section.add(heading, content);
        return section;
    }

    private void configureFields() {
        PortalViews.PatientProfileView profile = workflow.patientProfile();

        specialty.setItems(Specialty.values());
        specialty.setItemLabelGenerator(UiFormat::specialty);
        specialty.setRequiredIndicatorVisible(true);
        specialty.setPlaceholder(t("patient.form.select_placeholder"));

        appointmentType.setItems(AppointmentType.values());
        appointmentType.setItemLabelGenerator(UiFormat::appointmentType);
        appointmentType.setRequiredIndicatorVisible(true);
        appointmentType.setPlaceholder(t("patient.form.select_placeholder"));

        treatmentLanguage.setItems(SupportedLanguage.values());
        treatmentLanguage.setItemLabelGenerator(UiFormat::language);
        treatmentLanguage.setPlaceholder(t("patient.form.treatment_language.none"));
        treatmentLanguage.setHelperText(t("patient.form.treatment_language.helper"));
        treatmentLanguage.setClearButtonVisible(true);

        city.setPlaceholder(t("patient.form.city.placeholder"));
        city.setValue(profile.city());
        city.setMaxLength(120);
        city.setClearButtonVisible(true);
        city.setHelperText(t("patient.form.city.helper"));

        postalCode.setPlaceholder(t("patient.form.postal_code.placeholder"));
        postalCode.setValue(profile.postalCode());
        postalCode.setAllowedCharPattern("[0-9]");
        postalCode.setPattern("[0-9]{5}");
        postalCode.setMinLength(5);
        postalCode.setMaxLength(5);
        postalCode.setClearButtonVisible(true);
        postalCode.setHelperText(t("patient.form.postal_code.helper"));

        radius.setRequiredIndicatorVisible(true);
        radius.setMin(1);
        radius.setMax(100);
        radius.setStep(5);
        radius.setStepButtonsVisible(true);
        radius.setValue(20);
        radius.setSuffixComponent(new Span(t("patient.unit.km")));

        shortNotice.setHelperText(t("patient.form.short_notice.helper"));
        newPatient.setValue(true);

        billingType.setLabel(t("patient.form.billing_type"));
        billingType.setItems(BillingType.values());
        billingType.setItemLabelGenerator(UiFormat::billingType);
        billingType.setRequiredIndicatorVisible(true);
        billingType.addValueChangeListener(event -> updateCostPreview());

        serviceTier.setLabel(t("patient.form.service_tier"));
        serviceTier.setItems(ServiceTier.values());
        serviceTier.setItemLabelGenerator(tier -> t("patient.form.service_tier.option",
                UiFormat.serviceTier(tier), UiFormat.euros(tier.getFeeCents())));
        serviceTier.setRequiredIndicatorVisible(true);
        serviceTier.setValue(ServiceTier.AUTOMATIC_5);
        serviceTier.addValueChangeListener(event -> {
            boolean personal = event.getValue() == ServiceTier.PERSONAL_25;
            neededBy.setVisible(personal);
            if (!personal) {
                neededBy.clear();
            }
            updateNeededByMinimum();
            updateCostPreview();
        });

        neededBy.setLocale(I18n.currentLocale());
        neededBy.setMin(LocalDate.now());
        neededBy.setClearButtonVisible(true);
        neededBy.setVisible(false);
        neededBy.setHelperText(t("patient.form.needed_by.helper"));

        availabilityMode.setLabel(t("patient.availability.mode.label"));
        availabilityMode.setItems(AvailabilityMode.SPECIFIC_DATES, AvailabilityMode.DATE_RANGE);
        availabilityMode.setItemLabelGenerator(mode -> t(mode == AvailabilityMode.SPECIFIC_DATES
                ? "patient.availability.mode.specific" : "patient.availability.mode.range"));
        availabilityMode.setRequiredIndicatorVisible(true);
        availabilityMode.setValue(AvailabilityMode.SPECIFIC_DATES);
        availabilityMode.addValueChangeListener(event -> updateAvailabilityMode());

        windowsContainer.addClassName("availability-windows");
        addWindowButton.addClassName("add-window-button");
        addWindowButton.addThemeVariants(ButtonVariant.LUMO_TERTIARY);
        addWindowButton.addClickListener(event -> addWindowRow(true));

        configureDateRangeFields();
        updateAvailabilityMode();

        createRequestButton.addClassName("create-request-button");
        createRequestButton.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        createRequestButton.addClickListener(event -> createRequest());
    }

    private void configureDateRangeFields() {
        LocalDate tomorrow = LocalDate.now().plusDays(1);
        rangeDateFrom.setLocale(I18n.currentLocale());
        rangeDateFrom.setMin(LocalDate.now());
        rangeDateFrom.setValue(tomorrow);
        rangeDateFrom.setRequiredIndicatorVisible(true);

        rangeDateTo.setLocale(I18n.currentLocale());
        rangeDateTo.setMin(tomorrow);
        rangeDateTo.setMax(tomorrow.plusDays(DateRangeAvailability.MAX_DAYS - 1L));
        rangeDateTo.setValue(tomorrow.plusDays(13));
        rangeDateTo.setRequiredIndicatorVisible(true);

        rangeDateFrom.addValueChangeListener(event -> {
            LocalDate from = event.getValue() == null ? LocalDate.now() : event.getValue();
            LocalDate latest = from.plusDays(DateRangeAvailability.MAX_DAYS - 1L);
            rangeDateTo.setMin(from);
            rangeDateTo.setMax(latest);
            LocalDate currentTo = rangeDateTo.getValue();
            if (currentTo != null && (currentTo.isBefore(from) || currentTo.isAfter(latest))) {
                rangeDateTo.setValue(from.plusDays(13));
            }
            updateNeededByMinimum();
        });

        rangeWeekdays.setLabel(t("patient.range.weekdays"));
        rangeWeekdays.setItems(DayOfWeek.values());
        rangeWeekdays.setItemLabelGenerator(this::weekdayLabel);
        rangeWeekdays.setValue(EnumSet.range(DayOfWeek.MONDAY, DayOfWeek.FRIDAY));
        rangeWeekdays.setRequiredIndicatorVisible(true);
        rangeWeekdays.addClassName("range-weekdays");

        rangeTimeFrom.setLocale(I18n.currentLocale());
        rangeTimeFrom.setStep(Duration.ofMinutes(30));
        rangeTimeFrom.setValue(LocalTime.of(8, 0));
        rangeTimeFrom.setRequiredIndicatorVisible(true);
        rangeTimeTo.setLocale(I18n.currentLocale());
        rangeTimeTo.setStep(Duration.ofMinutes(30));
        rangeTimeTo.setValue(LocalTime.of(18, 0));
        rangeTimeTo.setRequiredIndicatorVisible(true);
    }

    private void updateAvailabilityMode() {
        boolean specificDates = availabilityMode.getValue() != AvailabilityMode.DATE_RANGE;
        specificDatesPanel.setVisible(specificDates);
        dateRangePanel.setVisible(!specificDates);
        addWindowButton.setVisible(specificDates && windowRows.size() < 3);
        if (specificDates) {
            clearDateRangeValidation();
        } else {
            windowRows.forEach(WindowRow::clearValidation);
        }
        updateNeededByMinimum();
    }

    private void updateNeededByMinimum() {
        LocalDate minimum = availabilityMode.getValue() == AvailabilityMode.DATE_RANGE
                && rangeDateFrom.getValue() != null
                ? rangeDateFrom.getValue()
                : LocalDate.now();
        neededBy.setMin(minimum);
        if (neededBy.getValue() != null && neededBy.getValue().isBefore(minimum)) {
            neededBy.clear();
        }
    }

    private void addWindowRow(boolean removable) {
        if (windowRows.size() >= 3) {
            return;
        }
        WindowRow row = new WindowRow(windowRows.size() + 1, removable);
        windowRows.add(row);
        windowsContainer.add(row);
        addWindowButton.setVisible(windowRows.size() < 3);
    }

    private void removeWindowRow(WindowRow row) {
        windowRows.remove(row);
        windowsContainer.remove(row);
        for (int index = 0; index < windowRows.size(); index++) {
            windowRows.get(index).setNumber(index + 1);
        }
        addWindowButton.setVisible(true);
    }

    private void createRequest() {
        if (!validateForm()) {
            showError(t("patient.validation.form"));
            return;
        }

        SearchRequestCommand command;
        if (availabilityMode.getValue() == AvailabilityMode.DATE_RANGE) {
            DateRangeAvailability range = new DateRangeAvailability(
                    rangeDateFrom.getValue(), rangeDateTo.getValue(), Set.copyOf(rangeWeekdays.getValue()),
                    rangeTimeFrom.getValue(), rangeTimeTo.getValue());
            command = new SearchRequestCommand(
                    specialty.getValue(), appointmentType.getValue(), city.getValue(), postalCode.getValue(),
                    radius.getValue(), range, shortNotice.getValue(), newPatient.getValue(),
                    treatmentLanguage.getValue(), billingType.getValue(), serviceTier.getValue(), neededBy.getValue());
        } else {
            List<AvailabilityWindow> windows = windowRows.stream().map(WindowRow::toWindow).toList();
            command = new SearchRequestCommand(
                    specialty.getValue(), appointmentType.getValue(), city.getValue(), postalCode.getValue(),
                    radius.getValue(), windows, shortNotice.getValue(), newPatient.getValue(),
                    treatmentLanguage.getValue(), billingType.getValue(), serviceTier.getValue(), neededBy.getValue());
        }

        createRequestButton.setEnabled(false);
        try {
            workflow.createSearchRequest(command);
            Notification notification = Notification.show(
                    t("patient.notification.request_created"),
                    5_000, Notification.Position.TOP_CENTER);
            notification.addThemeVariants(NotificationVariant.LUMO_SUCCESS);
            refreshData();
        } catch (PortalException | IllegalArgumentException exception) {
            showError(null);
        } finally {
            createRequestButton.setEnabled(true);
        }
    }

    private boolean validateForm() {
        boolean valid = true;
        valid &= required(specialty, specialty.getValue() != null);
        valid &= required(appointmentType, appointmentType.getValue() != null);
        boolean cityPresent = city.getValue() != null && !city.getValue().isBlank();
        boolean postalPresent = postalCode.getValue() != null && !postalCode.getValue().isBlank();
        boolean locationPresent = cityPresent || postalPresent;
        valid &= required(city, locationPresent);
        valid &= required(postalCode, locationPresent && (!postalPresent
                || postalCode.getValue().matches("[0-9]{5}")));
        valid &= required(radius, radius.getValue() != null
                && radius.getValue() >= 1 && radius.getValue() <= 100);
        valid &= required(billingType, billingType.getValue() != null);
        valid &= required(serviceTier, serviceTier.getValue() != null);
        valid &= required(availabilityMode, availabilityMode.getValue() != null);
        if (availabilityMode.getValue() == AvailabilityMode.DATE_RANGE) {
            valid &= validateDateRange();
        } else {
            for (WindowRow row : windowRows) {
                valid &= row.validate();
            }
        }
        return valid;
    }

    private boolean validateDateRange() {
        LocalDate from = rangeDateFrom.getValue();
        LocalDate to = rangeDateTo.getValue();
        boolean fromValid = from != null && !from.isBefore(LocalDate.now());
        boolean toValid = to != null && fromValid && !to.isBefore(from)
                && !to.isAfter(from.plusDays(DateRangeAvailability.MAX_DAYS - 1L));
        boolean weekdaysValid = !rangeWeekdays.getValue().isEmpty();
        if (toValid && weekdaysValid) {
            weekdaysValid = from.datesUntil(to.plusDays(1))
                    .anyMatch(date -> rangeWeekdays.getValue().contains(date.getDayOfWeek()));
        }
        boolean timeFromValid = rangeTimeFrom.getValue() != null;
        boolean timeToValid = rangeTimeTo.getValue() != null && timeFromValid
                && rangeTimeTo.getValue().isAfter(rangeTimeFrom.getValue());

        rangeDateFrom.setInvalid(!fromValid);
        rangeDateFrom.setErrorMessage(t("patient.range.error.start"));
        rangeDateTo.setInvalid(!toValid);
        rangeDateTo.setErrorMessage(t("patient.range.error.end"));
        rangeWeekdays.setInvalid(!weekdaysValid);
        rangeWeekdays.setErrorMessage(t("patient.range.error.weekdays"));
        rangeTimeFrom.setInvalid(!timeFromValid);
        rangeTimeTo.setInvalid(!timeToValid);
        rangeTimeTo.setErrorMessage(t("patient.range.error.time"));
        return fromValid && toValid && weekdaysValid && timeFromValid && timeToValid;
    }

    private void clearDateRangeValidation() {
        rangeDateFrom.setInvalid(false);
        rangeDateTo.setInvalid(false);
        rangeWeekdays.setInvalid(false);
        rangeTimeFrom.setInvalid(false);
        rangeTimeTo.setInvalid(false);
    }

    private boolean required(com.vaadin.flow.component.HasValidation component, boolean valid) {
        component.setInvalid(!valid);
        return valid;
    }

    private void updateCostPreview() {
        costPreview.removeAll();
        ServiceTier tier = serviceTier.getValue();
        BillingType billing = billingType.getValue();

        Div portal = new Div();
        portal.addClassName("cost-preview-item");
        Span portalLabel = new Span(t("patient.cost.portal_fee"));
        portalLabel.addClassName("cost-label");
        Span portalValue = new Span(tier == null
                ? t("patient.cost.choose_tier") : UiFormat.euros(tier.getFeeCents()));
        portalValue.addClassName("cost-value");
        Span portalHint = new Span(t("patient.cost.portal_fee.hint"));
        portalHint.addClassName("cost-hint");
        portal.add(portalLabel, portalValue, portalHint);

        Div treatment = new Div();
        treatment.addClassName("cost-preview-item");
        Span treatmentLabel = new Span(t("patient.cost.treatment"));
        treatmentLabel.addClassName("cost-label");
        Span treatmentValue = new Span(treatmentCostSummary(billing));
        treatmentValue.addClassName("treatment-value");
        Span treatmentHint = new Span(t("patient.cost.treatment.hint"));
        treatmentHint.addClassName("cost-hint");
        treatment.add(treatmentLabel, treatmentValue, treatmentHint);

        costPreview.add(portal, treatment);
    }

    private String treatmentCostSummary(BillingType billing) {
        if (billing == null) {
            return t("patient.cost.choose_billing");
        }
        return switch (billing) {
            case STATUTORY -> t("patient.cost.treatment.statutory");
            case PRIVATE -> t("patient.cost.treatment.private");
            case SELF_PAY -> t("patient.cost.treatment.self_pay");
        };
    }

    private void refreshData() {
        try {
            List<PortalViews.PatientRequestView> requests = workflow.patientRequests();
            List<PortalViews.PatientAvailabilityView> availabilities = workflow.patientAvailabilities();
            List<PortalViews.PatientOfferView> offers = workflow.patientOffers();
            List<PortalViews.PatientBookingView> bookings = workflow.patientBookings();
            renderRequests(requests);
            renderAvailabilities(availabilities);
            renderOffers(offers);
            renderBookings(bookings);
            availabilityCount.setText(Integer.toString(availabilities.size()));
            requestCount.setText(Integer.toString(requests.size()));
            long pendingOffers = offers.stream().filter(offer -> offer.status() == OfferStatus.PENDING).count();
            offerCount.setText(pendingOffers > 0
                    ? t("patient.results.offers.open_count", pendingOffers)
                    : Integer.toString(offers.size()));
            bookingCount.setText(Integer.toString(bookings.size()));
        } catch (PortalException exception) {
            showError(null);
        }
    }

    private void renderAvailabilities(List<PortalViews.PatientAvailabilityView> availabilities) {
        availabilitiesContent.removeAll();
        if (availabilities.isEmpty()) {
            availabilitiesContent.add(emptyState(
                    VaadinIcon.CALENDAR, t("patient.availability.empty.title"),
                    t("patient.availability.empty.copy")));
            return;
        }
        availabilities.forEach(availability ->
                availabilitiesContent.add(availabilityCard(availability)));
    }

    private Component availabilityCard(PortalViews.PatientAvailabilityView availability) {
        Div card = new Div();
        card.addClassNames("patient-data-card", "availability-card");

        Div top = new Div();
        top.addClassName("data-card-top");
        Div title = new Div();
        H3 practice = new H3(availability.practiceName());
        Paragraph address = new Paragraph(availability.practiceAddress());
        title.add(practice, address);
        top.add(title, StatusBadge.of(t("patient.availability.status.pending"), StatusBadge.Tone.INFO));

        Div appointment = new Div();
        appointment.addClassName("offer-appointment");
        appointment.add(VaadinIcon.CALENDAR.create());
        Div appointmentText = new Div();
        Span date = new Span(UiFormat.dateTime(availability.startsAt()));
        date.addClassName("offer-date");
        Span type = new Span(t("patient.appointment.summary",
                UiFormat.specialty(availability.specialty()),
                UiFormat.appointmentType(availability.appointmentType()),
                availability.durationMinutes()));
        type.addClassName("offer-type");
        appointmentText.add(date, type);
        appointment.add(appointmentText);

        Div details = new Div();
        details.addClassName("availability-detail-grid");
        details.add(
                fact(VaadinIcon.MAP_MARKER, t("patient.fact.distance"),
                        t("patient.value.distance_km", availability.distanceKm())),
                fact(VaadinIcon.MAP_MARKER, t("patient.fact.location"),
                        resourceValue(availability.locationName())),
                fact(VaadinIcon.STETHOSCOPE, t("patient.fact.doctor"),
                        resourceValue(availability.doctorName())),
                fact(VaadinIcon.OFFICE, t("patient.fact.room"),
                        resourceValue(availability.roomName())),
                fact(VaadinIcon.CREDIT_CARD, t("patient.fact.accepted_billing"),
                        UiFormat.billing(availability.acceptedBillingTypes())),
                fact(VaadinIcon.CHECK_CIRCLE, t("patient.fact.requested_billing"),
                        UiFormat.billingType(availability.requestedBillingType())),
                fact(VaadinIcon.USER, t("patient.fact.new_patients"),
                        yesNo(availability.acceptsNewPatients())),
                fact(VaadinIcon.GLOBE, t("patient.fact.practice_languages"),
                        languages(availability.practiceTreatmentLanguages())),
                fact(VaadinIcon.GLOBE, t("patient.fact.requested_language"),
                        languagePreference(availability.requestedTreatmentLanguage())));

        Div costs = new Div();
        costs.addClassName("offer-costs");
        costs.add(
                costBox(
                        t("patient.cost.portal_fee"), UiFormat.euros(availability.portalFeeCents()),
                        t("patient.availability.portal_fee.hint"), "portal-fee-box"),
                costBox(
                        t("patient.cost.treatment"), availability.treatmentCostInformation(),
                        t("patient.availability.treatment.hint"), "treatment-cost-box"));

        Paragraph note = new Paragraph(t("patient.availability.disclaimer"));
        note.addClassName("availability-note");

        card.add(top, appointment, details, costs, note);
        return card;
    }

    private void renderRequests(List<PortalViews.PatientRequestView> requests) {
        requestsContent.removeAll();
        if (requests.isEmpty()) {
            requestsContent.add(emptyState(
                    VaadinIcon.SEARCH, t("patient.request.empty.title"),
                    t("patient.request.empty.copy")));
            return;
        }
        requests.forEach(request -> requestsContent.add(requestCard(request)));
    }

    private Component requestCard(PortalViews.PatientRequestView request) {
        Div card = new Div();
        card.addClassNames("patient-data-card", "request-card");

        Div top = new Div();
        top.addClassName("data-card-top");
        Div title = new Div();
        H3 heading = new H3(UiFormat.specialty(request.specialty()));
        Paragraph type = new Paragraph(UiFormat.appointmentType(request.appointmentType()));
        title.add(heading, type);
        top.add(title, requestStatus(request.status()));

        Div details = new Div();
        details.addClassName("request-detail-grid");
        details.add(
                fact(VaadinIcon.MAP_MARKER, t("patient.fact.search_area"),
                        t("patient.value.search_area", request.postalCode(), request.city(), request.radiusKm())),
                fact(VaadinIcon.CREDIT_CARD, t("patient.fact.billing"),
                        UiFormat.billingType(request.billingType())),
                fact(VaadinIcon.CLOCK, t("patient.fact.availability"), request.shortNotice()
                        ? t("patient.value.short_notice") : t("patient.value.regular_notice")),
                fact(VaadinIcon.USER, t("patient.fact.practice_status"), request.newPatient()
                        ? t("patient.value.new_patient") : t("patient.value.existing_patient")),
                fact(VaadinIcon.GLOBE, t("patient.fact.requested_language"),
                        languagePreference(request.treatmentLanguage())));

        Div windows = new Div();
        windows.addClassName("request-windows");
        Span label = new Span(t("patient.fact.availability_period"));
        label.addClassName("fact-label");
        windows.add(label);
        windows.add(new Span(UiFormat.availabilitySummary(
                request.availabilityMode(), request.windows(), request.dateRangeAvailability())));

        Div footer = new Div();
        footer.addClassName("data-card-footer");
        Span tier = new Span(t("patient.request.tier",
                UiFormat.serviceTier(request.serviceTier()), UiFormat.euros(request.serviceTier().getFeeCents())));
        Span created = new Span(t("patient.request.created", UiFormat.dateTime(request.createdAt())));
        footer.add(tier, created);
        if (request.neededBy() != null) {
            footer.add(new Span(t("patient.request.needed_by", UiFormat.date(request.neededBy()))));
        }

        card.add(top, details, windows, footer);
        return card;
    }

    private void renderOffers(List<PortalViews.PatientOfferView> offers) {
        offersContent.removeAll();
        if (offers.isEmpty()) {
            offersContent.add(emptyState(
                    VaadinIcon.CALENDAR_CLOCK, t("patient.offer.empty.title"),
                    t("patient.offer.empty.copy")));
            return;
        }
        offers.forEach(offer -> offersContent.add(offerCard(offer)));
    }

    private Component offerCard(PortalViews.PatientOfferView offer) {
        Div card = new Div();
        card.addClassNames("patient-data-card", "offer-card");
        boolean pending = offer.status() == OfferStatus.PENDING;
        boolean withinDeadline = pending && offer.expiresAt().isAfter(LocalDateTime.now());
        if (withinDeadline) {
            card.addClassName("offer-open");
        }

        Div top = new Div();
        top.addClassName("data-card-top");
        Div title = new Div();
        H3 practice = new H3(offer.practiceName());
        Paragraph address = new Paragraph(offer.practiceAddress());
        title.add(practice, address);
        top.add(title, offerStatus(offer.status(), withinDeadline));

        Div appointment = new Div();
        appointment.addClassName("offer-appointment");
        appointment.add(VaadinIcon.CALENDAR.create());
        Div appointmentText = new Div();
        Span date = new Span(UiFormat.dateTime(offer.startsAt()));
        date.addClassName("offer-date");
        Span type = new Span(t("patient.appointment.type_duration",
                UiFormat.appointmentType(offer.appointmentType()), offer.durationMinutes()));
        type.addClassName("offer-type");
        appointmentText.add(date, type);
        appointment.add(appointmentText);

        Div costs = new Div();
        costs.addClassName("offer-costs");
        costs.add(costBox(
                        t("patient.cost.portal_fee"), UiFormat.euros(offer.portalFeeCents()),
                        t("patient.offer.portal_fee.hint"), "portal-fee-box"),
                costBox(
                        t("patient.cost.treatment"), offer.treatmentCostInformation(),
                        t("patient.offer.treatment.hint"), "treatment-cost-box"));

        Div meta = new Div();
        meta.addClassName("offer-meta");
        meta.add(
                new Span(t("patient.fact.location") + ": " + resourceValue(offer.locationName())),
                new Span(t("patient.fact.doctor") + ": " + resourceValue(offer.doctorName())),
                new Span(t("patient.fact.room") + ": " + resourceValue(offer.roomName())),
                new Span(t("patient.offer.billing", UiFormat.billingType(offer.billingType()))),
                new Span(t("patient.offer.practice_languages", languages(offer.practiceTreatmentLanguages()))),
                new Span(t("patient.offer.requested_language",
                        languagePreference(offer.requestedTreatmentLanguage()))));
        if (pending) {
            Span expiry = new Span(withinDeadline
                    ? t("patient.offer.valid_until", UiFormat.dateTime(offer.expiresAt()))
                    : t("patient.offer.expired"));
            expiry.addClassName(withinDeadline ? "offer-expiry" : "offer-expired");
            meta.add(expiry);
        }

        card.add(top, appointment, costs, meta);
        if (withinDeadline) {
            card.add(createOfferActions(offer));
        }
        return card;
    }

    private Component createOfferActions(PortalViews.PatientOfferView offer) {
        Button decline = new Button(t("patient.offer.action.decline"));
        decline.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_ERROR);
        Button accept = new Button(t("patient.offer.action.accept"), VaadinIcon.CHECK.create());
        accept.addThemeVariants(ButtonVariant.LUMO_PRIMARY);

        accept.addClickListener(event -> showAcceptDialog(offer, accept, decline));
        decline.addClickListener(event -> showDeclineDialog(offer, accept, decline));

        Div actions = new Div(decline, accept);
        actions.addClassName("offer-actions");
        return actions;
    }

    private void showAcceptDialog(PortalViews.PatientOfferView offer, Button accept, Button decline) {
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle(t("patient.accept_dialog.title"));
        Div content = new Div();
        content.addClassName("patient-dialog-content");
        content.add(
                new Paragraph(t("patient.accept_dialog.appointment",
                        offer.practiceName(), UiFormat.dateTime(offer.startsAt()))),
                dialogCostRow(t("patient.cost.portal_fee"), UiFormat.euros(offer.portalFeeCents())),
                dialogCostRow(t("patient.cost.treatment"), t("patient.accept_dialog.treatment_value")),
                new Paragraph(t("patient.accept_dialog.copy")));

        Button cancel = new Button(t("patient.action.back"), event -> dialog.close());
        Button confirm = new Button(t("patient.accept_dialog.confirm"), VaadinIcon.CHECK.create());
        confirm.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        confirm.addClickListener(event -> {
            accept.setEnabled(false);
            decline.setEnabled(false);
            confirm.setEnabled(false);
            dialog.setCloseOnEsc(false);
            dialog.setCloseOnOutsideClick(false);
            try {
                PortalViews.BookingReceipt receipt = workflow.acceptOffer(offer.id());
                dialog.close();
                Notification notification = Notification.show(
                        t("patient.notification.booking_confirmed",
                                UiFormat.euros(receipt.amountCents()), UiFormat.feeStatus(receipt.feeStatus())),
                        6_000, Notification.Position.TOP_CENTER);
                notification.addThemeVariants(NotificationVariant.LUMO_SUCCESS);
            } catch (PortalException exception) {
                dialog.close();
                showError(null);
            } finally {
                refreshData();
            }
        });
        dialog.add(content);
        dialog.getFooter().add(cancel, confirm);
        dialog.open();
    }

    private void showDeclineDialog(PortalViews.PatientOfferView offer, Button accept, Button decline) {
        ConfirmDialog dialog = new ConfirmDialog();
        dialog.setHeader(t("patient.decline_dialog.title"));
        dialog.setText(t("patient.decline_dialog.copy"));
        dialog.setCancelable(true);
        dialog.setCancelText(t("patient.action.back"));
        dialog.setConfirmText(t("patient.decline_dialog.confirm"));
        dialog.setConfirmButtonTheme("error primary");
        dialog.addConfirmListener(event -> {
            accept.setEnabled(false);
            decline.setEnabled(false);
            try {
                workflow.declineOffer(offer.id());
                Notification.show(t("patient.notification.offer_declined"),
                        4_000, Notification.Position.TOP_CENTER);
            } catch (PortalException exception) {
                showError(null);
            } finally {
                refreshData();
            }
        });
        dialog.open();
    }

    private void renderBookings(List<PortalViews.PatientBookingView> bookings) {
        bookingsContent.removeAll();
        if (bookings.isEmpty()) {
            bookingsContent.add(emptyState(
                    VaadinIcon.CHECK_CIRCLE, t("patient.booking.empty.title"),
                    t("patient.booking.empty.copy")));
            return;
        }
        bookings.forEach(booking -> bookingsContent.add(bookingCard(booking)));
    }

    private Component bookingCard(PortalViews.PatientBookingView booking) {
        Div card = new Div();
        card.addClassNames("patient-data-card", "booking-card");
        if (booking.status() == BookingStatus.CANCELLED_BY_PRACTICE) {
            card.addClassName("booking-cancelled");
        }

        Div top = new Div();
        top.addClassName("data-card-top");
        Div title = new Div();
        H3 practice = new H3(booking.practiceName());
        Paragraph address = new Paragraph(booking.practiceAddress());
        title.add(practice, address);
        top.add(title, bookingStatus(booking.status()));

        Div appointment = new Div();
        appointment.addClassName("booking-appointment");
        appointment.add(
                fact(VaadinIcon.CALENDAR, t("patient.fact.appointment"),
                        UiFormat.dateTime(booking.startsAt())),
                fact(VaadinIcon.STETHOSCOPE, t("patient.fact.appointment_type"),
                        t("patient.appointment.type_duration",
                                UiFormat.appointmentType(booking.appointmentType()), booking.durationMinutes())),
                fact(VaadinIcon.MAP_MARKER, t("patient.fact.location"),
                        resourceValue(booking.locationName())),
                fact(VaadinIcon.STETHOSCOPE, t("patient.fact.doctor"),
                        resourceValue(booking.doctorName())),
                fact(VaadinIcon.OFFICE, t("patient.fact.room"),
                        resourceValue(booking.roomName())),
                fact(VaadinIcon.GLOBE, t("patient.fact.practice_languages"),
                        languages(booking.practiceTreatmentLanguages())),
                fact(VaadinIcon.GLOBE, t("patient.fact.requested_language"),
                        languagePreference(booking.requestedTreatmentLanguage())));

        Div fee = new Div();
        fee.addClassName("booking-fee");
        Div feeCopy = new Div();
        Span label = new Span(t("patient.cost.portal_fee"));
        label.addClassName("fact-label");
        Span amount = new Span(UiFormat.euros(booking.portalFeeCents()));
        amount.addClassName("booking-fee-amount");
        Span reference = new Span(t("patient.booking.payment_reference", booking.paymentReference()));
        reference.addClassName("booking-reference");
        feeCopy.add(label, amount, reference);
        fee.add(feeCopy, feeStatus(booking.feeStatus()));

        Paragraph treatment = new Paragraph(t("patient.booking.treatment_note"));
        treatment.addClassName("booking-treatment-note");
        card.add(top, appointment, fee, treatment);
        return card;
    }

    private Div costBox(String label, String value, String hint, String className) {
        Div box = new Div();
        box.addClassNames("offer-cost-box", className);
        Span labelSpan = new Span(label);
        labelSpan.addClassName("cost-label");
        Span valueSpan = new Span(value);
        valueSpan.addClassName("offer-cost-value");
        Span hintSpan = new Span(hint);
        hintSpan.addClassName("cost-hint");
        box.add(labelSpan, valueSpan, hintSpan);
        return box;
    }

    private Div dialogCostRow(String label, String value) {
        Div row = new Div(new Span(label), new Span(value));
        row.addClassName("dialog-cost-row");
        return row;
    }

    private Div fact(VaadinIcon iconType, String label, String value) {
        Div fact = new Div();
        fact.addClassName("patient-fact");
        fact.add(iconType.create());
        Div text = new Div();
        Span labelSpan = new Span(label);
        labelSpan.addClassName("fact-label");
        Span valueSpan = new Span(value);
        valueSpan.addClassName("fact-value");
        text.add(labelSpan, valueSpan);
        fact.add(text);
        return fact;
    }

    private Div formSection(String title, String subtitle, Component... content) {
        Div section = new Div();
        section.addClassName("patient-form-section");
        H3 heading = new H3(title);
        Paragraph explanation = new Paragraph(subtitle);
        section.add(heading, explanation);
        section.add(content);
        return section;
    }

    private Div emptyState(VaadinIcon iconType, String title, String copy) {
        Div state = new Div();
        state.addClassName("patient-empty-state");
        state.add(iconType.create(), new H3(title), new Paragraph(copy));
        return state;
    }

    private Div iconTile(VaadinIcon iconType) {
        Div tile = new Div(iconType.create());
        tile.addClassName("section-icon");
        return tile;
    }

    private StatusBadge requestStatus(SearchRequestStatus status) {
        StatusBadge.Tone tone = switch (status) {
            case OPEN -> StatusBadge.Tone.INFO;
            case OFFERED -> StatusBadge.Tone.WARNING;
            case BOOKED -> StatusBadge.Tone.SUCCESS;
            case CLOSED -> StatusBadge.Tone.NEUTRAL;
        };
        return StatusBadge.of(UiFormat.requestStatus(status), tone);
    }

    private StatusBadge offerStatus(OfferStatus status, boolean withinDeadline) {
        if (status == OfferStatus.PENDING && !withinDeadline) {
            return StatusBadge.of(t("patient.offer.status.deadline_expired"), StatusBadge.Tone.NEUTRAL);
        }
        return switch (status) {
            case PENDING -> StatusBadge.of(t("patient.offer.status.pending"), StatusBadge.Tone.WARNING);
            case ACCEPTED -> StatusBadge.of(t("patient.offer.status.accepted"), StatusBadge.Tone.SUCCESS);
            case DECLINED -> StatusBadge.of(t("patient.offer.status.declined"), StatusBadge.Tone.NEUTRAL);
            case EXPIRED -> StatusBadge.of(t("patient.offer.status.expired"), StatusBadge.Tone.NEUTRAL);
            case WITHDRAWN -> StatusBadge.of(t("patient.offer.status.withdrawn"), StatusBadge.Tone.DANGER);
        };
    }

    private StatusBadge bookingStatus(BookingStatus status) {
        return switch (status) {
            case CONFIRMED -> StatusBadge.of(t("patient.booking.status.confirmed"), StatusBadge.Tone.SUCCESS);
            case CANCELLED_BY_PRACTICE -> StatusBadge.of(
                    t("patient.booking.status.cancelled_by_practice"), StatusBadge.Tone.DANGER);
        };
    }

    private StatusBadge feeStatus(FeeStatus status) {
        StatusBadge.Tone tone = switch (status) {
            case PAID -> StatusBadge.Tone.SUCCESS;
            case REFUND_PENDING -> StatusBadge.Tone.WARNING;
            case REFUNDED, VOID -> StatusBadge.Tone.NEUTRAL;
            case OPEN -> StatusBadge.Tone.INFO;
        };
        return StatusBadge.of(UiFormat.feeStatus(status), tone);
    }

    private String languagePreference(SupportedLanguage language) {
        return language == null ? t("patient.language.no_preference") : UiFormat.language(language);
    }

    private String languages(Collection<SupportedLanguage> languages) {
        if (languages == null || languages.isEmpty()) {
            return t("patient.language.not_specified");
        }
        return languages.stream()
                .map(UiFormat::language)
                .sorted()
                .collect(Collectors.joining(", "));
    }

    private String resourceValue(String value) {
        return value == null || value.isBlank() ? "–" : value;
    }

    private String yesNo(boolean value) {
        return t(value ? "patient.value.yes" : "patient.value.no");
    }

    private String weekdayLabel(DayOfWeek weekday) {
        return weekday.getDisplayName(TextStyle.FULL, I18n.currentLocale());
    }

    private void showError(String message) {
        Notification notification = Notification.show(
                message == null || message.isBlank() ? t("patient.error.action") : message,
                5_000, Notification.Position.TOP_CENTER);
        notification.addThemeVariants(NotificationVariant.LUMO_ERROR);
    }

    private final class WindowRow extends Div {
        private final Span number = new Span();
        private final DatePicker date = new DatePicker(t("patient.window.date"));
        private final TimePicker start = new TimePicker(t("patient.window.from"));
        private final TimePicker end = new TimePicker(t("patient.window.until"));

        private WindowRow(int rowNumber, boolean removable) {
            addClassName("availability-window-row");
            number.addClassName("window-number");
            setNumber(rowNumber);

            date.setLocale(I18n.currentLocale());
            date.setMin(LocalDate.now());
            date.setValue(LocalDate.now().plusDays(rowNumber));
            date.setRequiredIndicatorVisible(true);

            start.setLocale(I18n.currentLocale());
            start.setStep(Duration.ofMinutes(30));
            start.setValue(LocalTime.of(8, 0));
            start.setRequiredIndicatorVisible(true);

            end.setLocale(I18n.currentLocale());
            end.setStep(Duration.ofMinutes(30));
            end.setValue(LocalTime.of(18, 0));
            end.setRequiredIndicatorVisible(true);

            Div fields = new Div(date, start, end);
            fields.addClassName("window-fields");
            add(number, fields);
            if (removable) {
                Button remove = new Button(VaadinIcon.CLOSE_SMALL.create(), event -> removeWindowRow(this));
                remove.setAriaLabel(t("patient.window.remove"));
                remove.addClassName("remove-window-button");
                remove.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_ICON);
                add(remove);
            }
        }

        private void setNumber(int value) {
            number.setText(t("patient.window.number", value));
        }

        private boolean validate() {
            boolean dateValid = date.getValue() != null && !date.getValue().isBefore(LocalDate.now());
            boolean startValid = start.getValue() != null;
            boolean endValid = end.getValue() != null && startValid && end.getValue().isAfter(start.getValue());
            if (dateValid && startValid && endValid) {
                endValid = date.getValue().atTime(end.getValue()).isAfter(LocalDateTime.now());
            }
            date.setInvalid(!dateValid);
            start.setInvalid(!startValid);
            end.setInvalid(!endValid);
            if (!endValid) {
                end.setErrorMessage(t("patient.window.error.end"));
            }
            return dateValid && startValid && endValid;
        }

        private void clearValidation() {
            date.setInvalid(false);
            start.setInvalid(false);
            end.setInvalid(false);
        }

        private AvailabilityWindow toWindow() {
            return new AvailabilityWindow(date.getValue().atTime(start.getValue()),
                    date.getValue().atTime(end.getValue()));
        }
    }
}
