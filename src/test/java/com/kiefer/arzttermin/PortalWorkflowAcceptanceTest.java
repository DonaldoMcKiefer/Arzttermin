package com.kiefer.arzttermin;

import com.kiefer.arzttermin.calendar.PracticeCalendarGateway;
import com.kiefer.arzttermin.config.AppConfig;
import com.kiefer.arzttermin.demo.DemoDataInitializer;
import com.kiefer.arzttermin.domain.AppointmentOffer;
import com.kiefer.arzttermin.domain.AppointmentSlot;
import com.kiefer.arzttermin.domain.AppointmentType;
import com.kiefer.arzttermin.domain.AvailabilityMode;
import com.kiefer.arzttermin.domain.AvailabilityWindow;
import com.kiefer.arzttermin.domain.BillingType;
import com.kiefer.arzttermin.domain.BookingStatus;
import com.kiefer.arzttermin.domain.CalendarSource;
import com.kiefer.arzttermin.domain.DateRangeAvailability;
import com.kiefer.arzttermin.domain.FeeStatus;
import com.kiefer.arzttermin.domain.OfferStatus;
import com.kiefer.arzttermin.domain.PatientProfile;
import com.kiefer.arzttermin.domain.PortalUserAccount;
import com.kiefer.arzttermin.domain.PortalFee;
import com.kiefer.arzttermin.domain.Practice;
import com.kiefer.arzttermin.domain.PracticeAppointmentStatus;
import com.kiefer.arzttermin.domain.PvsIntegrationMode;
import com.kiefer.arzttermin.domain.PvsIntegrationStatus;
import com.kiefer.arzttermin.domain.PvsProvider;
import com.kiefer.arzttermin.domain.PvsSyncRunStatus;
import com.kiefer.arzttermin.domain.RecurringSlotQuotaStatus;
import com.kiefer.arzttermin.domain.SearchRequest;
import com.kiefer.arzttermin.domain.SearchRequestStatus;
import com.kiefer.arzttermin.domain.ServiceTier;
import com.kiefer.arzttermin.domain.SlotStatus;
import com.kiefer.arzttermin.domain.Specialty;
import com.kiefer.arzttermin.domain.SupportedLanguage;
import com.kiefer.arzttermin.domain.UserSessionAudit;
import com.kiefer.arzttermin.repository.AppointmentOfferRepository;
import com.kiefer.arzttermin.repository.AppointmentSlotRepository;
import com.kiefer.arzttermin.repository.BookingRepository;
import com.kiefer.arzttermin.repository.PatientProfileRepository;
import com.kiefer.arzttermin.repository.PortalUserAccountRepository;
import com.kiefer.arzttermin.repository.PortalFeeRepository;
import com.kiefer.arzttermin.repository.PracticeRepository;
import com.kiefer.arzttermin.repository.PracticePvsIntegrationRepository;
import com.kiefer.arzttermin.repository.PvsSyncRunRepository;
import com.kiefer.arzttermin.repository.SearchRequestRepository;
import com.kiefer.arzttermin.repository.UserSessionAuditRepository;
import com.kiefer.arzttermin.service.OfferExpiryService;
import com.kiefer.arzttermin.service.PatientRegistrationException;
import com.kiefer.arzttermin.service.PatientRegistrationFailure;
import com.kiefer.arzttermin.service.PatientRegistrationService;
import com.kiefer.arzttermin.service.PortalWorkflowService;
import com.kiefer.arzttermin.service.PortalException;
import com.kiefer.arzttermin.service.SessionAuditService;
import com.kiefer.arzttermin.service.SlotCsvParser;
import com.kiefer.arzttermin.service.pvs.PvsIntegrationService;
import com.kiefer.arzttermin.service.pvs.PvsIntegrationProperties;
import com.kiefer.arzttermin.service.pvs.dto.PvsIntegrationAdminView;
import com.kiefer.arzttermin.service.pvs.dto.PvsIntegrationView;
import com.kiefer.arzttermin.service.pvs.dto.PvsSyncReceipt;
import com.kiefer.arzttermin.service.dto.DeactivateRecurringSlotQuotaResult;
import com.kiefer.arzttermin.service.dto.PracticeDoctorCommand;
import com.kiefer.arzttermin.service.dto.PatientRegistrationCommand;
import com.kiefer.arzttermin.service.dto.PracticeAppointmentCommand;
import com.kiefer.arzttermin.service.dto.PracticeLocationCommand;
import com.kiefer.arzttermin.service.dto.PracticeRoomCommand;
import com.kiefer.arzttermin.service.dto.PortalViews;
import com.kiefer.arzttermin.service.dto.RecurringSlotConflictDecision;
import com.kiefer.arzttermin.service.dto.RecurringSlotConflictItemView;
import com.kiefer.arzttermin.service.dto.RecurringSlotConflictKind;
import com.kiefer.arzttermin.service.dto.RecurringSlotConflictResolution;
import com.kiefer.arzttermin.service.dto.RecurringSlotConflictView;
import com.kiefer.arzttermin.service.dto.RecurringSlotQuotaCommand;
import com.kiefer.arzttermin.service.dto.RecurringSlotQuotaPreview;
import com.kiefer.arzttermin.service.dto.RecurringSlotQuotaReceipt;
import com.kiefer.arzttermin.service.dto.ReleaseAppointmentCommand;
import com.kiefer.arzttermin.service.dto.SearchRequestCommand;
import com.kiefer.arzttermin.service.dto.SessionAuditView;
import com.kiefer.arzttermin.service.dto.SlotCommand;
import com.kiefer.arzttermin.service.dto.SlotCsvImport;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.lang.reflect.RecordComponent;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import java.util.stream.IntStream;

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
    private static final String FOREIGN_PRACTICE = "praxis.derma.friedrich";
    private static final String ARABIC_PRACTICE = "praxis.derma.invaliden";

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private PortalWorkflowService workflow;

    @Autowired
    private SlotCsvParser slotCsvParser;

    @Autowired
    private OfferExpiryService offerExpiryService;

    @Autowired
    private PatientProfileRepository patientProfiles;

    @Autowired
    private PortalUserAccountRepository userAccounts;

    @Autowired
    private PatientRegistrationService patientRegistrationService;

    @Autowired
    private UserDetailsService userDetailsService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private PracticeRepository practices;

    @Autowired
    private PracticePvsIntegrationRepository pvsIntegrations;

    @Autowired
    private PvsSyncRunRepository pvsSyncRuns;

    @Autowired
    private PvsIntegrationService pvsIntegrationService;

    @Autowired
    private PvsIntegrationProperties pvsIntegrationProperties;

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
    private SessionAuditService sessionAuditService;

    @Autowired
    private UserSessionAuditRepository sessionAudits;

    @Autowired
    private Clock clock;

    @BeforeEach
    void cleanDatabase() {
        SecurityContextHolder.clearContext();
        pvsIntegrationProperties.setLiveEnabled(false);
        pvsIntegrationProperties.setMedatixxHealthhubEnabled(false);
        pvsIntegrationProperties.setTomedoProEnabled(false);
        jdbc.execute("""
                TRUNCATE TABLE
                    portal_user_account,
                    pvs_sync_run,
                    practice_pvs_integration,
                    user_session_audit,
                    practice_contact,
                    practice_treatment_language,
                    portal_fee,
                    booking,
                    appointment_offer_treatment_language,
                    appointment_offer,
                    appointment_slot_billing,
                    appointment_slot,
                    practice_appointment,
                    recurring_slot_quota_billing,
                    recurring_slot_quota,
                    practice_room,
                    practice_doctor,
                    practice_location,
                    search_request_weekday,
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
        pvsIntegrationProperties.setLiveEnabled(false);
        pvsIntegrationProperties.setMedatixxHealthhubEnabled(false);
        pvsIntegrationProperties.setTomedoProEnabled(false);
    }

    @Test
    void patientSelfSignupPersistsAHashedPatientOnlyLoginAndRejectsDuplicates() {
        String rawPassword = "mein-sicheres-passwort-2026";

        PatientRegistrationService.RegistrationReceipt receipt = patientRegistrationService.register(
                new PatientRegistrationCommand(
                        "  Petra Beispiel  ",
                        "  Petra.Beispiel@Example.org  ",
                        "10115",
                        "Berlin",
                        rawPassword,
                        rawPassword,
                        true));

        assertThat(receipt.username()).isEqualTo("petra.beispiel@example.org");
        PatientProfile profile = patientProfiles.findByUsername(receipt.username()).orElseThrow();
        assertThat(profile.getDisplayName()).isEqualTo("Petra Beispiel");
        assertThat(profile.getPostalCode()).isEqualTo("10115");

        PortalUserAccount account = userAccounts.findByUsername(receipt.username()).orElseThrow();
        assertThat(account.getRole()).isEqualTo("PATIENT");
        assertThat(account.isEnabled()).isTrue();
        assertThat(account.getPasswordHash()).isNotEqualTo(rawPassword);
        assertThat(passwordEncoder.matches(rawPassword, account.getPasswordHash())).isTrue();
        assertThat(account.getPrivacyVersion()).isNotBlank();

        UserDetails login = userDetailsService.loadUserByUsername("Petra.Beispiel@Example.org");
        assertThat(login.getAuthorities())
                .extracting(authority -> authority.getAuthority())
                .containsExactly("ROLE_PATIENT");

        assertThatThrownBy(() -> patientRegistrationService.register(
                new PatientRegistrationCommand(
                        "Andere Person",
                        "PETRA.BEISPIEL@EXAMPLE.ORG",
                        "10115",
                        "Berlin",
                        rawPassword,
                        rawPassword,
                        true)))
                .isInstanceOfSatisfying(PatientRegistrationException.class,
                        exception -> assertThat(exception.getFailure())
                                .isEqualTo(PatientRegistrationFailure.EMAIL_ALREADY_REGISTERED));
        assertThat(userAccounts.count()).isEqualTo(1);
        assertThat(patientProfiles.count()).isEqualTo(1);
    }

    @Test
    void pvsActivationIsTenantSafeIdempotentAndAuditsTheThreeMonthSimulation() {
        Practice practice = savePractice();
        savePractice(FOREIGN_PRACTICE, "Fremde Praxis", "10999");

        assertThatThrownBy(() -> asPatient(ANNA, () ->
                pvsIntegrationService.requestActivation(PvsProvider.MEDATIXX_HEALTHHUB)))
                .isInstanceOf(AccessDeniedException.class);

        PvsIntegrationView requested = asPractice(() ->
                pvsIntegrationService.requestActivation(PvsProvider.MEDATIXX_HEALTHHUB));
        PvsIntegrationView repeatedRequest = asPractice(() ->
                pvsIntegrationService.requestActivation(PvsProvider.MEDATIXX_HEALTHHUB));

        assertThat(requested.status()).isEqualTo(PvsIntegrationStatus.PENDING_APPROVAL);
        assertThat(requested.mode()).isEqualTo(PvsIntegrationMode.SIMULATION);
        assertThat(repeatedRequest.id()).isEqualTo(requested.id());
        assertThat(repeatedRequest.requestedAt()).isEqualTo(requested.requestedAt());
        assertThat(pvsIntegrations.count()).isOne();
        assertThatThrownBy(() -> asPractice(() ->
                pvsIntegrationService.requestActivation(PvsProvider.TOMEDO_PRO)))
                .isInstanceOf(PortalException.class)
                .hasMessageContaining("nicht mehr geändert");
        assertThatThrownBy(() -> asPractice(pvsIntegrationService::synchronizeOwn))
                .isInstanceOf(PortalException.class)
                .hasMessageContaining("aktivierte");

        assertThat(runAs(FOREIGN_PRACTICE, "PRACTICE", pvsIntegrationService::ownIntegration))
                .isEmpty();
        assertThatThrownBy(() -> runAs(
                FOREIGN_PRACTICE, "PRACTICE", pvsIntegrationService::synchronizeOwn))
                .isInstanceOf(PortalException.class)
                .hasMessageContaining("noch keine PVS-Schnittstelle");
        assertThatThrownBy(() -> asPractice(() -> pvsIntegrationService.activate(requested.id())))
                .isInstanceOf(AccessDeniedException.class);

        Page<PvsIntegrationAdminView> requests = asStaff(() ->
                pvsIntegrationService.findIntegrations(PageRequest.of(0, 20)));
        assertThat(requests.getTotalElements()).isOne();
        assertThat(requests.getContent().getFirst().practiceId()).isEqualTo(practice.getId());

        PvsIntegrationAdminView activated = asStaff(() ->
                pvsIntegrationService.activate(requested.id()));
        PvsIntegrationAdminView repeatedActivation = asStaff(() ->
                pvsIntegrationService.activate(requested.id()));

        assertThat(activated.status()).isEqualTo(PvsIntegrationStatus.ACTIVE);
        assertThat(activated.externalPracticeReference()).isEqualTo("DEMO-" + practice.getId());
        assertThat(repeatedActivation.activatedAt()).isEqualTo(activated.activatedAt());
        assertThat(repeatedActivation.activatedBy()).isEqualTo(activated.activatedBy());

        PvsSyncReceipt receipt = asPractice(pvsIntegrationService::synchronizeOwn);

        assertThat(receipt.status()).isEqualTo(PvsSyncRunStatus.SUCCEEDED);
        assertThat(receipt.mode()).isEqualTo(PvsIntegrationMode.SIMULATION);
        assertThat(receipt.importedCount()).isPositive();
        assertThat(receipt.windowUntil()).isAfter(receipt.windowFrom().plusSeconds(89L * 24 * 3600));
        assertThat(receipt.windowUntil()).isBefore(receipt.windowFrom().plusSeconds(93L * 24 * 3600));
        assertThat(asPractice(workflow::practiceAppointments))
                .hasSize(receipt.importedCount())
                .allMatch(appointment -> appointment.patientReference().startsWith("PVS-"));
        assertThat(pvsSyncRuns.count()).isOne();
        assertThat(pvsSyncRuns.findById(receipt.runId()).orElseThrow().getStatus())
                .isEqualTo(PvsSyncRunStatus.SUCCEEDED);

        PvsSyncReceipt repeatedSync = asPractice(pvsIntegrationService::synchronizeOwn);
        assertThat(repeatedSync.status()).isEqualTo(PvsSyncRunStatus.SUCCEEDED);
        assertThat(repeatedSync.importedCount()).isZero();
        assertThat(asPractice(workflow::practiceAppointments)).hasSize(receipt.importedCount());
        assertThat(pvsSyncRuns.count()).isEqualTo(2);

        jdbc.update("""
                UPDATE pvs_sync_run
                   SET status = 'RUNNING', completed_at = NULL
                 WHERE id = ?
                """, repeatedSync.runId());
        jdbc.update("""
                UPDATE practice_pvs_integration
                   SET last_sync_status = 'RUNNING',
                       last_sync_started_at = CURRENT_TIMESTAMP - INTERVAL '11 minutes',
                       last_sync_completed_at = NULL,
                       last_sync_message = NULL
                 WHERE id = ?
                """, requested.id());

        PvsSyncReceipt recoveredSync = asPractice(pvsIntegrationService::synchronizeOwn);
        assertThat(recoveredSync.status()).isEqualTo(PvsSyncRunStatus.SUCCEEDED);
        assertThat(pvsSyncRuns.findById(repeatedSync.runId()).orElseThrow().getStatus())
                .isEqualTo(PvsSyncRunStatus.FAILED);
        assertThat(pvsSyncRuns.count()).isEqualTo(3);

        pvsIntegrationProperties.setLiveEnabled(true);
        pvsIntegrationProperties.setMedatixxHealthhubEnabled(true);
        PvsIntegrationAdminView switchable = asStaff(() ->
                pvsIntegrationService.findIntegrations(PageRequest.of(0, 20))
                        .getContent().getFirst());
        assertThat(switchable.canSwitchToLive()).isTrue();
        PvsIntegrationAdminView switched = asStaff(() ->
                pvsIntegrationService.switchToLive(requested.id(), "tenant-live-berlin"));
        assertThat(switched.mode()).isEqualTo(PvsIntegrationMode.LIVE);
        assertThat(switched.externalPracticeReference()).isEqualTo("tenant-live-berlin");
        assertThat(switched.activatedAt()).isEqualTo(activated.activatedAt());
        assertThat(switched.activatedBy()).isEqualTo(activated.activatedBy());

        List<String> integrationColumns = jdbc.queryForList("""
                SELECT column_name
                  FROM information_schema.columns
                 WHERE table_schema = 'public'
                   AND table_name = 'practice_pvs_integration'
                """, String.class);
        assertThat(integrationColumns)
                .doesNotContain("password", "client_secret", "access_token", "refresh_token");
    }

    @Test
    void livePvsTenantReferenceIsUniqueAndUnconfiguredGatewayFailureRemainsAuditable() {
        savePractice();
        savePractice(FOREIGN_PRACTICE, "Fremde Praxis", "10999");
        pvsIntegrationProperties.setLiveEnabled(true);
        pvsIntegrationProperties.setMedatixxHealthhubEnabled(true);

        PvsIntegrationView firstRequest = asPractice(() ->
                pvsIntegrationService.requestActivation(PvsProvider.MEDATIXX_HEALTHHUB));
        PvsIntegrationView secondRequest = runAs(FOREIGN_PRACTICE, "PRACTICE", () ->
                pvsIntegrationService.requestActivation(PvsProvider.MEDATIXX_HEALTHHUB));

        PvsIntegrationAdminView firstActivation = asStaff(() ->
                pvsIntegrationService.activate(firstRequest.id(), "tenant-berlin-42"));
        assertThat(firstActivation.mode()).isEqualTo(PvsIntegrationMode.LIVE);
        assertThat(firstActivation.externalPracticeReference()).isEqualTo("tenant-berlin-42");
        assertThatThrownBy(() -> asStaff(() ->
                pvsIntegrationService.activate(secondRequest.id(), "tenant-berlin-42")))
                .isInstanceOf(PortalException.class)
                .hasMessageContaining("bereits einer anderen Praxis");

        PvsSyncReceipt failed = asPractice(pvsIntegrationService::synchronizeOwn);

        assertThat(failed.status()).isEqualTo(PvsSyncRunStatus.FAILED);
        assertThat(failed.message()).doesNotContain("token", "secret", "patient");
        assertThat(pvsSyncRuns.findById(failed.runId()).orElseThrow().getStatus())
                .isEqualTo(PvsSyncRunStatus.FAILED);
        UUID practiceId = practices.findByUsername(PRACTICE).orElseThrow().getId();
        assertThat(pvsIntegrations.findByPractice_Id(practiceId).orElseThrow().getLastSyncStatus())
                .isEqualTo(PvsSyncRunStatus.FAILED);
    }

    @Test
    void sessionAuditPersistsTheFullLifecycleWithoutARealSessionIdentifier() {
        UUID auditId = UUID.randomUUID();
        Instant startedAt = Instant.parse("2026-11-30T10:00:00Z");
        Instant authenticatedAt = startedAt.plusSeconds(5);
        Instant lastSeenAt = startedAt.plusSeconds(65);
        Instant endedAt = startedAt.plusSeconds(120);

        sessionAuditService.openIfAbsent(auditId, startedAt);
        sessionAuditService.openIfAbsent(auditId, startedAt);
        sessionAuditService.authenticate(auditId, ANNA, authenticatedAt);
        sessionAuditService.touch(auditId, lastSeenAt);
        sessionAuditService.touch(auditId, authenticatedAt);
        sessionAuditService.close(auditId, endedAt);
        sessionAuditService.close(auditId, endedAt.plusSeconds(10));

        UserSessionAudit audit = sessionAudits.findById(auditId).orElseThrow();
        assertThat(audit.getUsername()).isEqualTo(ANNA);
        assertThat(audit.getStartedAt()).isEqualTo(startedAt);
        assertThat(audit.getAuthenticatedAt()).isEqualTo(authenticatedAt);
        assertThat(audit.getLastSeenAt()).isEqualTo(lastSeenAt);
        assertThat(audit.getEndedAt()).isEqualTo(endedAt);
        assertThat(sessionAudits.count()).isOne();

        List<String> auditColumns = jdbc.queryForList("""
                SELECT column_name
                  FROM information_schema.columns
                 WHERE table_schema = 'public'
                   AND table_name = 'user_session_audit'
                """, String.class);
        assertThat(auditColumns)
                .doesNotContain("session_id", "session_id_hash", "ip_address", "user_agent");
    }

    @Test
    void staffCanPageSessionAuditsNewestFirstButPatientsCannotReadThem() {
        Instant firstStart = Instant.parse("2026-11-01T10:00:00Z");
        IntStream.range(0, 25).forEach(index -> sessionAuditService.openIfAbsent(
                UUID.randomUUID(), firstStart.plusSeconds(index)));

        Page<SessionAuditView> firstPage = asStaff(() ->
                sessionAuditService.findSessions(PageRequest.of(0, 20)));
        Page<SessionAuditView> secondPage = asStaff(() ->
                sessionAuditService.findSessions(PageRequest.of(1, 20)));

        assertThat(firstPage.getTotalElements()).isEqualTo(25);
        assertThat(firstPage.getTotalPages()).isEqualTo(2);
        assertThat(firstPage.getContent()).hasSize(20);
        assertThat(secondPage.getContent()).hasSize(5);
        assertThat(firstPage.getContent())
                .extracting(SessionAuditView::startedAt)
                .isSortedAccordingTo(Comparator.reverseOrder())
                .startsWith(firstStart.plusSeconds(24))
                .endsWith(firstStart.plusSeconds(5));
        assertThat(secondPage.getContent())
                .extracting(SessionAuditView::startedAt)
                .containsExactly(
                        firstStart.plusSeconds(4),
                        firstStart.plusSeconds(3),
                        firstStart.plusSeconds(2),
                        firstStart.plusSeconds(1),
                        firstStart);
        assertThatThrownBy(() -> asPatient(ANNA, () ->
                sessionAuditService.findSessions(PageRequest.of(0, 20))))
                .isInstanceOf(AccessDeniedException.class);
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
        savePractice(FOREIGN_PRACTICE, "Fremde Praxis", "10999");
        LocalDateTime originalStart = tomorrowAtTenThirty();
        PracticeAppointmentCommand original = practiceAppointmentCommand(
                "PAT-4711", AppointmentType.SKIN_CANCER_SCREENING, originalStart, 20);
        PracticeAppointmentCommand foreign = practiceAppointmentCommand(
                "FREMD-1", AppointmentType.CONSULTATION, originalStart.plusHours(1), 30);

        UUID appointmentId = asPractice(() -> workflow.createPracticeAppointment(original));
        runAs(FOREIGN_PRACTICE, "PRACTICE", () -> workflow.createPracticeAppointment(foreign));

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
        savePractice(FOREIGN_PRACTICE, "Fremde Praxis", "10999");
        PracticeAppointmentCommand original = practiceAppointmentCommand(
                "PAT-EIGEN", AppointmentType.CONSULTATION, tomorrowAtTenThirty(), 30);
        UUID appointmentId = asPractice(() -> workflow.createPracticeAppointment(original));
        PracticeAppointmentCommand changed = practiceAppointmentCommand(
                "PAT-FREMDZUGRIFF", AppointmentType.ACUTE,
                tomorrowAtTenThirty().plusHours(1), 15);
        ReleaseAppointmentCommand release = new ReleaseAppointmentCommand(
                Set.of(BillingType.STATUTORY), true, "Kassenleistung");

        assertThatThrownBy(() -> runAs(FOREIGN_PRACTICE, "PRACTICE", () -> {
            workflow.updatePracticeAppointment(appointmentId, changed);
            return null;
        })).isInstanceOf(PortalException.class);
        assertThatThrownBy(() -> runAs(FOREIGN_PRACTICE, "PRACTICE", () -> {
            workflow.cancelPracticeAppointment(appointmentId);
            return null;
        })).isInstanceOf(PortalException.class);
        assertThatThrownBy(() -> runAs(FOREIGN_PRACTICE, "PRACTICE",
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
    void practiceGetsDefaultSchedulingResourcesAndLegacyCommandsUseThem() {
        savePractice();

        PortalViews.PracticeResourcesView resources = asPractice(workflow::ownPracticeResources);

        assertThat(resources.locations())
                .singleElement()
                .satisfies(location -> {
                    assertThat(location.name()).isEqualTo("Hauptstandort");
                    assertThat(location.primaryLocation()).isTrue();
                    assertThat(location.active()).isTrue();
                    assertThat(location.street()).isEqualTo("Demoallee 17");
                });
        assertThat(resources.doctors())
                .singleElement()
                .satisfies(doctor -> {
                    assertThat(doctor.displayName()).isEqualTo("Praxis-Team");
                    assertThat(doctor.active()).isTrue();
                });
        assertThat(resources.rooms())
                .singleElement()
                .satisfies(room -> {
                    assertThat(room.name()).isEqualTo("Behandlungsraum 1");
                    assertThat(room.locationId()).isEqualTo(resources.locations().getFirst().id());
                    assertThat(room.locationName()).isEqualTo("Hauptstandort");
                    assertThat(room.active()).isTrue();
                });

        UUID appointmentId = asPractice(() -> workflow.createPracticeAppointment(
                practiceAppointmentCommand("PAT-DEFAULT", AppointmentType.CONSULTATION,
                        tomorrowAtTenThirty(), 30)));

        assertThat(asPractice(workflow::practiceAppointments))
                .singleElement()
                .satisfies(appointment -> {
                    assertThat(appointment.id()).isEqualTo(appointmentId);
                    assertThat(appointment.locationId()).isEqualTo(resources.locations().getFirst().id());
                    assertThat(appointment.locationName()).isEqualTo("Hauptstandort");
                    assertThat(appointment.doctorId()).isEqualTo(resources.doctors().getFirst().id());
                    assertThat(appointment.doctorName()).isEqualTo("Praxis-Team");
                    assertThat(appointment.roomId()).isEqualTo(resources.rooms().getFirst().id());
                    assertThat(appointment.roomName()).isEqualTo("Behandlungsraum 1");
                });
    }

    @Test
    void resourcesAreTenantScopedAndRoomMustBelongToSelectedLocation() {
        savePractice();
        savePractice(FOREIGN_PRACTICE, "Fremde Praxis", "10999");
        PortalViews.PracticeResourcesView own = asPractice(workflow::ownPracticeResources);
        PortalViews.PracticeResourcesView foreign = runAs(
                FOREIGN_PRACTICE, "PRACTICE", workflow::ownPracticeResources);

        assertThatThrownBy(() -> asPractice(() -> workflow.createPracticeAppointment(
                resourceAppointmentCommand(
                        "PAT-FREMDRESSOURCE", tomorrowAtTenThirty(),
                        foreign.locations().getFirst().id(),
                        foreign.doctors().getFirst().id(),
                        foreign.rooms().getFirst().id()))))
                .isInstanceOf(PortalException.class);
        assertThatThrownBy(() -> asPractice(() -> workflow.createPracticeRoom(
                new PracticeRoomCommand(foreign.locations().getFirst().id(), "Fremder Raum"))))
                .isInstanceOf(PortalException.class);

        UUID branchLocationId = asPractice(() -> workflow.createPracticeLocation(
                new PracticeLocationCommand(
                        "Zweigstelle", "Nebenweg 5", "10115", "Berlin")));
        UUID branchRoomId = asPractice(() -> workflow.createPracticeRoom(
                new PracticeRoomCommand(branchLocationId, "Raum Z1")));

        assertThatThrownBy(() -> asPractice(() -> workflow.createPracticeAppointment(
                resourceAppointmentCommand(
                        "PAT-FALSCHER-STANDORT", tomorrowAtTenThirty(),
                        own.locations().getFirst().id(),
                        own.doctors().getFirst().id(),
                        branchRoomId))))
                .isInstanceOf(PortalException.class)
                .hasMessageContaining("gehört nicht zum ausgewählten Standort");
        assertThat(asPractice(workflow::practiceAppointments)).isEmpty();
    }

    @Test
    void parallelAppointmentsNeedBothAnotherDoctorAndAnotherRoom() {
        savePractice();
        PortalViews.PracticeResourcesView defaults = asPractice(workflow::ownPracticeResources);
        UUID locationId = defaults.locations().getFirst().id();
        UUID firstDoctorId = defaults.doctors().getFirst().id();
        UUID firstRoomId = defaults.rooms().getFirst().id();
        UUID secondDoctorId = asPractice(() -> workflow.createPracticeDoctor(
                new PracticeDoctorCommand("Dr. Nora Parallel")));
        UUID secondRoomId = asPractice(() -> workflow.createPracticeRoom(
                new PracticeRoomCommand(locationId, "Behandlungsraum 2")));
        LocalDateTime startsAt = tomorrowAtTenThirty();

        asPractice(() -> workflow.createPracticeAppointment(resourceAppointmentCommand(
                "PAT-A", startsAt, locationId, firstDoctorId, firstRoomId)));
        asPractice(() -> workflow.createPracticeAppointment(resourceAppointmentCommand(
                "PAT-B", startsAt, locationId, secondDoctorId, secondRoomId)));

        assertThatThrownBy(() -> asPractice(() -> workflow.createPracticeAppointment(
                resourceAppointmentCommand(
                        "PAT-GLEICHER-ARZT", startsAt, locationId, firstDoctorId, secondRoomId))))
                .isInstanceOf(PortalException.class)
                .hasMessageContaining("Arzt oder Raum");
        assertThatThrownBy(() -> asPractice(() -> workflow.createPracticeAppointment(
                resourceAppointmentCommand(
                        "PAT-GLEICHER-RAUM", startsAt, locationId, secondDoctorId, firstRoomId))))
                .isInstanceOf(PortalException.class)
                .hasMessageContaining("Arzt oder Raum");

        assertThat(asPractice(workflow::practiceAppointments))
                .hasSize(2)
                .extracting(PortalViews.PracticeAppointmentView::patientReference)
                .containsExactlyInAnyOrder("PAT-A", "PAT-B");
    }

    @Test
    void recurringQuotasCopyResourcesAndCanRunInParallelOnSeparateResources() {
        savePractice();
        PortalViews.PracticeResourcesView defaults = asPractice(workflow::ownPracticeResources);
        UUID locationId = defaults.locations().getFirst().id();
        UUID secondDoctorId = asPractice(() -> workflow.createPracticeDoctor(
                new PracticeDoctorCommand("Dr. Regina Regel")));
        UUID secondRoomId = asPractice(() -> workflow.createPracticeRoom(
                new PracticeRoomCommand(locationId, "Regelraum 2")));
        LocalDate occurrence = nextWeekdayAtLeast(DayOfWeek.FRIDAY, 3);

        RecurringSlotQuotaReceipt first = asPractice(() -> workflow.createRecurringSlotQuota(
                recurringQuotaCommand(
                        UUID.randomUUID(), occurrence, LocalTime.of(8, 30),
                        locationId, defaults.doctors().getFirst().id(),
                        defaults.rooms().getFirst().id())));
        RecurringSlotQuotaReceipt second = asPractice(() -> workflow.createRecurringSlotQuota(
                recurringQuotaCommand(
                        UUID.randomUUID(), occurrence, LocalTime.of(8, 30),
                        locationId, secondDoctorId, secondRoomId)));

        assertThat(first.generatedSlots()).isOne();
        assertThat(first.skippedConflicts()).isZero();
        assertThat(second.generatedSlots()).isOne();
        assertThat(second.skippedConflicts()).isZero();
        assertThat(asPractice(workflow::recurringSlotQuotas))
                .hasSize(2)
                .allSatisfy(quota -> {
                    assertThat(quota.locationId()).isEqualTo(locationId);
                    assertThat(quota.locationName()).isEqualTo("Hauptstandort");
                    assertThat(quota.doctorId()).isNotNull();
                    assertThat(quota.doctorName()).isNotBlank();
                    assertThat(quota.roomId()).isNotNull();
                    assertThat(quota.roomName()).isNotBlank();
                });
        assertThat(asPractice(workflow::practiceSlots).stream()
                .filter(slot -> slot.startsAt().equals(occurrence.atTime(8, 30)))
                .toList())
                .hasSize(2)
                .extracting(PortalViews.PracticeSlotView::doctorName)
                .containsExactlyInAnyOrder("Praxis-Team", "Dr. Regina Regel");
    }

    @Test
    void patientAvailabilityUsesTheSelectedLocationAddressAndResourceNames() {
        savePractice();
        PatientProfile anna = savePatient(ANNA, "Anna Alt", "10115");
        UUID locationId = asPractice(() -> workflow.createPracticeLocation(
                new PracticeLocationCommand(
                        "Mitte-Ambulanz", "Invalidenstraße 42", "10115", "Berlin")));
        UUID doctorId = asPractice(() -> workflow.createPracticeDoctor(
                new PracticeDoctorCommand("Dr. Ada Standort")));
        UUID roomId = asPractice(() -> workflow.createPracticeRoom(
                new PracticeRoomCommand(locationId, "Sprechzimmer Mint")));
        LocalDateTime startsAt = tomorrowAtTenThirty();
        SearchRequest request = saveRequest(
                anna, startsAt, BillingType.STATUTORY, ServiceTier.AUTOMATIC_5,
                null, Instant.now(clock));
        asPractice(() -> workflow.createSlot(new SlotCommand(
                Specialty.DERMATOLOGY,
                AppointmentType.SKIN_CANCER_SCREENING,
                startsAt,
                20,
                Set.of(BillingType.STATUTORY),
                true,
                "Kassenleistung",
                locationId,
                doctorId,
                roomId)));

        assertThat(asPatient(ANNA, workflow::patientAvailabilities))
                .singleElement()
                .satisfies(availability -> {
                    assertThat(availability.requestId()).isEqualTo(request.getId());
                    assertThat(availability.practiceAddress())
                            .isEqualTo("Invalidenstraße 42, 10115 Berlin");
                    assertThat(availability.locationId()).isEqualTo(locationId);
                    assertThat(availability.locationName()).isEqualTo("Mitte-Ambulanz");
                    assertThat(availability.doctorName()).isEqualTo("Dr. Ada Standort");
                    assertThat(availability.roomName()).isEqualTo("Sprechzimmer Mint");
                });
    }

    @Test
    @Transactional
    void practiceCreatesWeeklyQuotaIdempotentlyAndSeesEveryGeneratedSlot() {
        savePractice();
        LocalDate firstDate = nextWeekdayAtLeast(DayOfWeek.WEDNESDAY, 3);
        UUID idempotencyKey = UUID.randomUUID();
        RecurringSlotQuotaCommand command = recurringQuotaCommand(
                idempotencyKey, LocalTime.of(9, 0), 20, 2,
                firstDate, firstDate.plusWeeks(2));

        RecurringSlotQuotaReceipt created = asPractice(
                () -> workflow.createRecurringSlotQuota(command));
        RecurringSlotQuotaReceipt repeated = asPractice(
                () -> workflow.createRecurringSlotQuota(command));

        assertThat(created.generatedSlots()).isEqualTo(6);
        assertThat(created.skippedConflicts()).isZero();
        assertThat(created.alreadyExisted()).isFalse();
        assertThat(repeated.quotaId()).isEqualTo(created.quotaId());
        assertThat(repeated.generatedSlots()).isEqualTo(6);
        assertThat(repeated.skippedConflicts()).isZero();
        assertThat(repeated.alreadyExisted()).isTrue();

        List<AppointmentSlot> generated = slots.findByRecurringQuota_Id(created.quotaId()).stream()
                .sorted(Comparator.comparing(AppointmentSlot::getStartAt))
                .toList();
        assertThat(generated)
                .extracting(AppointmentSlot::getStartAt)
                .containsExactly(
                        firstDate.atTime(9, 0), firstDate.atTime(9, 20),
                        firstDate.plusWeeks(1).atTime(9, 0), firstDate.plusWeeks(1).atTime(9, 20),
                        firstDate.plusWeeks(2).atTime(9, 0), firstDate.plusWeeks(2).atTime(9, 20));
        assertThat(generated).allSatisfy(slot -> {
            assertThat(slot.getStatus()).isEqualTo(SlotStatus.AVAILABLE);
            assertThat(slot.getDurationMinutes()).isEqualTo(20);
            assertThat(slot.getAcceptedBillingTypes())
                    .containsExactlyInAnyOrder(BillingType.STATUTORY, BillingType.PRIVATE);
            assertThat(slot.isAcceptsNewPatients()).isTrue();
            assertThat(slot.getTreatmentCostInformation()).contains("Versicherungsstatus");
            assertThat(calendarGateway.findBySlotId(slot.getId()).orElseThrow().status())
                    .isEqualTo(PracticeCalendarGateway.EntryStatus.PUBLISHED);
        });

        assertThat(asPractice(workflow::recurringSlotQuotas))
                .singleElement()
                .satisfies(quota -> {
                    assertThat(quota.id()).isEqualTo(created.quotaId());
                    assertThat(quota.weekday()).isEqualTo(DayOfWeek.WEDNESDAY);
                    assertThat(quota.firstStartTime()).isEqualTo(LocalTime.of(9, 0));
                    assertThat(quota.durationMinutes()).isEqualTo(20);
                    assertThat(quota.slotsPerOccurrence()).isEqualTo(2);
                    assertThat(quota.validFrom()).isEqualTo(firstDate);
                    assertThat(quota.validUntil()).isEqualTo(firstDate.plusWeeks(2));
                    assertThat(quota.generatedSlotCount()).isEqualTo(6);
                    assertThat(quota.skippedConflictCount()).isZero();
                    assertThat(quota.status()).isEqualTo(RecurringSlotQuotaStatus.ACTIVE);
                });
    }

    @Test
    @Transactional
    void quotaSkipsOverlappingFreeAndStockAppointmentsAndEnforcesTenantAndRoleBoundaries() {
        Practice practice = savePractice();
        savePractice(FOREIGN_PRACTICE, "Fremde Praxis", "10999");
        LocalDate occurrence = nextWeekdayAtLeast(DayOfWeek.WEDNESDAY, 3);
        saveSlot(practice, occurrence.atTime(10, 10), Set.of(BillingType.STATUTORY));
        asPractice(() -> workflow.createPracticeAppointment(practiceAppointmentCommand(
                "PAT-KOLLISION", AppointmentType.CONSULTATION,
                occurrence.atTime(10, 35), 20)));
        RecurringSlotQuotaCommand command = recurringQuotaCommand(
                UUID.randomUUID(), LocalTime.of(10, 0), 30, 3,
                occurrence, occurrence);

        RecurringSlotQuotaReceipt receipt = asPractice(
                () -> workflow.createRecurringSlotQuota(command));

        assertThat(receipt.generatedSlots()).isOne();
        assertThat(receipt.skippedConflicts()).isEqualTo(2);
        assertThat(slots.findByRecurringQuota_Id(receipt.quotaId()))
                .singleElement()
                .extracting(AppointmentSlot::getStartAt)
                .isEqualTo(occurrence.atTime(11, 0));
        assertThat(runAs(FOREIGN_PRACTICE, "PRACTICE", workflow::recurringSlotQuotas)).isEmpty();
        assertThatThrownBy(() -> runAs(FOREIGN_PRACTICE, "PRACTICE", () ->
                workflow.deactivateRecurringSlotQuota(receipt.quotaId())))
                .isInstanceOf(PortalException.class);
        assertThat(asPractice(workflow::recurringSlotQuotas))
                .singleElement()
                .extracting(PortalViews.RecurringSlotQuotaView::status)
                .isEqualTo(RecurringSlotQuotaStatus.ACTIVE);
        assertThatThrownBy(() -> asPatient(ANNA, () ->
                workflow.createRecurringSlotQuota(command)))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> asPatient(ANNA, workflow::recurringSlotQuotas))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> asPatient(ANNA, () ->
                workflow.deactivateRecurringSlotQuota(receipt.quotaId())))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @Transactional
    void endingQuotaCancelsOnlyFutureAvailableSlotsAndPreservesOfferedAndBookedSlots() {
        savePractice();
        LocalDate occurrence = nextWeekdayAtLeast(DayOfWeek.THURSDAY, 3);
        RecurringSlotQuotaReceipt receipt = asPractice(() -> workflow.createRecurringSlotQuota(
                recurringQuotaCommand(UUID.randomUUID(), LocalTime.of(14, 0), 20, 3,
                        occurrence, occurrence)));
        List<AppointmentSlot> generated = slots.findByRecurringQuota_Id(receipt.quotaId()).stream()
                .sorted(Comparator.comparing(AppointmentSlot::getStartAt))
                .toList();
        AppointmentSlot available = generated.get(0);
        AppointmentSlot offered = generated.get(1);
        AppointmentSlot booked = generated.get(2);
        offered.markOffered();
        booked.markOffered();
        booked.markBooked();
        slots.saveAllAndFlush(List.of(offered, booked));

        DeactivateRecurringSlotQuotaResult result = asPractice(
                () -> workflow.deactivateRecurringSlotQuota(receipt.quotaId()));

        assertThat(result.cancelledAvailableSlots()).isOne();
        assertThat(result.preservedOfferedOrBookedSlots()).isEqualTo(2);
        assertThat(result.alreadyCancelled()).isFalse();
        assertThat(slots.findById(available.getId()).orElseThrow().getStatus())
                .isEqualTo(SlotStatus.CANCELLED);
        assertThat(slots.findById(offered.getId()).orElseThrow().getStatus())
                .isEqualTo(SlotStatus.OFFERED);
        assertThat(slots.findById(booked.getId()).orElseThrow().getStatus())
                .isEqualTo(SlotStatus.BOOKED);
        assertThat(calendarGateway.findBySlotId(available.getId()).orElseThrow().status())
                .isEqualTo(PracticeCalendarGateway.EntryStatus.CANCELLED);
        assertThat(calendarGateway.findBySlotId(offered.getId()).orElseThrow().status())
                .isEqualTo(PracticeCalendarGateway.EntryStatus.PUBLISHED);
        assertThat(calendarGateway.findBySlotId(booked.getId()).orElseThrow().status())
                .isEqualTo(PracticeCalendarGateway.EntryStatus.PUBLISHED);
        assertThat(asPractice(workflow::recurringSlotQuotas))
                .singleElement()
                .extracting(PortalViews.RecurringSlotQuotaView::status)
                .isEqualTo(RecurringSlotQuotaStatus.CANCELLED);

        DeactivateRecurringSlotQuotaResult repeated = asPractice(
                () -> workflow.deactivateRecurringSlotQuota(receipt.quotaId()));
        assertThat(repeated.alreadyCancelled()).isTrue();
        assertThat(repeated.cancelledAvailableSlots()).isZero();
        assertThat(repeated.preservedOfferedOrBookedSlots()).isZero();
    }

    @Test
    @Transactional
    void declinedOfferFromEndedQuotaStaysCancelledAndCannotBecomeAvailableAgain() {
        savePractice();
        PatientProfile anna = savePatient(ANNA, "Anna Alt", "10115");
        LocalDate occurrence = nextWeekdayAtLeast(DayOfWeek.WEDNESDAY, 3);
        RecurringSlotQuotaReceipt receipt = asPractice(() -> workflow.createRecurringSlotQuota(
                recurringQuotaCommand(UUID.randomUUID(), LocalTime.of(10, 0), 20, 1,
                        occurrence, occurrence)));
        AppointmentSlot quotaSlot = slots.findByRecurringQuota_Id(receipt.quotaId()).getFirst();
        SearchRequest request = saveRequest(
                anna,
                quotaSlot.getStartAt(),
                BillingType.STATUTORY,
                ServiceTier.AUTOMATIC_5,
                null,
                Instant.now(clock).minusSeconds(120));
        UUID offerId = asPractice(() -> workflow.offerSlot(quotaSlot.getId(), request.getId()));

        DeactivateRecurringSlotQuotaResult ended = asPractice(
                () -> workflow.deactivateRecurringSlotQuota(receipt.quotaId()));

        assertThat(ended.cancelledAvailableSlots()).isZero();
        assertThat(ended.preservedOfferedOrBookedSlots()).isOne();
        assertThat(slots.findById(quotaSlot.getId()).orElseThrow().getStatus())
                .isEqualTo(SlotStatus.OFFERED);
        assertThat(calendarGateway.findBySlotId(quotaSlot.getId()).orElseThrow().status())
                .isEqualTo(PracticeCalendarGateway.EntryStatus.PUBLISHED);

        asPatient(ANNA, () -> {
            workflow.declineOffer(offerId);
            return null;
        });

        assertThat(offers.findById(offerId).orElseThrow().getStatus())
                .isEqualTo(OfferStatus.DECLINED);
        assertThat(slots.findById(quotaSlot.getId()).orElseThrow().getStatus())
                .isEqualTo(SlotStatus.CANCELLED);
        assertThat(searchRequests.findById(request.getId()).orElseThrow().getStatus())
                .isEqualTo(SearchRequestStatus.OPEN);
        assertThat(calendarGateway.findBySlotId(quotaSlot.getId()).orElseThrow().status())
                .isEqualTo(PracticeCalendarGateway.EntryStatus.CANCELLED);
        assertThat(asPatient(ANNA, workflow::patientAvailabilities)).isEmpty();
    }

    @Test
    @Transactional
    void conflictPreviewProtectsConfirmedOfferedBookedAndOtherRecurringAppointments() {
        Practice practice = savePractice();
        LocalDate occurrence = nextWeekdayAtLeast(DayOfWeek.TUESDAY, 3);
        UUID stockAppointmentId = asPractice(() -> workflow.createPracticeAppointment(
                practiceAppointmentCommand(
                        "PAT-BESTAETIGT", AppointmentType.SKIN_CANCER_SCREENING,
                        occurrence.atTime(9, 0), 20)));
        AppointmentSlot offered = saveSlot(
                practice, occurrence.atTime(9, 20), Set.of(BillingType.STATUTORY));
        offered.markOffered();
        AppointmentSlot booked = saveSlot(
                practice, occurrence.atTime(9, 40), Set.of(BillingType.STATUTORY));
        booked.markOffered();
        booked.markBooked();
        slots.saveAllAndFlush(List.of(offered, booked));
        RecurringSlotQuotaReceipt existingQuota = asPractice(() -> workflow.createRecurringSlotQuota(
                recurringQuotaCommand(
                        UUID.randomUUID(), LocalTime.of(10, 0), 20, 1,
                        occurrence, occurrence)));
        AppointmentSlot existingRecurring = slots.findByRecurringQuota_Id(existingQuota.quotaId()).getFirst();
        AppointmentSlot freeSingle = saveSlot(
                practice, occurrence.atTime(10, 20), Set.of(BillingType.STATUTORY));
        RecurringSlotQuotaCommand command = recurringQuotaCommand(
                UUID.randomUUID(), LocalTime.of(9, 0), 20, 5,
                occurrence, occurrence);

        RecurringSlotQuotaPreview preview = asPractice(() -> workflow.previewRecurringSlotQuota(command));

        assertThat(preview.candidateCount()).isEqualTo(5);
        assertConflict(preview, occurrence.atTime(9, 0),
                RecurringSlotConflictKind.CONFIRMED_PRACTICE_APPOINTMENT, false, stockAppointmentId);
        assertConflict(preview, occurrence.atTime(9, 20),
                RecurringSlotConflictKind.OFFERED_SLOT, false, offered.getId());
        assertConflict(preview, occurrence.atTime(9, 40),
                RecurringSlotConflictKind.BOOKED_SLOT, false, booked.getId());
        assertConflict(preview, occurrence.atTime(10, 0),
                RecurringSlotConflictKind.RECURRING_SLOT, false, existingRecurring.getId());
        assertConflict(preview, occurrence.atTime(10, 20),
                RecurringSlotConflictKind.FREE_SINGLE_SLOT, true, freeSingle.getId());

        List<RecurringSlotConflictDecision> manipulated = preview.conflicts().stream()
                .map(conflict -> conflict.replacementAllowed()
                        ? new RecurringSlotConflictDecision(
                                conflict.recurringStartsAt(),
                                RecurringSlotConflictResolution.SKIP_RECURRING,
                                Set.of())
                        : new RecurringSlotConflictDecision(
                                conflict.recurringStartsAt(),
                                RecurringSlotConflictResolution.CANCEL_SINGLE_SLOTS,
                                Set.of(conflict.existingConflicts().getFirst().id())))
                .toList();
        RecurringSlotQuotaReceipt created = asPractice(
                () -> workflow.createRecurringSlotQuota(command, manipulated));

        assertThat(created.generatedSlots()).isZero();
        assertThat(created.skippedConflicts()).isEqualTo(5);
        assertThat(slots.findByRecurringQuota_Id(created.quotaId())).isEmpty();
        assertThat(slots.findById(offered.getId()).orElseThrow().getStatus()).isEqualTo(SlotStatus.OFFERED);
        assertThat(slots.findById(booked.getId()).orElseThrow().getStatus()).isEqualTo(SlotStatus.BOOKED);
        assertThat(slots.findById(existingRecurring.getId()).orElseThrow().getStatus())
                .isEqualTo(SlotStatus.AVAILABLE);
        assertThat(slots.findById(freeSingle.getId()).orElseThrow().getStatus()).isEqualTo(SlotStatus.AVAILABLE);
        assertThat(asPractice(workflow::practiceAppointments))
                .filteredOn(appointment -> appointment.id().equals(stockAppointmentId))
                .singleElement()
                .extracting(PortalViews.PracticeAppointmentView::status)
                .isEqualTo(PracticeAppointmentStatus.SCHEDULED);
    }

    @Test
    @Transactional
    void editorCanSkipOrExplicitlyCancelAFreeSingleSlot() {
        Practice practice = savePractice();
        LocalDate occurrence = nextWeekdayAtLeast(DayOfWeek.WEDNESDAY, 3);
        AppointmentSlot skippedSingle = saveSlot(
                practice, occurrence.atTime(14, 0), Set.of(BillingType.STATUTORY));
        RecurringSlotQuotaCommand skipCommand = recurringQuotaCommand(
                UUID.randomUUID(), LocalTime.of(14, 0), 20, 1,
                occurrence, occurrence);
        RecurringSlotQuotaPreview skipPreview = asPractice(
                () -> workflow.previewRecurringSlotQuota(skipCommand));
        RecurringSlotConflictView skipConflict = conflictAt(skipPreview, occurrence.atTime(14, 0));

        RecurringSlotQuotaReceipt skipped = asPractice(() -> workflow.createRecurringSlotQuota(
                skipCommand,
                List.of(new RecurringSlotConflictDecision(
                        skipConflict.recurringStartsAt(),
                        RecurringSlotConflictResolution.SKIP_RECURRING,
                        Set.of()))));

        assertThat(skipped.generatedSlots()).isZero();
        assertThat(skipped.skippedConflicts()).isOne();
        assertThat(slots.findById(skippedSingle.getId()).orElseThrow().getStatus())
                .isEqualTo(SlotStatus.AVAILABLE);
        assertThat(calendarGateway.findBySlotId(skippedSingle.getId()).orElseThrow().status())
                .isEqualTo(PracticeCalendarGateway.EntryStatus.PUBLISHED);

        AppointmentSlot replacedSingle = saveSlot(
                practice, occurrence.atTime(15, 0), Set.of(BillingType.STATUTORY));
        RecurringSlotQuotaCommand replaceCommand = recurringQuotaCommand(
                UUID.randomUUID(), LocalTime.of(15, 0), 20, 1,
                occurrence, occurrence);
        RecurringSlotQuotaPreview replacePreview = asPractice(
                () -> workflow.previewRecurringSlotQuota(replaceCommand));
        RecurringSlotConflictView replaceConflict = conflictAt(
                replacePreview, occurrence.atTime(15, 0));

        RecurringSlotQuotaReceipt replaced = asPractice(() -> workflow.createRecurringSlotQuota(
                replaceCommand,
                List.of(new RecurringSlotConflictDecision(
                        replaceConflict.recurringStartsAt(),
                        RecurringSlotConflictResolution.CANCEL_SINGLE_SLOTS,
                        Set.of(replacedSingle.getId())))));

        assertThat(replaced.generatedSlots()).isOne();
        assertThat(replaced.skippedConflicts()).isZero();
        assertThat(slots.findById(replacedSingle.getId()).orElseThrow().getStatus())
                .isEqualTo(SlotStatus.CANCELLED);
        assertThat(calendarGateway.findBySlotId(replacedSingle.getId()).orElseThrow().status())
                .isEqualTo(PracticeCalendarGateway.EntryStatus.CANCELLED);
        assertThat(slots.findByRecurringQuota_Id(replaced.quotaId()))
                .singleElement()
                .satisfies(slot -> {
                    assertThat(slot.getStartAt()).isEqualTo(occurrence.atTime(15, 0));
                    assertThat(slot.getStatus()).isEqualTo(SlotStatus.AVAILABLE);
                    assertThat(calendarGateway.findBySlotId(slot.getId()).orElseThrow().status())
                            .isEqualTo(PracticeCalendarGateway.EntryStatus.PUBLISHED);
                });
    }

    @Test
    @Transactional
    void staleConflictResolutionNeverDeletesAnOfferedOrNewSingleSlot() {
        Practice practice = savePractice();
        LocalDate occurrence = nextWeekdayAtLeast(DayOfWeek.THURSDAY, 3);
        AppointmentSlot becameOffered = saveSlot(
                practice, occurrence.atTime(16, 0), Set.of(BillingType.STATUTORY));
        RecurringSlotQuotaCommand offeredCommand = recurringQuotaCommand(
                UUID.randomUUID(), LocalTime.of(16, 0), 20, 1,
                occurrence, occurrence);
        RecurringSlotConflictView offeredConflict = conflictAt(
                asPractice(() -> workflow.previewRecurringSlotQuota(offeredCommand)),
                occurrence.atTime(16, 0));
        becameOffered.markOffered();
        slots.saveAndFlush(becameOffered);

        RecurringSlotQuotaReceipt offeredResult = asPractice(() -> workflow.createRecurringSlotQuota(
                offeredCommand,
                List.of(new RecurringSlotConflictDecision(
                        offeredConflict.recurringStartsAt(),
                        RecurringSlotConflictResolution.CANCEL_SINGLE_SLOTS,
                        Set.of(becameOffered.getId())))));

        assertThat(offeredResult.generatedSlots()).isZero();
        assertThat(offeredResult.skippedConflicts()).isOne();
        assertThat(slots.findById(becameOffered.getId()).orElseThrow().getStatus())
                .isEqualTo(SlotStatus.OFFERED);

        RecurringSlotQuotaCommand newConflictCommand = recurringQuotaCommand(
                UUID.randomUUID(), LocalTime.of(17, 0), 20, 1,
                occurrence, occurrence);
        RecurringSlotQuotaPreview emptyPreview = asPractice(
                () -> workflow.previewRecurringSlotQuota(newConflictCommand));
        assertThat(emptyPreview.conflicts()).isEmpty();
        AppointmentSlot appearedAfterPreview = saveSlot(
                practice, occurrence.atTime(17, 0), Set.of(BillingType.STATUTORY));

        RecurringSlotQuotaReceipt newConflictResult = asPractice(() -> workflow.createRecurringSlotQuota(
                newConflictCommand, List.of()));

        assertThat(newConflictResult.generatedSlots()).isZero();
        assertThat(newConflictResult.skippedConflicts()).isOne();
        assertThat(slots.findById(appearedAfterPreview.getId()).orElseThrow().getStatus())
                .isEqualTo(SlotStatus.AVAILABLE);
    }

    @Test
    @Transactional
    void conflictDecisionsAreAppliedPerCandidateEvenForOneLongSingleSlot() {
        Practice practice = savePractice();
        LocalDate occurrence = nextWeekdayAtLeast(DayOfWeek.FRIDAY, 3);
        AppointmentSlot longSingle = saveSlot(
                practice, occurrence.atTime(18, 0), 60, Set.of(BillingType.STATUTORY));
        RecurringSlotQuotaCommand command = recurringQuotaCommand(
                UUID.randomUUID(), LocalTime.of(18, 0), 20, 3,
                occurrence, occurrence);
        RecurringSlotQuotaPreview preview = asPractice(
                () -> workflow.previewRecurringSlotQuota(command));

        assertThat(preview.conflicts()).hasSize(3).allSatisfy(conflict -> {
            assertThat(conflict.replacementAllowed()).isTrue();
            assertThat(conflict.existingConflicts())
                    .extracting(RecurringSlotConflictItemView::id)
                    .containsExactly(longSingle.getId());
        });
        List<RecurringSlotConflictDecision> decisions = List.of(
                new RecurringSlotConflictDecision(
                        occurrence.atTime(18, 0),
                        RecurringSlotConflictResolution.CANCEL_SINGLE_SLOTS,
                        Set.of(longSingle.getId())),
                new RecurringSlotConflictDecision(
                        occurrence.atTime(18, 20),
                        RecurringSlotConflictResolution.SKIP_RECURRING,
                        Set.of()),
                new RecurringSlotConflictDecision(
                        occurrence.atTime(18, 40),
                        RecurringSlotConflictResolution.CANCEL_SINGLE_SLOTS,
                        Set.of(longSingle.getId())));

        RecurringSlotQuotaReceipt receipt = asPractice(
                () -> workflow.createRecurringSlotQuota(command, decisions));

        assertThat(receipt.generatedSlots()).isEqualTo(2);
        assertThat(receipt.skippedConflicts()).isOne();
        assertThat(slots.findById(longSingle.getId()).orElseThrow().getStatus())
                .isEqualTo(SlotStatus.CANCELLED);
        assertThat(slots.findByRecurringQuota_Id(receipt.quotaId()))
                .extracting(AppointmentSlot::getStartAt)
                .containsExactlyInAnyOrder(
                        occurrence.atTime(18, 0),
                        occurrence.atTime(18, 40));
    }

    @Test
    void patientCannotPreviewOrResolvePracticeConflicts() {
        savePractice();
        LocalDate occurrence = nextWeekdayAtLeast(DayOfWeek.MONDAY, 3);
        RecurringSlotQuotaCommand command = recurringQuotaCommand(
                UUID.randomUUID(), LocalTime.of(9, 0), 20, 1,
                occurrence, occurrence);

        assertThatThrownBy(() -> asPatient(
                ANNA, () -> workflow.previewRecurringSlotQuota(command)))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> asPatient(
                ANNA, () -> workflow.createRecurringSlotQuota(command, List.of())))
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
                ARABIC_PRACTICE, "Arabischsprachige Hautarztpraxis", "10115",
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
        assertThat(runAs(ARABIC_PRACTICE, "PRACTICE",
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
    void dateRangeMatchesInclusiveDatesAndOnlySelectedWeekdays() {
        LocalDate firstMonday = nextWeekdayAtLeast(DayOfWeek.MONDAY, 14);
        LocalDate lastMonday = firstMonday.plusWeeks(1);
        DateRangeAvailability range = new DateRangeAvailability(
                firstMonday,
                lastMonday,
                Set.of(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY),
                LocalTime.of(9, 0),
                LocalTime.of(12, 0));
        savePatient(ANNA, "Anna Alt", "10115");
        Practice practice = savePractice();

        UUID requestId = asPatient(ANNA, () -> workflow.createSearchRequest(rangeSearchCommand(range)));

        AppointmentSlot beforeRange = saveSlot(
                practice, firstMonday.minusWeeks(1).atTime(10, 0), Set.of(BillingType.STATUTORY));
        AppointmentSlot firstBoundary = saveSlot(
                practice, firstMonday.atTime(9, 0), Set.of(BillingType.STATUTORY));
        AppointmentSlot selectedWednesday = saveSlot(
                practice, firstMonday.plusDays(2).atTime(10, 30), Set.of(BillingType.STATUTORY));
        AppointmentSlot unselectedTuesday = saveSlot(
                practice, firstMonday.plusDays(1).atTime(10, 0), Set.of(BillingType.STATUTORY));
        AppointmentSlot lastBoundary = saveSlot(
                practice, lastMonday.atTime(11, 40), Set.of(BillingType.STATUTORY));
        AppointmentSlot afterRange = saveSlot(
                practice, lastMonday.plusDays(2).atTime(10, 0), Set.of(BillingType.STATUTORY));

        assertThat(asPatient(ANNA, workflow::patientAvailabilities))
                .extracting(PortalViews.PatientAvailabilityView::slotId)
                .containsExactly(firstBoundary.getId(), selectedWednesday.getId(), lastBoundary.getId())
                .doesNotContain(beforeRange.getId(), unselectedTuesday.getId(), afterRange.getId());
        assertThat(asPractice(() -> workflow.matchingRequests(firstBoundary.getId())))
                .extracting(PortalViews.PracticeMatchView::requestId)
                .containsExactly(requestId);
        assertThat(asPractice(() -> workflow.matchingRequests(unselectedTuesday.getId())))
                .isEmpty();

        assertThat(asPatient(ANNA, workflow::patientRequests))
                .singleElement()
                .satisfies(request -> {
                    assertThat(request.id()).isEqualTo(requestId);
                    assertThat(request.availabilityMode()).isEqualTo(AvailabilityMode.DATE_RANGE);
                    assertThat(request.windows()).isEmpty();
                    assertThat(request.dateRangeAvailability()).isEqualTo(range);
                });
    }

    @Test
    void dateRangeRequiresWholeAppointmentInsideDailyTimeWindow() {
        LocalDate selectedDate = nextWeekdayAtLeast(DayOfWeek.MONDAY, 7);
        DateRangeAvailability range = new DateRangeAvailability(
                selectedDate,
                selectedDate,
                Set.of(DayOfWeek.MONDAY),
                LocalTime.of(9, 0),
                LocalTime.of(12, 0));
        savePatient(ANNA, "Anna Alt", "10115");
        Practice practice = savePractice();
        asPatient(ANNA, () -> workflow.createSearchRequest(rangeSearchCommand(range)));

        AppointmentSlot tooEarly = saveSlot(
                practice, selectedDate.atTime(8, 59), Set.of(BillingType.STATUTORY));
        AppointmentSlot startsAtBoundary = saveSlot(
                practice, selectedDate.atTime(9, 0), Set.of(BillingType.STATUTORY));
        AppointmentSlot endsAtBoundary = saveSlot(
                practice, selectedDate.atTime(11, 40), Set.of(BillingType.STATUTORY));
        AppointmentSlot endsTooLate = saveSlot(
                practice, selectedDate.atTime(11, 41), Set.of(BillingType.STATUTORY));

        assertThat(asPatient(ANNA, workflow::patientAvailabilities))
                .extracting(PortalViews.PatientAvailabilityView::slotId)
                .containsExactly(startsAtBoundary.getId(), endsAtBoundary.getId())
                .doesNotContain(tooEarly.getId(), endsTooLate.getId());
    }

    @Test
    void specificDateModeStillUsesOnlyItsExplicitWindows() {
        LocalDate selectedDate = nextWeekdayAtLeast(DayOfWeek.MONDAY, 7);
        AvailabilityWindow window = new AvailabilityWindow(
                selectedDate.atTime(9, 0), selectedDate.atTime(12, 0));
        savePatient(ANNA, "Anna Alt", "10115");
        Practice practice = savePractice();
        SearchRequestCommand command = new SearchRequestCommand(
                Specialty.DERMATOLOGY,
                AppointmentType.SKIN_CANCER_SCREENING,
                "Berlin",
                "10115",
                15,
                List.of(window),
                true,
                true,
                null,
                BillingType.STATUTORY,
                ServiceTier.AUTOMATIC_5,
                null);

        asPatient(ANNA, () -> workflow.createSearchRequest(command));

        AppointmentSlot startsAtBoundary = saveSlot(
                practice, selectedDate.atTime(9, 0), Set.of(BillingType.STATUTORY));
        AppointmentSlot endsAtBoundary = saveSlot(
                practice, selectedDate.atTime(11, 40), Set.of(BillingType.STATUTORY));
        AppointmentSlot endsTooLate = saveSlot(
                practice, selectedDate.atTime(11, 41), Set.of(BillingType.STATUTORY));
        AppointmentSlot anotherDate = saveSlot(
                practice, selectedDate.plusDays(1).atTime(10, 0), Set.of(BillingType.STATUTORY));

        assertThat(asPatient(ANNA, workflow::patientAvailabilities))
                .extracting(PortalViews.PatientAvailabilityView::slotId)
                .containsExactly(startsAtBoundary.getId(), endsAtBoundary.getId())
                .doesNotContain(endsTooLate.getId(), anotherDate.getId());
        assertThat(asPatient(ANNA, workflow::patientRequests))
                .singleElement()
                .satisfies(request -> {
                    assertThat(request.availabilityMode()).isEqualTo(AvailabilityMode.SPECIFIC_DATES);
                    assertThat(request.windows()).containsExactly(window);
                    assertThat(request.dateRangeAvailability()).isNull();
                });
    }

    @Test
    void dateRangeRuleRejectsInvalidSelections() {
        LocalDate monday = nextWeekdayAtLeast(DayOfWeek.MONDAY, 7);

        assertThatThrownBy(() -> new DateRangeAvailability(
                monday, monday.minusDays(1), Set.of(DayOfWeek.MONDAY),
                LocalTime.of(9, 0), LocalTime.of(12, 0)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new DateRangeAvailability(
                monday, monday.plusDays(90), Set.of(DayOfWeek.MONDAY),
                LocalTime.of(9, 0), LocalTime.of(12, 0)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new DateRangeAvailability(
                monday, monday.plusDays(1), Set.of(),
                LocalTime.of(9, 0), LocalTime.of(12, 0)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new DateRangeAvailability(
                monday, monday, Set.of(DayOfWeek.TUESDAY),
                LocalTime.of(9, 0), LocalTime.of(12, 0)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new DateRangeAvailability(
                monday, monday, Set.of(DayOfWeek.MONDAY),
                LocalTime.of(12, 0), LocalTime.of(12, 0)))
                .isInstanceOf(IllegalArgumentException.class);

        DateRangeAvailability maximumRange = new DateRangeAvailability(
                monday, monday.plusDays(89), Set.of(DayOfWeek.MONDAY),
                LocalTime.of(9, 0), LocalTime.of(12, 0));
        assertThat(maximumRange.dateTo()).isEqualTo(monday.plusDays(89));
    }

    @Test
    void searchCreationRejectsPastExactWindowsAndPastDateRanges() {
        savePatient(ANNA, "Anna Alt", "10115");
        LocalDateTime now = LocalDateTime.now(clock);
        SearchRequestCommand exactCommand = new SearchRequestCommand(
                Specialty.DERMATOLOGY,
                AppointmentType.SKIN_CANCER_SCREENING,
                "Berlin",
                "10115",
                15,
                List.of(new AvailabilityWindow(now.minusHours(2), now.minusHours(1))),
                true,
                true,
                null,
                BillingType.STATUTORY,
                ServiceTier.AUTOMATIC_5,
                null);
        LocalDate yesterday = LocalDate.now(clock).minusDays(1);
        DateRangeAvailability pastRange = new DateRangeAvailability(
                yesterday,
                yesterday,
                Set.of(yesterday.getDayOfWeek()),
                LocalTime.of(9, 0),
                LocalTime.of(12, 0));

        assertThatThrownBy(() -> asPatient(ANNA, () -> workflow.createSearchRequest(exactCommand)))
                .isInstanceOf(PortalException.class);
        assertThatThrownBy(() -> asPatient(ANNA,
                () -> workflow.createSearchRequest(rangeSearchCommand(pastRange))))
                .isInstanceOf(PortalException.class);
        assertThat(searchRequests.count()).isZero();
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

        long practicesAfterFirstRun = practices.count();
        long slotsAfterFirstRun = slots.count();
        Set<UUID> practiceIdsAfterFirstRun = practices.findAll().stream()
                .map(Practice::getId)
                .collect(java.util.stream.Collectors.toSet());
        Set<UUID> slotIdsAfterFirstRun = slots.findAll().stream()
                .map(AppointmentSlot::getId)
                .collect(java.util.stream.Collectors.toSet());

        initializer.run(new DefaultApplicationArguments());

        assertThat(practicesAfterFirstRun).isEqualTo(15);
        assertThat(slotsAfterFirstRun).isEqualTo(348);
        assertThat(practices.count()).isEqualTo(practicesAfterFirstRun);
        assertThat(slots.count()).isEqualTo(slotsAfterFirstRun);
        assertThat(practices.findAll().stream()
                .map(Practice::getId)
                .collect(java.util.stream.Collectors.toSet()))
                .isEqualTo(practiceIdsAfterFirstRun);
        assertThat(slots.findAll().stream()
                .map(AppointmentSlot::getId)
                .collect(java.util.stream.Collectors.toSet()))
                .isEqualTo(slotIdsAfterFirstRun);
        assertThat(patientProfiles.count()).isEqualTo(3);
        assertThat(searchRequests.count()).isEqualTo(3);

        List<AppointmentSlot> demoSlots = slots.findAll();
        LocalDate tomorrow = LocalDate.now(clock).plusDays(1);
        LocalDate lastDemoDay = LocalDate.now(clock).plusDays(90);
        assertThat(demoSlots)
                .allSatisfy(slot -> assertThat(slot.getStartAt().toLocalDate())
                        .isBetween(tomorrow, lastDemoDay));
        assertThat(demoSlots)
                .extracting(slot -> slot.getStartAt().toLocalDate())
                .contains(tomorrow, lastDemoDay);
        assertThat(demoSlots)
                .extracting(AppointmentSlot::getSpecialty)
                .contains(Specialty.values());
        assertThat(demoSlots)
                .extracting(slot -> slot.getStartAt().getDayOfWeek())
                .contains(DayOfWeek.values());
        assertThat(demoSlots)
                .extracting(AppointmentSlot::getExternalCalendarReference)
                .doesNotHaveDuplicates();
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
    void staffDemandCockpitGroupsOnlyOpenRequestsAndCountsDistinctPatients() {
        LocalDateTime startsAt = tomorrowAtTenThirty();
        PatientProfile anna = savePatient(ANNA, "Anna Alt", "10115");
        PatientProfile ben = savePatient(BEN, "Ben Beispiel", "10115");
        PatientProfile clara = savePatient("patient.clara", "Clara Beispiel", "10999");
        PatientProfile excluded = savePatient("patient.excluded", "Erik Ausgeschlossen", "10115");
        Instant now = Instant.ofEpochSecond(Instant.now(clock).getEpochSecond());
        Instant oldest = now.minusSeconds(3_600);

        saveDemandRequest(
                anna, Specialty.DERMATOLOGY, AppointmentType.SKIN_CANCER_SCREENING,
                "Berlin-Mitte", "10115", startsAt, true,
                BillingType.STATUTORY, ServiceTier.AUTOMATIC_5, oldest);
        saveDemandRequest(
                anna, Specialty.DERMATOLOGY, AppointmentType.SKIN_CANCER_SCREENING,
                "Neuere Ortsbezeichnung", "10115", startsAt.plusMinutes(15), false,
                BillingType.STATUTORY, ServiceTier.AUTOMATIC_5, now.minusSeconds(2_400));
        saveDemandRequest(
                ben, Specialty.DERMATOLOGY, AppointmentType.SKIN_CANCER_SCREENING,
                "Berlin-Mitte", "10115", startsAt.plusMinutes(30), false,
                BillingType.STATUTORY, ServiceTier.PERSONAL_25, now.minusSeconds(1_800));
        saveDemandRequest(
                clara, Specialty.ORTHOPEDICS, AppointmentType.CONSULTATION,
                "Berlin-Kreuzberg", "10999", startsAt, true,
                BillingType.PRIVATE, ServiceTier.AUTOMATIC_5, now.minusSeconds(1_200));

        SearchRequest offered = saveDemandRequest(
                excluded, Specialty.DERMATOLOGY, AppointmentType.SKIN_CANCER_SCREENING,
                "Berlin-Mitte", "10115", startsAt, true,
                BillingType.STATUTORY, ServiceTier.AUTOMATIC_5, now.minusSeconds(900));
        offered.markOffered();
        searchRequests.saveAndFlush(offered);
        SearchRequest closed = saveDemandRequest(
                excluded, Specialty.ORTHOPEDICS, AppointmentType.CONSULTATION,
                "Berlin-Kreuzberg", "10999", startsAt, true,
                BillingType.PRIVATE, ServiceTier.AUTOMATIC_5, now.minusSeconds(600));
        closed.close();
        searchRequests.saveAndFlush(closed);

        List<PortalViews.StaffDemandView> demand = runAs(
                "portal.mia", "STAFF", workflow::staffDemandCockpit);

        assertThat(demand).hasSize(2);
        assertThat(demand.get(0)).satisfies(group -> {
            assertThat(group.specialty()).isEqualTo(Specialty.DERMATOLOGY);
            assertThat(group.appointmentType()).isEqualTo(AppointmentType.SKIN_CANCER_SCREENING);
            assertThat(group.postalCode()).isEqualTo("10115");
            assertThat(group.location()).isEqualTo("Berlin-Mitte");
            assertThat(group.patientCount()).isEqualTo(2);
            assertThat(group.shortNoticePatientCount()).isEqualTo(1);
            assertThat(group.oldestRequestAt())
                    .isEqualTo(LocalDateTime.ofInstant(oldest, AppConfig.BUSINESS_TIME_ZONE));
        });
        assertThat(demand.get(1)).satisfies(group -> {
            assertThat(group.specialty()).isEqualTo(Specialty.ORTHOPEDICS);
            assertThat(group.appointmentType()).isEqualTo(AppointmentType.CONSULTATION);
            assertThat(group.postalCode()).isEqualTo("10999");
            assertThat(group.location()).isEqualTo("Berlin-Kreuzberg");
            assertThat(group.patientCount()).isEqualTo(1);
            assertThat(group.shortNoticePatientCount()).isEqualTo(1);
        });
    }

    @Test
    void demandSummariesEnforceRolesAndExposeOnlyAggregateFields() {
        assertThatThrownBy(() -> asPatient(ANNA, workflow::staffDemandCockpit))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> asPractice(workflow::staffDemandCockpit))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> asPatient(ANNA, workflow::ownPracticeDemand))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> runAs("portal.mia", "STAFF", workflow::ownPracticeDemand))
                .isInstanceOf(AccessDeniedException.class);

        assertThat(Arrays.stream(PortalViews.StaffDemandView.class.getRecordComponents())
                .map(RecordComponent::getName))
                .containsExactly(
                        "specialty", "appointmentType", "postalCode", "location",
                        "patientCount", "shortNoticePatientCount", "oldestRequestAt");
        assertThat(Arrays.stream(PortalViews.PracticeDemandView.class.getRecordComponents())
                .map(RecordComponent::getName))
                .containsExactly("availableSlotCount", "matchingPatientCount");
        assertThat(Arrays.stream(PortalViews.StaffDemandView.class.getRecordComponents())
                .map(RecordComponent::getType))
                .doesNotContain(PatientProfile.class, SearchRequest.class, ServiceTier.class, UUID.class);
        assertThat(Arrays.stream(PortalViews.PracticeDemandView.class.getRecordComponents())
                .map(RecordComponent::getType))
                .doesNotContain(PatientProfile.class, SearchRequest.class, ServiceTier.class, UUID.class);
    }

    @Test
    void ownPracticeDemandCountsAvailableSlotsAndDistinctMatchingPatients() {
        Practice practice = savePractice();
        Practice otherPractice = savePractice(FOREIGN_PRACTICE, "Fremde Praxis", "10999");
        LocalDateTime startsAt = LocalDate.now(clock).plusDays(3).atTime(10, 30);

        saveDemandSlot(
                practice, startsAt, Specialty.DERMATOLOGY,
                AppointmentType.SKIN_CANCER_SCREENING, Set.of(BillingType.STATUTORY));
        saveDemandSlot(
                practice, startsAt.plusMinutes(30), Specialty.DERMATOLOGY,
                AppointmentType.SKIN_CANCER_SCREENING, Set.of(BillingType.STATUTORY));
        AppointmentSlot offeredConsultation = saveDemandSlot(
                practice, startsAt.plusHours(1), Specialty.DERMATOLOGY,
                AppointmentType.CONSULTATION, Set.of(BillingType.STATUTORY));
        offeredConsultation.markOffered();
        slots.saveAndFlush(offeredConsultation);
        saveDemandSlot(
                otherPractice, startsAt, Specialty.DERMATOLOGY,
                AppointmentType.SKIN_CANCER_SCREENING, Set.of(BillingType.STATUTORY));

        PatientProfile anna = savePatient(ANNA, "Anna Alt", "10115");
        PatientProfile ben = savePatient(BEN, "Ben Beispiel", "10119");
        PatientProfile clara = savePatient("patient.clara", "Clara Beispiel", "10115");
        Instant now = Instant.now(clock);

        saveDemandRequest(
                anna, Specialty.DERMATOLOGY, AppointmentType.SKIN_CANCER_SCREENING,
                "Berlin", "10115", startsAt, true,
                BillingType.STATUTORY, ServiceTier.AUTOMATIC_5, now.minusSeconds(1_800));
        saveDemandRequest(
                anna, Specialty.DERMATOLOGY, AppointmentType.SKIN_CANCER_SCREENING,
                "Berlin", "10115", startsAt.plusMinutes(15), false,
                BillingType.STATUTORY, ServiceTier.PERSONAL_25, now.minusSeconds(1_200));
        saveDemandRequest(
                ben, Specialty.DERMATOLOGY, AppointmentType.SKIN_CANCER_SCREENING,
                "Berlin", "10119", startsAt.plusMinutes(15), true,
                BillingType.STATUTORY, ServiceTier.AUTOMATIC_5, now.minusSeconds(900));
        saveDemandRequest(
                clara, Specialty.DERMATOLOGY, AppointmentType.CONSULTATION,
                "Berlin", "10115", startsAt.plusHours(1), true,
                BillingType.STATUTORY, ServiceTier.AUTOMATIC_5, now.minusSeconds(600));

        PortalViews.PracticeDemandView demand = asPractice(workflow::ownPracticeDemand);

        assertThat(demand.availableSlotCount()).isEqualTo(2);
        assertThat(demand.matchingPatientCount()).isEqualTo(2);
    }

    @Test
    void csvPreviewDoesNotPublishAndReleaseRechecksNewSchedulingConflicts() {
        savePractice();
        PortalViews.PracticeResourcesView resources = asPractice(workflow::ownPracticeResources);
        UUID locationId = resources.locations().getFirst().id();
        UUID doctorId = resources.doctors().getFirst().id();
        UUID roomId = resources.rooms().getFirst().id();
        LocalDateTime start = tomorrowAtTenThirty();
        asPractice(() -> workflow.createPracticeAppointment(
                resourceAppointmentCommand("CSV-STOCK", start.plusHours(1), locationId, doctorId, roomId)));

        List<SlotCsvImport.InputRow> rows = parseSlotCsv(resources,
                csvRow(start, "20"), csvRow(start, "20"), csvRow(start.plusMinutes(5), "20"),
                csvRow(start.plusMinutes(30), "ungültig"), csvRow(start.plusHours(1), "20"),
                csvRow(start.plusHours(2), "20"));
        List<SlotCsvImport.RowResult> preview = asPractice(() -> workflow.previewSlotCsv(rows));
        assertThat(preview).extracting(SlotCsvImport.RowResult::status).containsExactly(
                SlotCsvImport.Status.READY, SlotCsvImport.Status.DUPLICATE, SlotCsvImport.Status.CONFLICT,
                SlotCsvImport.Status.INVALID, SlotCsvImport.Status.CONFLICT, SlotCsvImport.Status.READY);
        assertThat(preview.get(3).issue()).isEqualTo(SlotCsvImport.Issue.INVALID_DURATION);
        assertThat(slots.count()).isZero();

        asPractice(() -> workflow.createSlot(new SlotCommand(
                Specialty.DERMATOLOGY, AppointmentType.SKIN_CANCER_SCREENING, start.plusHours(2).plusMinutes(5),
                20, Set.of(BillingType.STATUTORY), true, "", locationId, doctorId, roomId)));
        List<SlotCsvImport.InputRow> confirmed = preview.stream()
                .filter(row -> row.status() == SlotCsvImport.Status.READY)
                .map(SlotCsvImport.RowResult::input).toList();
        assertThat(asPractice(() -> workflow.releaseSlotCsv(confirmed)))
                .extracting(SlotCsvImport.RowResult::status)
                .containsExactly(SlotCsvImport.Status.RELEASED, SlotCsvImport.Status.CONFLICT);
        assertThat(slots.count()).isEqualTo(2);
        UUID importedSlotId = asPractice(workflow::practiceSlots).stream()
                .filter(slot -> slot.startsAt().equals(start)).findFirst().orElseThrow().id();
        assertThat(calendarGateway.findBySlotId(importedSlotId)).isPresent();
        assertThat(asPractice(() -> workflow.previewSlotCsv(rows)).getFirst().status())
                .isEqualTo(SlotCsvImport.Status.DUPLICATE);

        AppointmentSlot importedSlot = slots.findById(importedSlotId).orElseThrow();
        importedSlot.cancel();
        slots.saveAndFlush(importedSlot);
        assertThat(asPractice(() -> workflow.releaseSlotCsv(List.of(rows.getFirst()))))
                .extracting(SlotCsvImport.RowResult::status).containsExactly(SlotCsvImport.Status.DUPLICATE);
        assertThat(slots.count()).isEqualTo(2);
    }

    @Test
    void csvReleaseProtectsPracticeOwnershipAndDeduplicatesAcrossConcurrentConfirms() throws Exception {
        savePractice();
        savePractice(FOREIGN_PRACTICE, "Andere Praxis", "10999");
        PortalViews.PracticeResourcesView resources = asPractice(workflow::ownPracticeResources);
        List<SlotCsvImport.InputRow> rows = parseSlotCsv(resources, csvRow(tomorrowAtTenThirty(), "20"));
        assertThatThrownBy(() -> asPatient(ANNA, () -> workflow.releaseSlotCsv(rows)))
                .isInstanceOf(AccessDeniedException.class);
        assertThat(runAs(FOREIGN_PRACTICE, "PRACTICE", () -> workflow.previewSlotCsv(rows)).getFirst().issue())
                .isEqualTo(SlotCsvImport.Issue.INVALID_RESOURCES);
        assertThat(runAs(FOREIGN_PRACTICE, "PRACTICE", () -> workflow.releaseSlotCsv(rows)))
                .extracting(SlotCsvImport.RowResult::status).containsExactly(SlotCsvImport.Status.INVALID);
        assertThat(slots.count()).isZero();

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
            Future<SlotCsvImport.Status> first = executor.submit(() -> releaseCsvWhenReady(rows, ready, start));
            Future<SlotCsvImport.Status> second = executor.submit(() -> releaseCsvWhenReady(rows, ready, start));
            try {
                assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            } finally {
                start.countDown();
            }
            assertThat(List.of(first.get(15, TimeUnit.SECONDS), second.get(15, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder(SlotCsvImport.Status.RELEASED, SlotCsvImport.Status.DUPLICATE);
        }
        assertThat(slots.count()).isOne();
        assertThat(runAs(FOREIGN_PRACTICE, "PRACTICE", workflow::practiceSlots)).isEmpty();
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
        savePractice(FOREIGN_PRACTICE, "Fremde Praxis", "10999");

        assertThatThrownBy(() -> runAs(FOREIGN_PRACTICE, "PRACTICE",
                () -> workflow.offerSlot(scenario.slot().getId(), scenario.benRequest().getId())))
                .isInstanceOf(PortalException.class)
                .hasMessageContaining("anderen Praxis");
        assertThat(slots.findById(scenario.slot().getId()).orElseThrow().getStatus())
                .isEqualTo(SlotStatus.AVAILABLE);
        assertThat(offers.count()).isZero();

        UUID offerId = asPractice(
                () -> workflow.offerSlot(scenario.slot().getId(), scenario.benRequest().getId()));
        PortalViews.BookingReceipt receipt = asPatient(BEN, () -> workflow.acceptOffer(offerId));

        assertThatThrownBy(() -> runAs(FOREIGN_PRACTICE, "PRACTICE", () -> {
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

    private SearchRequestCommand rangeSearchCommand(DateRangeAvailability range) {
        return new SearchRequestCommand(
                Specialty.DERMATOLOGY,
                AppointmentType.SKIN_CANCER_SCREENING,
                "Berlin",
                "10115",
                15,
                range,
                true,
                true,
                null,
                BillingType.STATUTORY,
                ServiceTier.AUTOMATIC_5,
                null);
    }

    private LocalDate nextWeekdayAtLeast(DayOfWeek dayOfWeek, int minimumDaysFromToday) {
        LocalDate date = LocalDate.now(clock).plusDays(minimumDaysFromToday);
        while (date.getDayOfWeek() != dayOfWeek) {
            date = date.plusDays(1);
        }
        return date;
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

    private PracticeAppointmentCommand resourceAppointmentCommand(
            String patientReference,
            LocalDateTime startsAt,
            UUID locationId,
            UUID doctorId,
            UUID roomId) {
        return new PracticeAppointmentCommand(
                patientReference,
                Specialty.DERMATOLOGY,
                AppointmentType.CONSULTATION,
                startsAt,
                30,
                locationId,
                doctorId,
                roomId);
    }

    private RecurringSlotQuotaCommand recurringQuotaCommand(
            UUID idempotencyKey,
            LocalTime firstStartTime,
            int durationMinutes,
            int slotsPerOccurrence,
            LocalDate validFrom,
            LocalDate validUntil) {
        return new RecurringSlotQuotaCommand(
                idempotencyKey,
                Specialty.DERMATOLOGY,
                AppointmentType.SKIN_CANCER_SCREENING,
                validFrom.getDayOfWeek(),
                firstStartTime,
                durationMinutes,
                slotsPerOccurrence,
                validFrom,
                validUntil,
                Set.of(BillingType.STATUTORY, BillingType.PRIVATE),
                true,
                "");
    }

    private RecurringSlotQuotaCommand recurringQuotaCommand(
            UUID idempotencyKey,
            LocalDate occurrence,
            LocalTime firstStartTime,
            UUID locationId,
            UUID doctorId,
            UUID roomId) {
        return new RecurringSlotQuotaCommand(
                idempotencyKey,
                Specialty.DERMATOLOGY,
                AppointmentType.SKIN_CANCER_SCREENING,
                occurrence.getDayOfWeek(),
                firstStartTime,
                20,
                1,
                occurrence,
                occurrence,
                Set.of(BillingType.STATUTORY),
                true,
                "Kassenleistung",
                locationId,
                doctorId,
                roomId);
    }

    private RecurringSlotConflictView conflictAt(
            RecurringSlotQuotaPreview preview,
            LocalDateTime recurringStartsAt) {
        return preview.conflicts().stream()
                .filter(conflict -> conflict.recurringStartsAt().equals(recurringStartsAt))
                .findFirst()
                .orElseThrow();
    }

    private void assertConflict(
            RecurringSlotQuotaPreview preview,
            LocalDateTime recurringStartsAt,
            RecurringSlotConflictKind expectedKind,
            boolean replacementAllowed,
            UUID expectedExistingId) {
        RecurringSlotConflictView conflict = conflictAt(preview, recurringStartsAt);
        assertThat(conflict.replacementAllowed()).isEqualTo(replacementAllowed);
        assertThat(conflict.existingConflicts())
                .singleElement()
                .satisfies(item -> {
                    assertThat(item.id()).isEqualTo(expectedExistingId);
                    assertThat(item.kind()).isEqualTo(expectedKind);
                    assertThat(item.deletable()).isEqualTo(replacementAllowed);
                });
    }

    private PortalViews.BookingReceipt acceptWhenReleased(
            UUID offerId, CountDownLatch ready, CountDownLatch start) throws InterruptedException {
        ready.countDown();
        if (!start.await(10, TimeUnit.SECONDS)) {
            throw new AssertionError("The concurrent acceptance start signal was not received");
        }
        return asPatient(BEN, () -> workflow.acceptOffer(offerId));
    }

    private List<SlotCsvImport.InputRow> parseSlotCsv(
            PortalViews.PracticeResourcesView resources, String... dataRows) {
        String header = "Start;Dauer_Minuten;Fachrichtung;Terminart;Abrechnungsarten;Neupatienten";
        byte[] file = (header + "\n" + String.join("\n", dataRows)).getBytes(StandardCharsets.UTF_8);
        return slotCsvParser.parse(file, resources.locations().getFirst().id(),
                resources.doctors().getFirst().id(), resources.rooms().getFirst().id());
    }

    private String csvRow(LocalDateTime start, String duration) {
        return start.toString().replace('T', ' ') + ";" + duration
                + ";DERMATOLOGY;SKIN_CANCER_SCREENING;STATUTORY;Ja";
    }

    private SlotCsvImport.Status releaseCsvWhenReady(List<SlotCsvImport.InputRow> rows,
                                                    CountDownLatch ready, CountDownLatch start)
            throws InterruptedException {
        ready.countDown();
        if (!start.await(10, TimeUnit.SECONDS)) {
            throw new AssertionError("The concurrent CSV release start signal was not received");
        }
        return asPractice(() -> workflow.releaseSlotCsv(rows)).getFirst().status();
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

    private SearchRequest saveDemandRequest(
            PatientProfile patient,
            Specialty specialty,
            AppointmentType appointmentType,
            String location,
            String postalCode,
            LocalDateTime startsAt,
            boolean shortNotice,
            BillingType billingType,
            ServiceTier serviceTier,
            Instant createdAt) {
        return searchRequests.saveAndFlush(new SearchRequest(
                patient,
                specialty,
                appointmentType,
                location,
                postalCode,
                patient.getLatitude(),
                patient.getLongitude(),
                15,
                List.of(new AvailabilityWindow(startsAt.minusHours(2), startsAt.plusHours(2))),
                shortNotice,
                true,
                null,
                billingType,
                serviceTier,
                null,
                createdAt));
    }

    private AppointmentSlot saveSlot(
            Practice practice,
            LocalDateTime startsAt,
            Set<BillingType> acceptedBillingTypes) {
        return saveSlot(practice, startsAt, 20, acceptedBillingTypes);
    }

    private AppointmentSlot saveSlot(
            Practice practice,
            LocalDateTime startsAt,
            int durationMinutes,
            Set<BillingType> acceptedBillingTypes) {
        AppointmentSlot slot = slots.saveAndFlush(new AppointmentSlot(
                practice,
                Specialty.DERMATOLOGY,
                AppointmentType.SKIN_CANCER_SCREENING,
                startsAt,
                durationMinutes,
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

    private AppointmentSlot saveDemandSlot(
            Practice practice,
            LocalDateTime startsAt,
            Specialty specialty,
            AppointmentType appointmentType,
            Set<BillingType> acceptedBillingTypes) {
        AppointmentSlot slot = slots.saveAndFlush(new AppointmentSlot(
                practice,
                specialty,
                appointmentType,
                startsAt,
                20,
                acceptedBillingTypes,
                true,
                CalendarSource.LOCAL_DEMO,
                "DEMAND-TEST-" + UUID.randomUUID(),
                "Kassenleistung; mögliche Zusatzleistungen separat.",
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

    private <T> T asStaff(Supplier<T> action) {
        return runAs("portal.mia", "STAFF", action);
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
