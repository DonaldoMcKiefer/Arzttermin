package com.kiefer.arzttermin.ui;

import com.kiefer.arzttermin.config.AppConfig;
import com.kiefer.arzttermin.domain.AppointmentType;
import com.kiefer.arzttermin.domain.AvailabilityMode;
import com.kiefer.arzttermin.domain.AvailabilityWindow;
import com.kiefer.arzttermin.domain.BillingType;
import com.kiefer.arzttermin.domain.ContactChannel;
import com.kiefer.arzttermin.domain.ContactResponse;
import com.kiefer.arzttermin.domain.DateRangeAvailability;
import com.kiefer.arzttermin.domain.FeeStatus;
import com.kiefer.arzttermin.domain.PersonalSearchStatus;
import com.kiefer.arzttermin.domain.PracticeAppointmentStatus;
import com.kiefer.arzttermin.domain.SearchRequestStatus;
import com.kiefer.arzttermin.domain.ServiceTier;
import com.kiefer.arzttermin.domain.SlotStatus;
import com.kiefer.arzttermin.domain.Specialty;
import com.kiefer.arzttermin.domain.SupportedLanguage;
import com.kiefer.arzttermin.ui.i18n.I18n;

import java.text.NumberFormat;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.time.format.TextStyle;
import java.util.Arrays;
import java.util.Collection;
import java.util.Currency;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

final class UiFormat {

    static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    private UiFormat() {
    }

    static String dateTime(LocalDateTime value) {
        if (value == null) return "–";
        return DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
                .withLocale(locale()).format(value);
    }

    static String dateTime(Instant value) {
        if (value == null) return "–";
        return DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
                .withLocale(locale())
                .withZone(AppConfig.BUSINESS_TIME_ZONE)
                .format(value);
    }

    static String date(LocalDate value) {
        if (value == null) return I18n.t("common.not_specified");
        return DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
                .withLocale(locale()).format(value);
    }

    static String time(LocalTime value) {
        if (value == null) return "–";
        return DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
                .withLocale(locale()).format(value);
    }

    static String weekday(DayOfWeek value) {
        if (value == null) return "–";
        return value.getDisplayName(TextStyle.FULL, locale());
    }

    static String availabilitySummary(
            AvailabilityMode mode,
            List<AvailabilityWindow> windows,
            DateRangeAvailability range) {
        if (mode == AvailabilityMode.DATE_RANGE && range != null) {
            String weekdays = Arrays.stream(DayOfWeek.values())
                    .filter(range.weekdays()::contains)
                    .map(day -> day.getDisplayName(TextStyle.SHORT, locale()))
                    .collect(Collectors.joining(", "));
            return I18n.t("common.availability.date_range",
                    date(range.dateFrom()), date(range.dateTo()), weekdays,
                    time(range.timeFrom()), time(range.timeTo()));
        }
        if (windows == null || windows.isEmpty()) {
            return I18n.t("common.not_specified");
        }
        return windows.stream().map(UiFormat::availabilityWindow)
                .collect(Collectors.joining("; "));
    }

    private static String availabilityWindow(AvailabilityWindow window) {
        if (window.getStart().toLocalDate().equals(window.getEnd().toLocalDate())) {
            return I18n.t("common.availability.specific_day",
                    date(window.getStart().toLocalDate()),
                    time(window.getStart().toLocalTime()),
                    time(window.getEnd().toLocalTime()));
        }
        return I18n.t("common.availability.specific_range",
                dateTime(window.getStart()), dateTime(window.getEnd()));
    }

    static String euros(int cents) {
        NumberFormat formatter = NumberFormat.getCurrencyInstance(locale());
        formatter.setCurrency(Currency.getInstance("EUR"));
        return formatter.format(cents / 100.0);
    }

    static String billing(Collection<BillingType> types) {
        return types.stream().map(UiFormat::billingType).sorted().collect(Collectors.joining(", "));
    }

    static String specialty(Specialty specialty) {
        return I18n.t("specialty." + specialty.name().toLowerCase(Locale.ROOT));
    }

    static String appointmentType(AppointmentType type) {
        return I18n.t("appointment." + type.name().toLowerCase(Locale.ROOT));
    }

    static String billingType(BillingType type) {
        return I18n.t("billing." + type.name().toLowerCase(Locale.ROOT));
    }

    static String serviceTier(ServiceTier tier) {
        return I18n.t(tier == ServiceTier.AUTOMATIC_5 ? "service.automatic" : "service.personal");
    }

    static String language(SupportedLanguage language) {
        return language == null
                ? I18n.t("language.none")
                : I18n.t("language." + language.name().toLowerCase(Locale.ROOT));
    }

    static String contactChannel(ContactChannel channel) {
        return I18n.t("contact.channel." + channel.name().toLowerCase(Locale.ROOT));
    }

    static String contactResponse(ContactResponse response) {
        String key = switch (response) {
            case NO_RESPONSE -> "contact.response.none";
            case DECLINED -> "contact.response.declined";
            case AVAILABLE -> "contact.response.available";
            case CALLBACK -> "contact.response.callback";
        };
        return I18n.t(key);
    }

    static String slotStatus(SlotStatus status) {
        return I18n.t("status.slot." + status.name().toLowerCase(Locale.ROOT));
    }

    static String requestStatus(SearchRequestStatus status) {
        return I18n.t("status.request." + status.name().toLowerCase(Locale.ROOT));
    }

    static String personalStatus(PersonalSearchStatus status) {
        String key = switch (status) {
            case NOT_APPLICABLE -> "status.personal.not_applicable";
            case NEW -> "status.personal.new";
            case IN_PROGRESS -> "status.personal.in_progress";
            case WAITING_FOR_PRACTICE -> "status.personal.waiting";
            case COMPLETED -> "status.personal.completed";
        };
        return I18n.t(key);
    }

    static String feeStatus(FeeStatus status) {
        return I18n.t("status.fee." + status.name().toLowerCase(Locale.ROOT));
    }

    static String practiceAppointmentStatus(PracticeAppointmentStatus status) {
        return I18n.t("status.practice_appointment." + status.name().toLowerCase(Locale.ROOT));
    }

    private static Locale locale() {
        return I18n.currentLocale();
    }
}
