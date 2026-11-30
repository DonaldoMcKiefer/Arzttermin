package com.kiefer.arzttermin.demo;

import com.kiefer.arzttermin.calendar.PracticeCalendarGateway;
import com.kiefer.arzttermin.domain.AppointmentSlot;
import com.kiefer.arzttermin.domain.AppointmentType;
import com.kiefer.arzttermin.domain.AvailabilityWindow;
import com.kiefer.arzttermin.domain.BillingType;
import com.kiefer.arzttermin.domain.CalendarSource;
import com.kiefer.arzttermin.domain.PatientProfile;
import com.kiefer.arzttermin.domain.Practice;
import com.kiefer.arzttermin.domain.PracticeDoctor;
import com.kiefer.arzttermin.domain.PracticeLocation;
import com.kiefer.arzttermin.domain.PracticeRoom;
import com.kiefer.arzttermin.domain.SearchRequest;
import com.kiefer.arzttermin.domain.ServiceTier;
import com.kiefer.arzttermin.domain.SlotStatus;
import com.kiefer.arzttermin.domain.Specialty;
import com.kiefer.arzttermin.domain.SupportedLanguage;
import com.kiefer.arzttermin.repository.AppointmentSlotRepository;
import com.kiefer.arzttermin.repository.BookingRepository;
import com.kiefer.arzttermin.repository.PatientProfileRepository;
import com.kiefer.arzttermin.repository.PracticeDoctorRepository;
import com.kiefer.arzttermin.repository.PracticeLocationRepository;
import com.kiefer.arzttermin.repository.PracticeRepository;
import com.kiefer.arzttermin.repository.PracticeRoomRepository;
import com.kiefer.arzttermin.repository.SearchRequestRepository;
import org.springframework.beans.factory.annotation.Autowired;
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
    private static final int DEMO_HORIZON_DAYS = 90;
    private static final int WEEKLY_INTERVAL_DAYS = 7;

    private final Clock clock;
    private final PatientProfileRepository patientProfiles;
    private final PracticeRepository practices;
    private final PracticeLocationRepository practiceLocations;
    private final PracticeDoctorRepository practiceDoctors;
    private final PracticeRoomRepository practiceRooms;
    private final SearchRequestRepository searchRequests;
    private final AppointmentSlotRepository appointmentSlots;
    private final BookingRepository bookings;
    private final PracticeCalendarGateway calendarGateway;

    @Autowired
    public DemoDataInitializer(
            Clock clock,
            PatientProfileRepository patientProfiles,
            PracticeRepository practices,
            PracticeLocationRepository practiceLocations,
            PracticeDoctorRepository practiceDoctors,
            PracticeRoomRepository practiceRooms,
            SearchRequestRepository searchRequests,
            AppointmentSlotRepository appointmentSlots,
            BookingRepository bookings,
            PracticeCalendarGateway calendarGateway) {
        this.clock = clock;
        this.patientProfiles = patientProfiles;
        this.practices = practices;
        this.practiceLocations = practiceLocations;
        this.practiceDoctors = practiceDoctors;
        this.practiceRooms = practiceRooms;
        this.searchRequests = searchRequests;
        this.appointmentSlots = appointmentSlots;
        this.bookings = bookings;
        this.calendarGateway = calendarGateway;
    }

    /**
     * Kept for focused tests and integrations which construct the initializer directly.
     * The Spring-managed initializer uses the resource-aware constructor above.
     */
    public DemoDataInitializer(
            Clock clock,
            PatientProfileRepository patientProfiles,
            PracticeRepository practices,
            SearchRequestRepository searchRequests,
            AppointmentSlotRepository appointmentSlots,
            BookingRepository bookings,
            PracticeCalendarGateway calendarGateway) {
        this(clock, patientProfiles, practices, null, null, null, searchRequests,
                appointmentSlots, bookings, calendarGateway);
    }

    @Override
    @Transactional
    public void run(ApplicationArguments arguments) {
        LocalDate today = LocalDate.now(clock);
        LocalDate tomorrow = today.plusDays(1);
        LocalDate lastDemoDay = today.plusDays(DEMO_HORIZON_DAYS);
        Instant now = Instant.now(clock);

        for (PracticeSeed seed : practiceSeeds()) {
            Practice practice = ensurePractice(seed);
            DemoResources resources = ensureResources(practice);
            List<AppointmentSlot> existingSlots = new ArrayList<>(appointmentSlots
                    .findByPractice_UsernameOrderByStartAtDesc(practice.getUsername()));
            assignResourcesToLegacyDemoSlots(existingSlots, resources);
            for (SlotSeed slot : seed.slots()) {
                LocalDate slotDay = tomorrow.plusDays(slot.firstDayOffset());
                while (!slotDay.isAfter(lastDemoDay)) {
                    ensureSlot(practice, resources, existingSlots,
                            LocalDateTime.of(slotDay, slot.time()), slot);
                    slotDay = slotDay.plusDays(WEEKLY_INTERVAL_DAYS);
                }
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

    private DemoResources ensureResources(Practice practice) {
        if (practiceLocations == null || practiceDoctors == null || practiceRooms == null) {
            return null;
        }
        PracticeLocation location = practiceLocations
                .findByPractice_UsernameAndActiveTrueOrderByPrimaryLocationDescNameAsc(
                        practice.getUsername()).stream()
                .filter(PracticeLocation::isPrimaryLocation)
                .findFirst()
                .orElseGet(() -> practiceLocations.saveAndFlush(new PracticeLocation(
                        practice,
                        "Hauptstandort",
                        practice.getStreet(),
                        practice.getPostalCode(),
                        practice.getCity(),
                        practice.getLatitude(),
                        practice.getLongitude(),
                        true)));
        PracticeDoctor doctor = practiceDoctors
                .findByPractice_UsernameAndActiveTrueOrderByDisplayNameAsc(
                        practice.getUsername()).stream()
                .filter(candidate -> candidate.getDisplayName().equalsIgnoreCase("Praxis-Team"))
                .findFirst()
                .orElseGet(() -> practiceDoctors.saveAndFlush(
                        new PracticeDoctor(practice, "Praxis-Team")));
        PracticeRoom room = practiceRooms
                .findByLocation_IdAndActiveTrueOrderByNameAsc(location.getId()).stream()
                .filter(candidate -> candidate.getName().equalsIgnoreCase("Behandlungsraum 1"))
                .findFirst()
                .orElseGet(() -> practiceRooms.saveAndFlush(
                        new PracticeRoom(practice, location, "Behandlungsraum 1")));
        return new DemoResources(location, doctor, room);
    }

    private void assignResourcesToLegacyDemoSlots(
            List<AppointmentSlot> existingSlots,
            DemoResources resources) {
        if (resources == null) {
            return;
        }
        List<AppointmentSlot> legacySlots = existingSlots.stream()
                .filter(slot -> slot.getLocation() == null
                        && slot.getDoctor() == null
                        && slot.getRoom() == null)
                .toList();
        legacySlots.forEach(slot -> slot.assignResources(
                resources.location(), resources.doctor(), resources.room()));
        if (!legacySlots.isEmpty()) {
            appointmentSlots.saveAllAndFlush(legacySlots);
        }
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
            DemoResources resources,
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

        AppointmentSlot slot = resources == null
                ? new AppointmentSlot(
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
                Instant.now(clock))
                : new AppointmentSlot(
                practice,
                resources.location(),
                resources.doctor(),
                resources.room(),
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
                                        LocalTime.of(10, 30), 0, 20, Set.of(BillingType.STATUTORY), true,
                                        "Kassenleistung; keine privaten Behandlungskosten"),
                                new SlotSeed(Specialty.DERMATOLOGY, AppointmentType.SKIN_CANCER_SCREENING,
                                        LocalTime.of(14, 30), 0, 20, Set.of(BillingType.SELF_PAY), true,
                                        "Selbstzahlerleistung nach GOÄ; voraussichtlich 45–70 €"))),
                new PracticeSeed(
                        "praxis.derma.friedrich",
                        "Dermatologie Friedrichstraße Demo",
                        "Friedrichstraße 88", "10117", "+49 30 555 0101", 52.5163, 13.3889,
                        Set.of(SupportedLanguage.GERMAN, SupportedLanguage.ENGLISH,
                                SupportedLanguage.UKRAINIAN),
                        List.of(new SlotSeed(
                                Specialty.DERMATOLOGY, AppointmentType.SKIN_CANCER_SCREENING,
                                LocalTime.of(9, 0), 0, 25,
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
                                LocalTime.of(11, 45), 0, 20,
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
                                LocalTime.of(13, 15), 0, 25, allBillingTypes, true,
                                "Abrechnung je nach Auswahl; Selbstzahler voraussichtlich 60–95 €."))),
                new PracticeSeed(
                        "praxis.ortho.spreebogen",
                        "Orthopädie Spreebogen Demo",
                        "Reichstagufer 16", "10117", "+49 30 555 0200", 52.5163, 13.3889,
                        Set.of(SupportedLanguage.GERMAN, SupportedLanguage.ENGLISH,
                                SupportedLanguage.RUSSIAN),
                        List.of(
                                new SlotSeed(Specialty.ORTHOPEDICS, AppointmentType.CONSULTATION,
                                        LocalTime.of(8, 30), 1, 30, allBillingTypes, true,
                                        "Kassenleistung, Privatabrechnung oder Selbstzahlung nach GOÄ."),
                                new SlotSeed(Specialty.ORTHOPEDICS, AppointmentType.ACUTE,
                                        LocalTime.of(15, 0), 4, 20,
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
                                        LocalTime.of(9, 45), 2, 30,
                                        Set.of(BillingType.STATUTORY, BillingType.PRIVATE), true,
                                        "Vorsorge im Leistungsumfang der gewählten Abrechnung; Zusatzleistungen separat."),
                                new SlotSeed(Specialty.GYNECOLOGY, AppointmentType.CONSULTATION,
                                        LocalTime.of(14, 0), 5, 25,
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
                                        LocalTime.of(10, 15), 3, 25, allBillingTypes, true,
                                        "Abrechnung nach gewählter Terminart; Selbstzahler nach GOÄ."),
                                new SlotSeed(Specialty.OPHTHALMOLOGY, AppointmentType.ACUTE,
                                        LocalTime.of(15, 10), 6, 20,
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
                                        LocalTime.of(8, 45), 1, 20, allBillingTypes, true,
                                        "Abrechnung passend zur Auswahl; Selbstzahler nach GOÄ."),
                                new SlotSeed(Specialty.ENT, AppointmentType.ACUTE,
                                        LocalTime.of(12, 30), 4, 20,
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
                                        LocalTime.of(9, 30), 2, 15, allBillingTypes, true,
                                        "Abrechnung passend zur Auswahl; Selbstzahler nach GOÄ."),
                                new SlotSeed(Specialty.GENERAL_MEDICINE, AppointmentType.CHECKUP,
                                        LocalTime.of(14, 45), 5, 30,
                                        Set.of(BillingType.STATUTORY, BillingType.PRIVATE), true,
                                        "Kassen- oder Privatvorsorge; optionale Zusatzleistungen separat."))),
                new PracticeSeed(
                        "praxis.hausarzt.kreuzberg",
                        "Hausarztpraxis am Kottbusser Tor Demo",
                        "Kottbusser Straße 13", "10999", "+49 30 555 0700", 52.4999, 13.4180,
                        Set.of(SupportedLanguage.GERMAN, SupportedLanguage.ENGLISH,
                                SupportedLanguage.TURKISH, SupportedLanguage.ARABIC),
                        List.of(
                                new SlotSeed(Specialty.GENERAL_MEDICINE, AppointmentType.ACUTE,
                                        LocalTime.of(8, 15), 3, 15,
                                        Set.of(BillingType.STATUTORY, BillingType.PRIVATE), true,
                                        "Kassen- oder Privatleistung; Zusatzdiagnostik nur nach Rücksprache."),
                                new SlotSeed(Specialty.GENERAL_MEDICINE, AppointmentType.CONSULTATION,
                                        LocalTime.of(13, 30), 6, 25, allBillingTypes, true,
                                        "Abrechnung passend zur Auswahl; Selbstzahler nach GOÄ."))),
                new PracticeSeed(
                        "praxis.ortho.prenzlauer",
                        "Orthopädie Prenzlauer Berg Demo",
                        "Schönhauser Allee 118", "10437", "+49 30 555 0701", 52.5432, 13.4137,
                        Set.of(SupportedLanguage.GERMAN, SupportedLanguage.ENGLISH,
                                SupportedLanguage.UKRAINIAN, SupportedLanguage.RUSSIAN),
                        List.of(
                                new SlotSeed(Specialty.ORTHOPEDICS, AppointmentType.CONSULTATION,
                                        LocalTime.of(11, 0), 1, 30, allBillingTypes, true,
                                        "Kassenleistung, Privatabrechnung oder Selbstzahlung nach GOÄ."),
                                new SlotSeed(Specialty.ORTHOPEDICS, AppointmentType.FOLLOW_UP,
                                        LocalTime.of(16, 0), 4, 20,
                                        Set.of(BillingType.PRIVATE, BillingType.SELF_PAY), true,
                                        "Privat- oder Selbstzahlerleistung nach GOÄ; voraussichtlich 35–75 €."))),
                new PracticeSeed(
                        "praxis.gyn.mitte",
                        "Frauenärzte Alexanderplatz Demo",
                        "Alexanderstraße 5", "10178", "+49 30 555 0702", 52.5214, 13.4142,
                        Set.of(SupportedLanguage.GERMAN, SupportedLanguage.ENGLISH,
                                SupportedLanguage.UKRAINIAN, SupportedLanguage.RUSSIAN),
                        List.of(
                                new SlotSeed(Specialty.GYNECOLOGY, AppointmentType.CHECKUP,
                                        LocalTime.of(10, 0), 2, 30,
                                        Set.of(BillingType.STATUTORY, BillingType.PRIVATE), true,
                                        "Vorsorge im Leistungsumfang der gewählten Abrechnung; Zusatzleistungen separat."),
                                new SlotSeed(Specialty.GYNECOLOGY, AppointmentType.CONSULTATION,
                                        LocalTime.of(15, 30), 5, 25, allBillingTypes, true,
                                        "Abrechnung passend zur Auswahl; Selbstzahler nach GOÄ."))),
                new PracticeSeed(
                        "praxis.augen.kreuzberg",
                        "Augenzentrum Mehringdamm Demo",
                        "Mehringdamm 52", "10961", "+49 30 555 0703", 52.4905, 13.3878,
                        Set.of(SupportedLanguage.GERMAN, SupportedLanguage.ENGLISH,
                                SupportedLanguage.TURKISH, SupportedLanguage.ARABIC),
                        List.of(
                                new SlotSeed(Specialty.OPHTHALMOLOGY, AppointmentType.ACUTE,
                                        LocalTime.of(9, 15), 3, 20,
                                        Set.of(BillingType.STATUTORY, BillingType.PRIVATE), true,
                                        "Kassen- oder Privatleistung; Diagnostik nach medizinischer Notwendigkeit."),
                                new SlotSeed(Specialty.OPHTHALMOLOGY, AppointmentType.CHECKUP,
                                        LocalTime.of(14, 15), 6, 25, allBillingTypes, true,
                                        "Abrechnung nach gewählter Terminart; Selbstzahler nach GOÄ."))),
                new PracticeSeed(
                        "praxis.hno.friedrich",
                        "HNO Friedrichshain Demo",
                        "Frankfurter Allee 35", "10247", "+49 30 555 0704", 52.5149, 13.4570,
                        Set.of(SupportedLanguage.GERMAN, SupportedLanguage.ENGLISH,
                                SupportedLanguage.RUSSIAN),
                        List.of(
                                new SlotSeed(Specialty.ENT, AppointmentType.CONSULTATION,
                                        LocalTime.of(8, 15), 1, 20, allBillingTypes, true,
                                        "Abrechnung passend zur Auswahl; Selbstzahler nach GOÄ."),
                                new SlotSeed(Specialty.ENT, AppointmentType.FOLLOW_UP,
                                        LocalTime.of(13, 45), 4, 20,
                                        Set.of(BillingType.STATUTORY, BillingType.PRIVATE), true,
                                        "Kassen- oder Privatleistung; Zusatzdiagnostik separat."))),
                new PracticeSeed(
                        "praxis.derma.prenzlauer",
                        "Dermatologie Kollwitzplatz Demo",
                        "Kollwitzstraße 68", "10435", "+49 30 555 0705", 52.5363, 13.4189,
                        Set.of(SupportedLanguage.GERMAN, SupportedLanguage.ENGLISH,
                                SupportedLanguage.TURKISH),
                        List.of(
                                new SlotSeed(Specialty.DERMATOLOGY, AppointmentType.SKIN_CANCER_SCREENING,
                                        LocalTime.of(12, 0), 2, 25,
                                        Set.of(BillingType.STATUTORY, BillingType.PRIVATE), true,
                                        "Kassen- oder Privatleistung; mögliche Zusatzleistungen werden erläutert."),
                                new SlotSeed(Specialty.DERMATOLOGY, AppointmentType.CONSULTATION,
                                        LocalTime.of(16, 15), 5, 20,
                                        Set.of(BillingType.PRIVATE, BillingType.SELF_PAY), true,
                                        "Privat- oder Selbstzahlerleistung nach GOÄ; voraussichtlich 45–85 €.")))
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

    private record DemoResources(
            PracticeLocation location,
            PracticeDoctor doctor,
            PracticeRoom room) {
    }

    private record SlotSeed(
            Specialty specialty,
            AppointmentType appointmentType,
            LocalTime time,
            int firstDayOffset,
            int durationMinutes,
            Set<BillingType> billingTypes,
            boolean acceptsNewPatients,
            String treatmentCostInformation) {

        private SlotSeed {
            if (firstDayOffset < 0 || firstDayOffset >= WEEKLY_INTERVAL_DAYS) {
                throw new IllegalArgumentException("Der Startversatz muss zwischen 0 und 6 Tagen liegen.");
            }
        }
    }
}
