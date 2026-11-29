package com.kiefer.arzttermin;

import com.kiefer.arzttermin.calendar.PracticeCalendarGateway;
import com.kiefer.arzttermin.demo.DemoDataInitializer;
import com.kiefer.arzttermin.domain.AppointmentOffer;
import com.kiefer.arzttermin.domain.AppointmentSlot;
import com.kiefer.arzttermin.domain.AppointmentType;
import com.kiefer.arzttermin.domain.AvailabilityWindow;
import com.kiefer.arzttermin.domain.BillingType;
import com.kiefer.arzttermin.domain.BookingStatus;
import com.kiefer.arzttermin.domain.CalendarSource;
import com.kiefer.arzttermin.domain.FeeStatus;
import com.kiefer.arzttermin.domain.OfferStatus;
import com.kiefer.arzttermin.domain.PatientProfile;
import com.kiefer.arzttermin.domain.PortalFee;
import com.kiefer.arzttermin.domain.Practice;
import com.kiefer.arzttermin.domain.PracticeAppointmentStatus;
import com.kiefer.arzttermin.domain.SearchRequest;
import com.kiefer.arzttermin.domain.SearchRequestStatus;
import com.kiefer.arzttermin.domain.ServiceTier;
import com.kiefer.arzttermin.domain.SlotStatus;
import com.kiefer.arzttermin.domain.Specialty;
import com.kiefer.arzttermin.domain.SupportedLanguage;
import com.kiefer.arzttermin.repository.AppointmentOfferRepository;
import com.kiefer.arzttermin.repository.AppointmentSlotRepository;
import com.kiefer.arzttermin.repository.BookingRepository;
import com.kiefer.arzttermin.repository.PatientProfileRepository;
import com.kiefer.arzttermin.repository.PortalFeeRepository;
import com.kiefer.arzttermin.repository.PracticeRepository;
import com.kiefer.arzttermin.repository.SearchRequestRepository;
import com.kiefer.arzttermin.service.OfferExpiryService;
import com.kiefer.arzttermin.service.PortalWorkflowService;
import com.kiefer.arzttermin.service.PortalException;
import com.kiefer.arzttermin.service.dto.PracticeAppointmentCommand;
import com.kiefer.arzttermin.service.dto.PortalViews;
import com.kiefer.arzttermin.service.dto.ReleaseAppointmentCommand;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.lang.reflect.RecordComponent;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Testcontainers
@SpringBootTest(properties = {
        "DEMO_DATA_ENABLED=false",
        "terminradar.demo-data-enabled=false"
})
class PortalWorkflowAcceptanceTest {

    private static final String ANNA = "patient.anna";
    private static final String BEN = "patient.ben";
    private static final String PRACTICE = "praxis.haut";

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private PortalWorkflowService workflow;

    @Autowired
    private OfferExpiryService offerExpiryService;

    @Autowired
    private PatientProfileRepository patientProfiles;

    @Autowired
    private PracticeRepository practices;

    @Autowired
    private SearchRequestRepository searchRequests;

    @Autowired
    private AppointmentSlotRepository slots;

    @Autowired
    private AppointmentOfferRepository offers;

    @Autowired
    private BookingRepository bookings;

    @Autowired
    private PortalFeeRepository fees;

    @Autowired
    private PracticeCalendarGateway calendarGateway;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private Clock clock;

    @BeforeEach
    void cleanDatabase() {
        SecurityContextHolder.clearContext();
        jdbc.execute("""
                TRUNCATE TABLE
                    practice_contact,
                    practice_treatment_language,
                    portal_fee,
                    booking,
                    appointment_offer_treatment_language,
                    appointment_offer,
                    appointment_slot_billing,
                    appointment_slot,
                    practice_appointment,
                    search_request_window,
                    search_request,
                    patient_profile,
                    practice
                CASCADE
                """);
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void oldestMatchesComeFirstAndSelectingBenCreatesExactlyOnePersonalFee() {
        Scenario scenario = statutoryScenario();

        List<PortalViews.PracticeMatchView> matches = asPractice(
                () -> workflow.matchingRequests(scenario.slot().getId()));

        assertThat(matches)
                .extracting(PortalViews.PracticeMatchView::requestId)
                .containsExactly(scenario.annaRequest().getId(), scenario.benRequest().getId());
        assertPracticeMatchCannotContainTariffOrFee();

        UUID offerId = asPractice(
                () -> workflow.offerSlot(scenario.slot().getId(), scenario.benRequest().getId()));

        assertThat(bookings.count()).isZero();
        assertThat(fees.count()).isZero();

        PortalViews.BookingReceipt receipt = asPatient(BEN, () -> workflow.acceptOffer(offerId));

        assertThat(receipt.amountCents()).isEqualTo(2_500);
        assertThat(receipt.feeStatus()).isEqualTo(FeeStatus.PAID);
        assertThat(bookings.count()).isEqualTo(1);
        assertThat(fees.count()).isEqualTo(1);
        PortalFee fee = fees.findAll().getFirst();
        assertThat(fee.getAmountCents()).isEqualTo(2_500);
        assertThat(fee.getServiceTier()).isEqualTo(ServiceTier.PERSONAL_25);
        assertThat(fee.getBooking().getId()).isEqualTo(receipt.bookingId());
        assertThat(slots.findById(scenario.slot().getId()).orElseThrow().getStatus())
                .isEqualTo(SlotStatus.BOOKED);
        assertThat(searchRequests.findById(scenario.benRequest().getId()).orElseThrow().getStatus())
                .isEqualTo(SearchRequestStatus.BOOKED);
        assertThat(searchRequests.findById(scenario.annaRequest().getId()).orElseThrow().getStatus())
                .isEqualTo(SearchRequestStatus.OPEN);
        assertThat(calendarGateway.findBySlotId(scenario.slot().getId()).orElseThrow().status())
                .isEqualTo(PracticeCalendarGateway.EntryStatus.BOOKED);
    }

    @Test
    void declinedOfferReopensSlotAndRequestAndCanBeReassignedToBen() {
        Scenario scenario = statutoryScenario();
        UUID annaOfferId = asPractice(
                () -> workflow.offerSlot(scenario.slot().getId(), scenario.annaRequest().getId()));

        asPatient(ANNA, () -> {
            workflow.declineOffer(annaOfferId);
            return null;
        });

        assertThat(offers.findById(annaOfferId).orElseThrow().getStatus())
                .isEqualTo(OfferStatus.DECLINED);
        assertThat(slots.findById(scenario.slot().getId()).orElseThrow().getStatus())
                .isEqualTo(SlotStatus.AVAILABLE);
        assertThat(searchRequests.findById(scenario.annaRequest().getId()).orElseThrow().getStatus())
                .isEqualTo(SearchRequestStatus.OPEN);
        assertThat(bookings.count()).isZero();
        assertThat(fees.count()).isZero();

        UUID benOfferId = asPractice(
                () -> workflow.offerSlot(scenario.slot().getId(), scenario.benRequest().getId()));
        PortalViews.BookingReceipt receipt = asPatient(BEN, () -> workflow.acceptOffer(benOfferId));

        assertThat(receipt.amountCents()).isEqualTo(2_500);
        assertThat(offers.findById(benOfferId).orElseThrow().getStatus())
                .isEqualTo(OfferStatus.ACCEPTED);
        assertThat(slots.findById(scenario.slot().getId()).orElseThrow().getStatus())
                .isEqualTo(SlotStatus.BOOKED);
        assertThat(bookings.count()).isEqualTo(1);
        assertThat(fees.count()).isEqualTo(1);
    }

    @Test
    void selfPayOnlySlotExcludesStatutoryRequestButIncludesExplicitSelfPayRequest() {
        LocalDateTime startsAt = tomorrowAtTenThirty();
        Practice practice = savePractice();
        PatientProfile anna = savePatient(ANNA, "Anna Alt", "10115");
        PatientProfile ben = savePatient(BEN, "Ben Beispiel", "10119");
        Instant now = Instant.now(clock);
        SearchRequest statutory = saveRequest(
                anna, startsAt, BillingType.STATUTORY, ServiceTier.AUTOMATIC_5,
                null, now.minusSeconds(120));
        SearchRequest selfPay = saveRequest(
                ben, startsAt, BillingType.SELF_PAY, ServiceTier.AUTOMATIC_5,
                null, now.minusSeconds(60));
        AppointmentSlot slot = saveSlot(practice, startsAt, Set.of(BillingType.SELF_PAY));

        List<PortalViews.PracticeMatchView> matches = asPractice(
                () -> workflow.matchingRequests(slot.getId()));

        assertThat(matches)
                .extracting(PortalViews.PracticeMatchView::requestId)
                .containsExactly(selfPay.getId())
                .doesNotContain(statutory.getId());
    }

    @Test
    void practiceCanCreateListAndUpdateItsOwnScheduledAppointments() {
        savePractice();
        savePractice("praxis.fremd", "Fremde Praxis", "10999");
        LocalDateTime originalStart = tomorrowAtTenThirty();
        PracticeAppointmentCommand original = practiceAppointmentCommand(
                "PAT-4711", AppointmentType.SKIN_CANCER_SCREENING, originalStart, 20);
        PracticeAppointmentCommand foreign = practiceAppointmentCommand(
                "FREMD-1", AppointmentType.CONSULTATION, originalStart.plusHours(1), 30);

        UUID appointmentId = asPractice(() -> workflow.createPracticeAppointment(original));
        runAs("praxis.fremd", "PRACTICE", () -> workflow.createPracticeAppointment(foreign));

        assertThat(asPractice(workflow::practiceAppointments))
                .singleElement()
                .satisfies(appointment -> {
                    assertThat(appointment.id()).isEqualTo(appointmentId);
                    assertThat(appointment.patientReference()).isEqualTo("PAT-4711");
                    assertThat(appointment.specialty()).isEqualTo(Specialty.DERMATOLOGY);
                    assertThat(appointment.appointmentType()).isEqualTo(AppointmentType.SKIN_CANCER_SCREENING);
                    assertThat(appointment.startsAt()).isEqualTo(originalStart);
                    assertThat(appointment.durationMinutes()).isEqualTo(20);
                    assertThat(appointment.status()).isEqualTo(PracticeAppointmentStatus.SCHEDULED);
                    assertThat(appointment.releasedSlotId()).isNull();
                    assertThat(appointment.releasedSlotStatus()).isNull();
                });

        LocalDateTime updatedStart = originalStart.plusDays(1).withHour(9).withMinute(15);
        PracticeAppointmentCommand updated = new PracticeAppointmentCommand(
                "PAT-4711-KORRIGIERT", Specialty.ORTHOPEDICS,
                AppointmentType.CONSULTATION, updatedStart, 35);
        asPractice(() -> {
            workflow.updatePracticeAppointment(appointmentId, updated);
            return null;
        });

        assertThat(asPractice(workflow::practiceAppointments))
                .singleElement()
                .satisfies(appointment -> {
                    assertThat(appointment.id()).isEqualTo(appointmentId);
                    assertThat(appointment.patientReference()).isEqualTo("PAT-4711-KORRIGIERT");
                    assertThat(appointment.specialty()).isEqualTo(Specialty.ORTHOPEDICS);
                    assertThat(appointment.appointmentType()).isEqualTo(AppointmentType.CONSULTATION);
                    assertThat(appointment.startsAt()).isEqualTo(updatedStart);
                    assertThat(appointment.durationMinutes()).isEqualTo(35);
                    assertThat(appointment.status()).isEqualTo(PracticeAppointmentStatus.SCHEDULED);
                });
    }

    @Test
    void practiceCanCancelItsOwnScheduledAppointment() {
        savePractice();
        UUID appointmentId = asPractice(() -> workflow.createPracticeAppointment(
                practiceAppointmentCommand("PAT-ABSAGE", AppointmentType.CONSULTATION,
                        tomorrowAtTenThirty(), 30)));

        asPractice(() -> {
            workflow.cancelPracticeAppointment(appointmentId);
            return null;
        });

        ReleaseAppointmentCommand release = new ReleaseAppointmentCommand(
                Set.of(BillingType.STATUTORY), true, "Kassenleistung");
        assertThatThrownBy(() -> asPractice(
                () -> workflow.releasePracticeAppointment(appointmentId, release)))
                .isInstanceOf(PortalException.class);

        assertThat(asPractice(workflow::practiceAppointments))
                .singleElement()
                .satisfies(appointment -> {
                    assertThat(appointment.id()).isEqualTo(appointmentId);
                    assertThat(appointment.status()).isEqualTo(PracticeAppointmentStatus.CANCELLED);
                    assertThat(appointment.releasedSlotId()).isNull();
                });
        assertThat(slots.count()).isZero();
    }

    @Test
    void releasingScheduledAppointmentIsIdempotentAndCreatesExactlyOneAvailableSlot() {
        savePractice();
        LocalDateTime startsAt = tomorrowAtTenThirty();
        UUID appointmentId = asPractice(() -> workflow.createPracticeAppointment(
                practiceAppointmentCommand("PAT-FREIGABE", AppointmentType.SKIN_CANCER_SCREENING,
                        startsAt, 25)));
        ReleaseAppointmentCommand release = new ReleaseAppointmentCommand(
                Set.of(BillingType.STATUTORY, BillingType.PRIVATE),
                false,
                "Kassen- oder Privatleistung; Zusatzleistungen separat.");

        UUID firstSlotId = asPractice(() -> workflow.releasePracticeAppointment(appointmentId, release));
        UUID secondSlotId = asPractice(() -> workflow.releasePracticeAppointment(appointmentId, release));

        assertThat(secondSlotId).isEqualTo(firstSlotId);
        assertThat(slots.count()).isEqualTo(1);
        PortalViews.PracticeSlotView releasedSlot = asPractice(workflow::practiceSlots).stream()
                .filter(slot -> slot.id().equals(firstSlotId))
                .findFirst()
                .orElseThrow();
        assertThat(releasedSlot.status()).isEqualTo(SlotStatus.AVAILABLE);
        assertThat(releasedSlot.specialty()).isEqualTo(Specialty.DERMATOLOGY);
        assertThat(releasedSlot.appointmentType()).isEqualTo(AppointmentType.SKIN_CANCER_SCREENING);
        assertThat(releasedSlot.startsAt()).isEqualTo(startsAt);
        assertThat(releasedSlot.durationMinutes()).isEqualTo(25);
        assertThat(releasedSlot.acceptedBillingTypes())
                .containsExactlyInAnyOrder(BillingType.STATUTORY, BillingType.PRIVATE);
        assertThat(releasedSlot.acceptsNewPatients()).isFalse();
        assertThat(releasedSlot.treatmentCostInformation())
                .isEqualTo("Kassen- oder Privatleistung; Zusatzleistungen separat.");
        assertThat(calendarGateway.findBySlotId(firstSlotId).orElseThrow().status())
                .isEqualTo(PracticeCalendarGateway.EntryStatus.PUBLISHED);
        assertThat(asPractice(workflow::practiceAppointments))
                .singleElement()
                .satisfies(appointment -> {
                    assertThat(appointment.status()).isEqualTo(PracticeAppointmentStatus.RELEASED);
                    assertThat(appointment.releasedSlotId()).isEqualTo(firstSlotId);
                    assertThat(appointment.releasedSlotStatus()).isEqualTo(SlotStatus.AVAILABLE);
                });
    }

    @Test
    void anotherPracticeCannotUpdateCancelOrReleaseForeignAppointment() {
        savePractice();
        savePractice("praxis.fremd", "Fremde Praxis", "10999");
        PracticeAppointmentCommand original = practiceAppointmentCommand(
                "PAT-EIGEN", AppointmentType.CONSULTATION, tomorrowAtTenThirty(), 30);
        UUID appointmentId = asPractice(() -> workflow.createPracticeAppointment(original));
        PracticeAppointmentCommand changed = practiceAppointmentCommand(
                "PAT-FREMDZUGRIFF", AppointmentType.ACUTE,
                tomorrowAtTenThirty().plusHours(1), 15);
        ReleaseAppointmentCommand release = new ReleaseAppointmentCommand(
                Set.of(BillingType.STATUTORY), true, "Kassenleistung");

        assertThatThrownBy(() -> runAs("praxis.fremd", "PRACTICE", () -> {
            workflow.updatePracticeAppointment(appointmentId, changed);
            return null;
        })).isInstanceOf(PortalException.class);
        assertThatThrownBy(() -> runAs("praxis.fremd", "PRACTICE", () -> {
            workflow.cancelPracticeAppointment(appointmentId);
            return null;
        })).isInstanceOf(PortalException.class);
        assertThatThrownBy(() -> runAs("praxis.fremd", "PRACTICE",
                () -> workflow.releasePracticeAppointment(appointmentId, release)))
                .isInstanceOf(PortalException.class);

        assertThat(asPractice(workflow::practiceAppointments))
                .singleElement()
                .satisfies(appointment -> {
                    assertThat(appointment.patientReference()).isEqualTo("PAT-EIGEN");
                    assertThat(appointment.status()).isEqualTo(PracticeAppointmentStatus.SCHEDULED);
                    assertThat(appointment.releasedSlotId()).isNull();
                });
        assertThat(slots.count()).isZero();
    }

    @Test
    void releasedAppointmentCannotBeEdited() {
        savePractice();
        UUID appointmentId = asPractice(() -> workflow.createPracticeAppointment(
                practiceAppointmentCommand("PAT-FIX", AppointmentType.CONSULTATION,
                        tomorrowAtTenThirty(), 30)));
        UUID releasedSlotId = asPractice(() -> workflow.releasePracticeAppointment(
                appointmentId,
                new ReleaseAppointmentCommand(Set.of(BillingType.STATUTORY), true, "Kassenleistung")));
        PracticeAppointmentCommand changed = practiceAppointmentCommand(
                "PAT-GEAENDERT", AppointmentType.ACUTE,
                tomorrowAtTenThirty().plusHours(1), 15);

        assertThatThrownBy(() -> asPractice(() -> {
            workflow.updatePracticeAppointment(appointmentId, changed);
            return null;
        })).isInstanceOf(PortalException.class);

        assertThat(asPractice(workflow::practiceAppointments))
                .singleElement()
                .satisfies(appointment -> {
                    assertThat(appointment.patientReference()).isEqualTo("PAT-FIX");
                    assertThat(appointment.status()).isEqualTo(PracticeAppointmentStatus.RELEASED);
                    assertThat(appointment.releasedSlotId()).isEqualTo(releasedSlotId);
                });
        assertThat(slots.count()).isEqualTo(1);
    }

    @Test
    void patientRoleIsDeniedAtPracticeAppointmentServiceBoundary() {
        PracticeAppointmentCommand command = practiceAppointmentCommand(
                "PAT-VERBOTEN", AppointmentType.CONSULTATION, tomorrowAtTenThirty(), 30);

        assertThatThrownBy(() -> asPatient(ANNA, () -> workflow.createPracticeAppointment(command)))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> asPatient(ANNA, workflow::practiceAppointments))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void practiceCanMaintainItsOwnTreatmentLanguages() {
        savePractice();

        PortalViews.PracticeProfileView initial = asPractice(workflow::ownPracticeProfile);
        assertThat(initial.treatmentLanguages()).containsExactly(SupportedLanguage.GERMAN);

        PortalViews.PracticeProfileView updated = asPractice(() ->
                workflow.updatePracticeTreatmentLanguages(Set.of(
                        SupportedLanguage.GERMAN,
                        SupportedLanguage.TURKISH,
                        SupportedLanguage.ARABIC)));

        assertThat(updated.treatmentLanguages()).containsExactlyInAnyOrder(
                SupportedLanguage.GERMAN,
                SupportedLanguage.TURKISH,
                SupportedLanguage.ARABIC);
        assertThat(practices.findByUsername(PRACTICE).orElseThrow().getTreatmentLanguages())
                .containsExactlyInAnyOrder(
                        SupportedLanguage.GERMAN,
                        SupportedLanguage.TURKISH,
                        SupportedLanguage.ARABIC);
        assertThatThrownBy(() -> asPractice(() ->
                workflow.updatePracticeTreatmentLanguages(Set.of())))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> asPatient(ANNA, workflow::ownPracticeProfile))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void requestedTreatmentLanguageFiltersPatientAndPracticeResults() {
        LocalDateTime startsAt = tomorrowAtTenThirty();
        Practice turkishPractice = savePractice(
                PRACTICE, "Türkischsprachige Hautarztpraxis", "10117",
                Set.of(SupportedLanguage.GERMAN, SupportedLanguage.TURKISH));
        Practice arabicPractice = savePractice(
                "praxis.arabisch", "Arabischsprachige Hautarztpraxis", "10115",
                Set.of(SupportedLanguage.GERMAN, SupportedLanguage.ARABIC));
        PatientProfile anna = savePatient(ANNA, "Anna Alt", "10115");
        SearchRequest request = saveRequest(
                anna, startsAt, SupportedLanguage.TURKISH, BillingType.STATUTORY,
                ServiceTier.AUTOMATIC_5, null, Instant.now(clock).minusSeconds(120));
        AppointmentSlot turkishSlot = saveSlot(
                turkishPractice, startsAt, Set.of(BillingType.STATUTORY));
        AppointmentSlot arabicSlot = saveSlot(
                arabicPractice, startsAt.plusMinutes(30), Set.of(BillingType.STATUTORY));

        assertThat(asPatient(ANNA, workflow::patientAvailabilities))
                .singleElement()
                .satisfies(result -> {
                    assertThat(result.slotId()).isEqualTo(turkishSlot.getId());
                    assertThat(result.requestedTreatmentLanguage()).isEqualTo(SupportedLanguage.TURKISH);
                    assertThat(result.practiceTreatmentLanguages())
                            .contains(SupportedLanguage.TURKISH);
                });
        assertThat(asPractice(() -> workflow.matchingRequests(turkishSlot.getId())))
                .singleElement()
                .satisfies(match -> {
                    assertThat(match.requestId()).isEqualTo(request.getId());
                    assertThat(match.treatmentLanguage()).isEqualTo(SupportedLanguage.TURKISH);
                });
        assertThat(runAs("praxis.arabisch", "PRACTICE",
                () -> workflow.matchingRequests(arabicSlot.getId())))
                .isEmpty();

        asPractice(() -> workflow.updatePracticeTreatmentLanguages(Set.of(SupportedLanguage.GERMAN)));
        assertThatThrownBy(() -> asPractice(() ->
                workflow.offerSlot(turkishSlot.getId(), request.getId())))
                .isInstanceOf(PortalException.class);
    }

    @Test
    void requestWithoutTreatmentLanguagePreferenceMatchesEveryPracticeLanguage() {
        LocalDateTime startsAt = tomorrowAtTenThirty();
        Practice practice = savePractice(
                PRACTICE, "Russischsprachige Hautarztpraxis", "10117",
                Set.of(SupportedLanguage.RUSSIAN));
        PatientProfile anna = savePatient(ANNA, "Anna Alt", "10115");
        saveRequest(
                anna, startsAt, null, BillingType.STATUTORY, ServiceTier.AUTOMATIC_5,
                null, Instant.now(clock).minusSeconds(120));
        AppointmentSlot slot = saveSlot(practice, startsAt, Set.of(BillingType.STATUTORY));

        assertThat(asPatient(ANNA, workflow::patientAvailabilities))
                .singleElement()
                .satisfies(result -> {
                    assertThat(result.slotId()).isEqualTo(slot.getId());
                    assertThat(result.requestedTreatmentLanguage()).isNull();
                    assertThat(result.practiceTreatmentLanguages())
                            .containsExactly(SupportedLanguage.RUSSIAN);
                });
    }

    @Test
    void offeredTreatmentLanguagesRemainCommittedAfterPracticeProfileChanges() {
        LocalDateTime startsAt = tomorrowAtTenThirty();
        Practice practice = savePractice(
                PRACTICE, "Türkischsprachige Hautarztpraxis", "10117",
                Set.of(SupportedLanguage.GERMAN, SupportedLanguage.TURKISH));
        PatientProfile anna = savePatient(ANNA, "Anna Alt", "10115");
        SearchRequest request = saveRequest(
                anna, startsAt, SupportedLanguage.TURKISH, BillingType.STATUTORY,
                ServiceTier.AUTOMATIC_5, null, Instant.now(clock).minusSeconds(120));
        AppointmentSlot slot = saveSlot(practice, startsAt, Set.of(BillingType.STATUTORY));

        UUID offerId = asPractice(() -> workflow.offerSlot(slot.getId(), request.getId()));
        asPractice(() -> workflow.updatePracticeTreatmentLanguages(Set.of(SupportedLanguage.GERMAN)));

        assertThat(asPatient(ANNA, workflow::patientOffers))
                .singleElement()
                .satisfies(offer -> {
                    assertThat(offer.id()).isEqualTo(offerId);
                    assertThat(offer.requestedTreatmentLanguage()).isEqualTo(SupportedLanguage.TURKISH);
                    assertThat(offer.practiceTreatmentLanguages())
                            .containsExactlyInAnyOrder(SupportedLanguage.GERMAN, SupportedLanguage.TURKISH);
                });

        asPatient(ANNA, () -> workflow.acceptOffer(offerId));

        assertThat(asPatient(ANNA, workflow::patientBookings))
                .singleElement()
                .satisfies(booking -> {
                    assertThat(booking.requestedTreatmentLanguage()).isEqualTo(SupportedLanguage.TURKISH);
                    assertThat(booking.practiceTreatmentLanguages())
                            .containsExactlyInAnyOrder(SupportedLanguage.GERMAN, SupportedLanguage.TURKISH);
                });
        assertThat(practices.findByUsername(PRACTICE).orElseThrow().getTreatmentLanguages())
                .containsExactly(SupportedLanguage.GERMAN);
    }

    @Test
    void patientSeesMatchingFreeSlotsFromSeveralPracticesInChronologicalOrder() {
        LocalDateTime startsAt = tomorrowAtTenThirty();
        PatientProfile anna = savePatient(ANNA, "Anna Alt", "10115");
        SearchRequest request = saveRequest(
                anna, startsAt, BillingType.STATUTORY, ServiceTier.AUTOMATIC_5,
                null, Instant.now(clock).minusSeconds(120));
        saveRequest(
                anna, startsAt, BillingType.STATUTORY, ServiceTier.PERSONAL_25,
                startsAt.toLocalDate(), Instant.now(clock).minusSeconds(60));

        Practice earlyPractice = savePractice(
                "praxis.derma.frueh", "Dermatologie Früh Demo", "10115");
        Practice middlePractice = savePractice(
                "praxis.derma.mitte", "Dermatologie Mitte Demo", "10117");
        Practice latePractice = savePractice(
                "praxis.derma.spaet", "Dermatologie Spät Demo", "10999");
        Practice selfPayPractice = savePractice(
                "praxis.derma.selbst", "Dermatologie Selbstzahler Demo", "10119");

        AppointmentSlot late = saveSlot(
                latePractice, startsAt.plusHours(1), Set.of(BillingType.STATUTORY));
        AppointmentSlot early = saveSlot(
                earlyPractice, startsAt.minusHours(1), Set.of(BillingType.STATUTORY, BillingType.PRIVATE));
        AppointmentSlot middle = saveSlot(
                middlePractice, startsAt, Set.of(BillingType.STATUTORY, BillingType.SELF_PAY));
        saveSlot(selfPayPractice, startsAt.minusMinutes(45), Set.of(BillingType.SELF_PAY));

        List<PortalViews.PatientAvailabilityView> availabilities = asPatient(
                ANNA, workflow::patientAvailabilities);

        assertThat(availabilities)
                .extracting(PortalViews.PatientAvailabilityView::slotId)
                .containsExactly(early.getId(), middle.getId(), late.getId());
        assertThat(availabilities)
                .extracting(PortalViews.PatientAvailabilityView::practiceName)
                .containsExactly(
                        "Dermatologie Früh Demo",
                        "Dermatologie Mitte Demo",
                        "Dermatologie Spät Demo");
        assertThat(availabilities)
                .allSatisfy(view -> {
                    assertThat(view.requestId()).isEqualTo(request.getId());
                    assertThat(view.requestedBillingType()).isEqualTo(BillingType.STATUTORY);
                    assertThat(view.portalFeeCents()).isEqualTo(500);
                });
        assertThat(searchRequests.findById(request.getId()).orElseThrow().getStatus())
                .isEqualTo(SearchRequestStatus.OPEN);
        assertThat(slots.findAll()).allMatch(slot -> slot.getStatus() == SlotStatus.AVAILABLE);
        assertThat(offers.count()).isZero();
        assertThat(bookings.count()).isZero();
        assertThat(fees.count()).isZero();
    }

    @Test
    @Transactional
    void demoCatalogContainsManySpecialistPracticesAndPatientResults() {
        DemoDataInitializer initializer = new DemoDataInitializer(
                clock, patientProfiles, practices, searchRequests, slots, bookings, calendarGateway);

        initializer.run(new DefaultApplicationArguments());
        initializer.run(new DefaultApplicationArguments());

        assertThat(practices.count()).isEqualTo(9);
        assertThat(slots.count()).isEqualTo(15);
        assertThat(patientProfiles.count()).isEqualTo(3);
        assertThat(searchRequests.count()).isEqualTo(3);
        assertThat(practices.findAll().stream()
                .flatMap(practice -> practice.getTreatmentLanguages().stream())
                .collect(java.util.stream.Collectors.toSet()))
                .containsExactlyInAnyOrder(SupportedLanguage.values());

        List<PortalViews.PatientAvailabilityView> statutoryResults = asPatient(
                ANNA, workflow::patientAvailabilities);
        assertThat(statutoryResults).hasSize(4);
        assertThat(statutoryResults)
                .extracting(PortalViews.PatientAvailabilityView::startsAt)
                .isSorted();
        assertThat(statutoryResults)
                .allSatisfy(result -> assertThat(result.acceptedBillingTypes())
                        .contains(BillingType.STATUTORY));

        List<PortalViews.PatientAvailabilityView> selfPayResults = asPatient(
                "patient.clara", workflow::patientAvailabilities);
        assertThat(selfPayResults).hasSize(3);
        assertThat(selfPayResults)
                .allSatisfy(result -> assertThat(result.acceptedBillingTypes())
                        .contains(BillingType.SELF_PAY));
    }

    @Test
    void twoConcurrentAcceptsReturnSameBookingAndCreateOneBookingAndFee() throws Exception {
        Scenario scenario = statutoryScenario();
        UUID offerId = asPractice(
                () -> workflow.offerSlot(scenario.slot().getId(), scenario.benRequest().getId()));
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);

        try {
            Future<PortalViews.BookingReceipt> first = executor.submit(
                    () -> acceptWhenReleased(offerId, ready, start));
            Future<PortalViews.BookingReceipt> second = executor.submit(
                    () -> acceptWhenReleased(offerId, ready, start));

            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            PortalViews.BookingReceipt firstReceipt = first.get(30, TimeUnit.SECONDS);
            PortalViews.BookingReceipt secondReceipt = second.get(30, TimeUnit.SECONDS);

            assertThat(firstReceipt.bookingId()).isEqualTo(secondReceipt.bookingId());
            assertThat(firstReceipt.feeId()).isEqualTo(secondReceipt.feeId());
            assertThat(bookings.count()).isEqualTo(1);
            assertThat(fees.count()).isEqualTo(1);
            assertThat(fees.findAll().getFirst().getAmountCents()).isEqualTo(2_500);
        } finally {
            start.countDown();
            executor.shutdownNow();
            assertThat(executor.awaitTermination(10, TimeUnit.SECONDS)).isTrue();
        }
    }

    @Test
    void patientCannotAcceptAnotherPatientsPendingOffer() {
        Scenario scenario = statutoryScenario();
        UUID offerId = asPractice(
                () -> workflow.offerSlot(scenario.slot().getId(), scenario.benRequest().getId()));

        assertThatThrownBy(() -> asPatient(ANNA, () -> workflow.acceptOffer(offerId)))
                .isInstanceOf(PortalException.class)
                .hasMessageContaining("anderen Patientenkonto");

        assertThat(offers.findById(offerId).orElseThrow().getStatus()).isEqualTo(OfferStatus.PENDING);
        assertThat(bookings.count()).isZero();
        assertThat(fees.count()).isZero();
    }

    @Test
    void anotherPracticeCannotOfferOrCancelTheForeignSlot() {
        Scenario scenario = statutoryScenario();

        assertThatThrownBy(() -> runAs("praxis.fremd", "PRACTICE",
                () -> workflow.offerSlot(scenario.slot().getId(), scenario.benRequest().getId())))
                .isInstanceOf(PortalException.class)
                .hasMessageContaining("anderen Praxis");
        assertThat(slots.findById(scenario.slot().getId()).orElseThrow().getStatus())
                .isEqualTo(SlotStatus.AVAILABLE);
        assertThat(offers.count()).isZero();

        UUID offerId = asPractice(
                () -> workflow.offerSlot(scenario.slot().getId(), scenario.benRequest().getId()));
        PortalViews.BookingReceipt receipt = asPatient(BEN, () -> workflow.acceptOffer(offerId));

        assertThatThrownBy(() -> runAs("praxis.fremd", "PRACTICE", () -> {
            workflow.cancelBooking(receipt.bookingId());
            return null;
        }))
                .isInstanceOf(PortalException.class)
                .hasMessageContaining("anderen Praxis");
        assertThat(bookings.findById(receipt.bookingId()).orElseThrow().getStatus())
                .isEqualTo(BookingStatus.CONFIRMED);
        assertThat(fees.findByBooking_Id(receipt.bookingId()).orElseThrow().getStatus())
                .isEqualTo(FeeStatus.PAID);
    }

    @Test
    void patientRoleIsDeniedAtPracticeServiceBoundary() {
        Scenario scenario = statutoryScenario();

        assertThatThrownBy(() -> asPatient(ANNA,
                () -> workflow.matchingRequests(scenario.slot().getId())))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void expiredOfferReleasesSlotAndRequestForReassignment() {
        Scenario scenario = statutoryScenario();
        Instant now = Instant.now(clock);
        AppointmentOffer expired = new AppointmentOffer(
                scenario.slot(), scenario.annaRequest(), now.minusSeconds(1_800), now.minusSeconds(60));
        scenario.slot().markOffered();
        scenario.annaRequest().markOffered();
        slots.saveAndFlush(scenario.slot());
        searchRequests.saveAndFlush(scenario.annaRequest());
        offers.saveAndFlush(expired);

        offerExpiryService.expireDueOffers();

        assertThat(offers.findById(expired.getId()).orElseThrow().getStatus()).isEqualTo(OfferStatus.EXPIRED);
        assertThat(slots.findById(scenario.slot().getId()).orElseThrow().getStatus()).isEqualTo(SlotStatus.AVAILABLE);
        assertThat(searchRequests.findById(scenario.annaRequest().getId()).orElseThrow().getStatus())
                .isEqualTo(SearchRequestStatus.OPEN);
        UUID reassigned = asPractice(
                () -> workflow.offerSlot(scenario.slot().getId(), scenario.benRequest().getId()));
        assertThat(offers.findById(reassigned).orElseThrow().getStatus()).isEqualTo(OfferStatus.PENDING);
    }

    @Test
    void practiceCancellationReopensSearchAndMarksPaidFeeForRefund() {
        Scenario scenario = statutoryScenario();
        UUID offerId = asPractice(
                () -> workflow.offerSlot(scenario.slot().getId(), scenario.benRequest().getId()));
        PortalViews.BookingReceipt receipt = asPatient(BEN, () -> workflow.acceptOffer(offerId));

        asPractice(() -> {
            workflow.cancelBooking(receipt.bookingId());
            return null;
        });

        assertThat(bookings.findById(receipt.bookingId()).orElseThrow().getStatus())
                .isEqualTo(BookingStatus.CANCELLED_BY_PRACTICE);
        assertThat(slots.findById(scenario.slot().getId()).orElseThrow().getStatus())
                .isEqualTo(SlotStatus.CANCELLED);
        assertThat(searchRequests.findById(scenario.benRequest().getId()).orElseThrow().getStatus())
                .isEqualTo(SearchRequestStatus.OPEN);
        assertThat(fees.findByBooking_Id(receipt.bookingId()).orElseThrow().getStatus())
                .isEqualTo(FeeStatus.REFUND_PENDING);
    }

    private PracticeAppointmentCommand practiceAppointmentCommand(
            String patientReference,
            AppointmentType appointmentType,
            LocalDateTime startsAt,
            int durationMinutes) {
        return new PracticeAppointmentCommand(
                patientReference,
                Specialty.DERMATOLOGY,
                appointmentType,
                startsAt,
                durationMinutes);
    }

    private PortalViews.BookingReceipt acceptWhenReleased(
            UUID offerId, CountDownLatch ready, CountDownLatch start) throws InterruptedException {
        ready.countDown();
        if (!start.await(10, TimeUnit.SECONDS)) {
            throw new AssertionError("The concurrent acceptance start signal was not received");
        }
        return asPatient(BEN, () -> workflow.acceptOffer(offerId));
    }

    private Scenario statutoryScenario() {
        LocalDateTime startsAt = tomorrowAtTenThirty();
        Practice practice = savePractice();
        PatientProfile anna = savePatient(ANNA, "Anna Alt", "10115");
        PatientProfile ben = savePatient(BEN, "Ben Beispiel", "10119");
        Instant now = Instant.now(clock);
        SearchRequest annaRequest = saveRequest(
                anna, startsAt, BillingType.STATUTORY, ServiceTier.AUTOMATIC_5,
                null, now.minusSeconds(120));
        SearchRequest benRequest = saveRequest(
                ben, startsAt, BillingType.STATUTORY, ServiceTier.PERSONAL_25,
                startsAt.toLocalDate(), now.minusSeconds(60));
        AppointmentSlot slot = saveSlot(practice, startsAt, Set.of(BillingType.STATUTORY));
        return new Scenario(slot, annaRequest, benRequest);
    }

    private Practice savePractice() {
        return savePractice(PRACTICE, "Hautarztpraxis am Park", "10117");
    }

    private Practice savePractice(String username, String name, String postalCode) {
        return savePractice(username, name, postalCode, Set.of(SupportedLanguage.GERMAN));
    }

    private Practice savePractice(
            String username,
            String name,
            String postalCode,
            Set<SupportedLanguage> treatmentLanguages) {
        return practices.saveAndFlush(new Practice(
                username,
                name,
                "Demoallee 17",
                postalCode,
                "Berlin",
                "+49 30 555 0100",
                52.5163,
                13.3889,
                treatmentLanguages));
    }

    private PatientProfile savePatient(String username, String displayName, String postalCode) {
        return patientProfiles.saveAndFlush(new PatientProfile(
                username,
                displayName,
                postalCode,
                "Berlin",
                52.52,
                13.40));
    }

    private SearchRequest saveRequest(
            PatientProfile patient,
            LocalDateTime startsAt,
            BillingType billingType,
            ServiceTier serviceTier,
            LocalDate neededBy,
            Instant createdAt) {
        return saveRequest(patient, startsAt, null, billingType, serviceTier, neededBy, createdAt);
    }

    private SearchRequest saveRequest(
            PatientProfile patient,
            LocalDateTime startsAt,
            SupportedLanguage treatmentLanguage,
            BillingType billingType,
            ServiceTier serviceTier,
            LocalDate neededBy,
            Instant createdAt) {
        return searchRequests.saveAndFlush(new SearchRequest(
                patient,
                Specialty.DERMATOLOGY,
                AppointmentType.SKIN_CANCER_SCREENING,
                "Berlin",
                patient.getPostalCode(),
                patient.getLatitude(),
                patient.getLongitude(),
                15,
                List.of(new AvailabilityWindow(startsAt.minusHours(2), startsAt.plusHours(2))),
                true,
                true,
                treatmentLanguage,
                billingType,
                serviceTier,
                neededBy,
                createdAt));
    }

    private AppointmentSlot saveSlot(
            Practice practice,
            LocalDateTime startsAt,
            Set<BillingType> acceptedBillingTypes) {
        AppointmentSlot slot = slots.saveAndFlush(new AppointmentSlot(
                practice,
                Specialty.DERMATOLOGY,
                AppointmentType.SKIN_CANCER_SCREENING,
                startsAt,
                20,
                acceptedBillingTypes,
                true,
                CalendarSource.LOCAL_DEMO,
                "TEST-" + UUID.randomUUID(),
                acceptedBillingTypes.contains(BillingType.SELF_PAY)
                        ? "Behandlungskosten nach GOÄ; separat zur Portalgebühr."
                        : "Kassenleistung; mögliche Zusatzleistungen separat.",
                Instant.now(clock)));
        calendarGateway.publish(new PracticeCalendarGateway.PublishSlotCommand(
                slot.getId(),
                practice.getId(),
                slot.getSpecialty(),
                slot.getAppointmentType(),
                slot.getStartAt(),
                Duration.ofMinutes(slot.getDurationMinutes())));
        return slot;
    }

    private LocalDateTime tomorrowAtTenThirty() {
        return LocalDate.now(clock).plusDays(1).atTime(10, 30);
    }

    private static void assertPracticeMatchCannotContainTariffOrFee() {
        List<String> componentNames = Arrays.stream(PortalViews.PracticeMatchView.class.getRecordComponents())
                .map(RecordComponent::getName)
                .toList();
        List<Class<?>> componentTypes = Arrays.stream(PortalViews.PracticeMatchView.class.getRecordComponents())
                .map(RecordComponent::getType)
                .toList();

        assertThat(componentNames)
                .doesNotContain("serviceTier", "portalFeeCents", "fee", "tariff");
        assertThat(componentTypes).doesNotContain(ServiceTier.class);
    }

    private <T> T asPractice(Supplier<T> action) {
        return runAs(PRACTICE, "PRACTICE", action);
    }

    private <T> T asPatient(String username, Supplier<T> action) {
        return runAs(username, "PATIENT", action);
    }

    private static <T> T runAs(String username, String role, Supplier<T> action) {
        SecurityContext previous = SecurityContextHolder.getContext();
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                username,
                "test-only",
                List.of(new SimpleGrantedAuthority("ROLE_" + role))));
        SecurityContextHolder.setContext(context);
        try {
            return action.get();
        } finally {
            SecurityContextHolder.setContext(previous);
        }
    }

    private record Scenario(
            AppointmentSlot slot,
            SearchRequest annaRequest,
            SearchRequest benRequest) {
    }
}
