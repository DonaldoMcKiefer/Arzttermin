package com.kiefer.arzttermin.demo;

import com.kiefer.arzttermin.calendar.PracticeCalendarGateway;
import com.kiefer.arzttermin.domain.AppointmentSlot;
import com.kiefer.arzttermin.domain.AppointmentType;
import com.kiefer.arzttermin.domain.AvailabilityWindow;
import com.kiefer.arzttermin.domain.BillingType;
import com.kiefer.arzttermin.domain.CalendarSource;
import com.kiefer.arzttermin.domain.PatientProfile;
import com.kiefer.arzttermin.domain.Practice;
import com.kiefer.arzttermin.domain.SearchRequest;
import com.kiefer.arzttermin.domain.ServiceTier;
import com.kiefer.arzttermin.domain.SlotStatus;
import com.kiefer.arzttermin.domain.Specialty;
import com.kiefer.arzttermin.domain.SupportedLanguage;
import com.kiefer.arzttermin.repository.AppointmentSlotRepository;
import com.kiefer.arzttermin.repository.BookingRepository;
import com.kiefer.arzttermin.repository.PatientProfileRepository;
import com.kiefer.arzttermin.repository.PracticeRepository;
import com.kiefer.arzttermin.repository.SearchRequestRepository;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Component
@ConditionalOnProperty(
        prefix = "terminradar",
        name = "demo-data-enabled",
        havingValue = "true",
        matchIfMissing = true)
public class DemoDataInitializer implements ApplicationRunner {

    private static final String PRIMARY_PRACTICE_USERNAME = "praxis.haut";

    private final Clock clock;
    private final PatientProfileRepository patientProfiles;
    private final PracticeRepository practices;
    private final SearchRequestRepository searchRequests;
    private final AppointmentSlotRepository appointmentSlots;
    private final BookingRepository bookings;
    private final PracticeCalendarGateway calendarGateway;

    public DemoDataInitializer(
            Clock clock,
            PatientProfileRepository patientProfiles,
            PracticeRepository practices,
            SearchRequestRepository searchRequests,
            AppointmentSlotRepository appointmentSlots,
            BookingRepository bookings,
            PracticeCalendarGateway calendarGateway) {
        this.clock = clock;
        this.patientProfiles = patientProfiles;
        this.practices = practices;
        this.searchRequests = searchRequests;
        this.appointmentSlots = appointmentSlots;
        this.bookings = bookings;
        this.calendarGateway = calendarGateway;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments arguments) {
        LocalDate tomorrow = LocalDate.now(clock).plusDays(1);
        Instant now = Instant.now(clock);

        for (PracticeSeed seed : practiceSeeds()) {
            Practice practice = ensurePractice(seed);
            List<AppointmentSlot> existingSlots = new ArrayList<>(appointmentSlots
                    .findByPractice_UsernameOrderByStartAtDesc(practice.getUsername()));
            for (SlotSeed slot : seed.slots()) {
                ensureSlot(practice, existingSlots, LocalDateTime.of(tomorrow, slot.time()), slot);
            }
        }

        PatientProfile anna = patient("patient.anna", "Anna Demo", "10117", "Berlin", 52.5163, 13.3889);
        PatientProfile ben = patient("patient.ben", "Ben Demo", "10115", "Berlin", 52.5324, 13.3848);
        PatientProfile clara = patient("patient.clara", "Clara Demo", "10999", "Berlin", 52.4997, 13.4311);

        AvailabilityWindow daytime = new AvailabilityWindow(
                LocalDateTime.of(tomorrow, LocalTime.of(8, 0)),
                LocalDateTime.of(tomorrow, LocalTime.of(16, 0)));

        ensureSearchRequest(
                anna, SupportedLanguage.GERMAN, BillingType.STATUTORY, ServiceTier.AUTOMATIC_5, null,
                daytime, now.minus(Duration.ofHours(2)));
        ensureSearchRequest(
                ben, SupportedLanguage.TURKISH, BillingType.STATUTORY, ServiceTier.PERSONAL_25,
                tomorrow.plusDays(1),
                daytime, now.minus(Duration.ofHours(1)));
        ensureSearchRequest(
                clara, null, BillingType.SELF_PAY, ServiceTier.AUTOMATIC_5, null,
                daytime, now.minus(Duration.ofMinutes(30)));

        republishLocalCalendar();
    }

    private Practice ensurePractice(PracticeSeed seed) {
        return practices.findByUsername(seed.username())
                .orElseGet(() -> practices.save(new Practice(
                        seed.username(), seed.name(), seed.street(), seed.postalCode(), "Berlin",
                        seed.phone(), seed.latitude(), seed.longitude(), seed.treatmentLanguages())));
    }

    private PatientProfile patient(String username, String displayName, String postalCode, String city,
                                   double latitude, double longitude) {
        return patientProfiles.findByUsername(username)
                .orElseGet(() -> patientProfiles.save(new PatientProfile(
                        username, displayName, postalCode, city, latitude, longitude)));
    }

    private void ensureSearchRequest(
            PatientProfile patient,
            SupportedLanguage treatmentLanguage,
            BillingType billingType,
            ServiceTier serviceTier,
            LocalDate neededBy,
            AvailabilityWindow window,
            Instant createdAt) {
        boolean alreadyExists = searchRequests
                .findByPatient_UsernameOrderByCreatedAtDesc(patient.getUsername())
                .stream()
                .anyMatch(request -> request.getSpecialty() == Specialty.DERMATOLOGY
                        && request.getAppointmentType() == AppointmentType.SKIN_CANCER_SCREENING
                        && request.getBillingType() == billingType
                        && request.getServiceTier() == serviceTier
                        && request.getAvailabilityWindows().stream()
                        .anyMatch(existing -> existing.getStart().toLocalDate()
                                .equals(window.getStart().toLocalDate())));
        if (alreadyExists) {
            return;
        }

        searchRequests.save(new SearchRequest(
                patient,
                Specialty.DERMATOLOGY,
                AppointmentType.SKIN_CANCER_SCREENING,
                "Berlin",
                patient.getPostalCode(),
                patient.getLatitude(),
                patient.getLongitude(),
                15,
                List.of(window),
                true,
                true,
                treatmentLanguage,
                billingType,
                serviceTier,
                neededBy,
                createdAt));
    }

    private void ensureSlot(
            Practice practice,
            List<AppointmentSlot> existingSlots,
            LocalDateTime startsAt,
            SlotSeed seed) {
        String externalReference = "LOCAL-DEMO-" + practice.getUsername() + "-"
                + startsAt.toLocalDate() + "-" + startsAt.toLocalTime() + "-"
                + seed.appointmentType().name();
        boolean alreadyExists = existingSlots.stream()
                .anyMatch(slot -> slot.getExternalCalendarReference().equals(externalReference)
                        || slot.getStartAt().equals(startsAt)
                        && slot.getSpecialty() == seed.specialty()
                        && slot.getAppointmentType() == seed.appointmentType()
                        && slot.getDurationMinutes() == seed.durationMinutes()
                        && slot.getAcceptedBillingTypes().equals(seed.billingTypes())
                        && slot.isAcceptsNewPatients() == seed.acceptsNewPatients());
        if (alreadyExists) {
            return;
        }

        AppointmentSlot slot = new AppointmentSlot(
                practice,
                seed.specialty(),
                seed.appointmentType(),
                startsAt,
                seed.durationMinutes(),
                seed.billingTypes(),
                seed.acceptsNewPatients(),
                CalendarSource.LOCAL_DEMO,
                externalReference,
                seed.treatmentCostInformation(),
                Instant.now(clock));
        existingSlots.add(appointmentSlots.saveAndFlush(slot));
    }

    private void republishLocalCalendar() {
        appointmentSlots.findAll().stream()
                .filter(slot -> slot.getCalendarSource() == CalendarSource.LOCAL_DEMO)
                .filter(slot -> slot.getStatus() != SlotStatus.CANCELLED)
                .forEach(slot -> {
                    calendarGateway.publish(new PracticeCalendarGateway.PublishSlotCommand(
                            slot.getId(),
                            slot.getPractice().getId(),
                            slot.getSpecialty(),
                            slot.getAppointmentType(),
                            slot.getStartAt(),
                            Duration.ofMinutes(slot.getDurationMinutes())));

                    if (slot.getStatus() == SlotStatus.BOOKED) {
                        bookings.findByAppointmentSlot_Id(slot.getId())
                                .ifPresent(booking -> calendarGateway.markBooked(slot.getId(), booking.getId()));
                    }
                });
    }

    private List<PracticeSeed> practiceSeeds() {
        Set<BillingType> allBillingTypes = Set.of(
                BillingType.STATUTORY, BillingType.PRIVATE, BillingType.SELF_PAY);
        return List.of(
                new PracticeSeed(
                        PRIMARY_PRACTICE_USERNAME,
                        "Hautarztpraxis am Rosenthaler Platz",
                        "Brunnenstraße 12", "10119", "+49 30 555 0100", 52.5295, 13.4077,
                        Set.of(SupportedLanguage.GERMAN, SupportedLanguage.ENGLISH,
                                SupportedLanguage.TURKISH),
                        List.of(
                                new SlotSeed(Specialty.DERMATOLOGY, AppointmentType.SKIN_CANCER_SCREENING,
                                        LocalTime.of(10, 30), 20, Set.of(BillingType.STATUTORY), true,
                                        "Kassenleistung; keine privaten Behandlungskosten"),
                                new SlotSeed(Specialty.DERMATOLOGY, AppointmentType.SKIN_CANCER_SCREENING,
                                        LocalTime.of(14, 30), 20, Set.of(BillingType.SELF_PAY), true,
                                        "Selbstzahlerleistung nach GOÄ; voraussichtlich 45–70 €"))),
                new PracticeSeed(
                        "praxis.derma.friedrich",
                        "Dermatologie Friedrichstraße Demo",
                        "Friedrichstraße 88", "10117", "+49 30 555 0101", 52.5163, 13.3889,
                        Set.of(SupportedLanguage.GERMAN, SupportedLanguage.ENGLISH,
                                SupportedLanguage.UKRAINIAN),
                        List.of(new SlotSeed(
                                Specialty.DERMATOLOGY, AppointmentType.SKIN_CANCER_SCREENING,
                                LocalTime.of(9, 0), 25,
                                Set.of(BillingType.STATUTORY, BillingType.PRIVATE), true,
                                "Kassen- oder Privatleistung; mögliche Zusatzleistungen werden separat erläutert."))),
                new PracticeSeed(
                        "praxis.derma.invaliden",
                        "Hautzentrum Invalidenstraße Demo",
                        "Invalidenstraße 52", "10115", "+49 30 555 0102", 52.5324, 13.3848,
                        Set.of(SupportedLanguage.GERMAN, SupportedLanguage.UKRAINIAN,
                                SupportedLanguage.RUSSIAN),
                        List.of(new SlotSeed(
                                Specialty.DERMATOLOGY, AppointmentType.SKIN_CANCER_SCREENING,
                                LocalTime.of(11, 45), 20,
                                Set.of(BillingType.STATUTORY, BillingType.SELF_PAY), true,
                                "Kassenleistung oder Selbstzahlung nach GOÄ; Selbstzahler voraussichtlich 55–85 €."))),
                new PracticeSeed(
                        "praxis.derma.goerlitzer",
                        "Dermatologie Görlitzer Park Demo",
                        "Skalitzer Straße 104", "10999", "+49 30 555 0103", 52.4997, 13.4311,
                        Set.of(SupportedLanguage.GERMAN, SupportedLanguage.TURKISH,
                                SupportedLanguage.ARABIC),
                        List.of(new SlotSeed(
                                Specialty.DERMATOLOGY, AppointmentType.SKIN_CANCER_SCREENING,
                                LocalTime.of(13, 15), 25, allBillingTypes, true,
                                "Abrechnung je nach Auswahl; Selbstzahler voraussichtlich 60–95 €."))),
                new PracticeSeed(
                        "praxis.ortho.spreebogen",
                        "Orthopädie Spreebogen Demo",
                        "Reichstagufer 16", "10117", "+49 30 555 0200", 52.5163, 13.3889,
                        Set.of(SupportedLanguage.GERMAN, SupportedLanguage.ENGLISH,
                                SupportedLanguage.RUSSIAN),
                        List.of(
                                new SlotSeed(Specialty.ORTHOPEDICS, AppointmentType.CONSULTATION,
                                        LocalTime.of(8, 30), 30, allBillingTypes, true,
                                        "Kassenleistung, Privatabrechnung oder Selbstzahlung nach GOÄ."),
                                new SlotSeed(Specialty.ORTHOPEDICS, AppointmentType.ACUTE,
                                        LocalTime.of(15, 0), 20,
                                        Set.of(BillingType.STATUTORY, BillingType.PRIVATE), true,
                                        "Kassen- oder Privatleistung; mögliche Zusatzleistungen separat."))),
                new PracticeSeed(
                        "praxis.gyn.kreuzberg",
                        "Frauenarztpraxis Kreuzberg Demo",
                        "Oranienstraße 121", "10999", "+49 30 555 0300", 52.4997, 13.4311,
                        Set.of(SupportedLanguage.GERMAN, SupportedLanguage.TURKISH,
                                SupportedLanguage.ARABIC),
                        List.of(
                                new SlotSeed(Specialty.GYNECOLOGY, AppointmentType.CHECKUP,
                                        LocalTime.of(9, 45), 30,
                                        Set.of(BillingType.STATUTORY, BillingType.PRIVATE), true,
                                        "Vorsorge im Leistungsumfang der gewählten Abrechnung; Zusatzleistungen separat."),
                                new SlotSeed(Specialty.GYNECOLOGY, AppointmentType.CONSULTATION,
                                        LocalTime.of(14, 0), 25,
                                        Set.of(BillingType.PRIVATE, BillingType.SELF_PAY), true,
                                        "Private oder Selbstzahlerleistung nach GOÄ; voraussichtlich 45–90 €."))),
                new PracticeSeed(
                        "praxis.augen.mitte",
                        "Augenärzte Mitte Demo",
                        "Chausseestraße 41", "10115", "+49 30 555 0400", 52.5324, 13.3848,
                        Set.of(SupportedLanguage.GERMAN, SupportedLanguage.ENGLISH,
                                SupportedLanguage.UKRAINIAN, SupportedLanguage.RUSSIAN),
                        List.of(
                                new SlotSeed(Specialty.OPHTHALMOLOGY, AppointmentType.CHECKUP,
                                        LocalTime.of(10, 15), 25, allBillingTypes, true,
                                        "Abrechnung nach gewählter Terminart; Selbstzahler nach GOÄ."),
                                new SlotSeed(Specialty.OPHTHALMOLOGY, AppointmentType.ACUTE,
                                        LocalTime.of(15, 10), 20,
                                        Set.of(BillingType.STATUTORY, BillingType.PRIVATE), true,
                                        "Kassen- oder Privatleistung; Diagnostik nach medizinischer Notwendigkeit."))),
                new PracticeSeed(
                        "praxis.hno.prenzlauer",
                        "HNO Prenzlauer Tor Demo",
                        "Torstraße 144", "10119", "+49 30 555 0500", 52.5295, 13.4077,
                        Set.of(SupportedLanguage.GERMAN, SupportedLanguage.TURKISH,
                                SupportedLanguage.ARABIC),
                        List.of(
                                new SlotSeed(Specialty.ENT, AppointmentType.CONSULTATION,
                                        LocalTime.of(8, 45), 20, allBillingTypes, true,
                                        "Abrechnung passend zur Auswahl; Selbstzahler nach GOÄ."),
                                new SlotSeed(Specialty.ENT, AppointmentType.ACUTE,
                                        LocalTime.of(12, 30), 20,
                                        Set.of(BillingType.STATUTORY, BillingType.PRIVATE), true,
                                        "Kassen- oder Privatleistung; Zusatzdiagnostik separat."))),
                new PracticeSeed(
                        "praxis.hausarzt.friedrich",
                        "Hausarztzentrum Friedrichstraße Demo",
                        "Friedrichstraße 62", "10117", "+49 30 555 0600", 52.5163, 13.3889,
                        Set.of(SupportedLanguage.GERMAN, SupportedLanguage.ENGLISH,
                                SupportedLanguage.ARABIC, SupportedLanguage.UKRAINIAN),
                        List.of(
                                new SlotSeed(Specialty.GENERAL_MEDICINE, AppointmentType.ACUTE,
                                        LocalTime.of(9, 30), 15, allBillingTypes, true,
                                        "Abrechnung passend zur Auswahl; Selbstzahler nach GOÄ."),
                                new SlotSeed(Specialty.GENERAL_MEDICINE, AppointmentType.CHECKUP,
                                        LocalTime.of(14, 45), 30,
                                        Set.of(BillingType.STATUTORY, BillingType.PRIVATE), true,
                                        "Kassen- oder Privatvorsorge; optionale Zusatzleistungen separat.")))
        );
    }

    private record PracticeSeed(
            String username,
            String name,
            String street,
            String postalCode,
            String phone,
            double latitude,
            double longitude,
            Set<SupportedLanguage> treatmentLanguages,
            List<SlotSeed> slots) {
    }

    private record SlotSeed(
            Specialty specialty,
            AppointmentType appointmentType,
            LocalTime time,
            int durationMinutes,
            Set<BillingType> billingTypes,
            boolean acceptsNewPatients,
            String treatmentCostInformation) {
    }
}
