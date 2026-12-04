package com.kiefer.arzttermin.service;

import com.kiefer.arzttermin.calendar.PracticeCalendarGateway;
import com.kiefer.arzttermin.config.AppConfig;
import com.kiefer.arzttermin.domain.*;
import com.kiefer.arzttermin.location.PostalCodeGeoService;
import com.kiefer.arzttermin.payment.PaymentProvider;
import com.kiefer.arzttermin.repository.*;
import com.kiefer.arzttermin.service.dto.ContactCommand;
import com.kiefer.arzttermin.service.dto.DeactivateRecurringSlotQuotaResult;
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
import com.kiefer.arzttermin.service.dto.RecurringSlotQuotaReceipt;
import com.kiefer.arzttermin.service.dto.ReleaseAppointmentCommand;
import com.kiefer.arzttermin.service.dto.SearchRequestCommand;
import com.kiefer.arzttermin.service.dto.SlotCommand;
import com.kiefer.arzttermin.service.dto.SlotCsvImport;
import com.kiefer.arzttermin.service.dto.SlotCsvImport.InputRow;
import com.kiefer.arzttermin.service.dto.SlotCsvImport.Issue;
import com.kiefer.arzttermin.service.dto.SlotCsvImport.RowResult;
import com.kiefer.arzttermin.service.dto.SlotCsvImport.Status;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.*;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Currency;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class PortalWorkflowService {

    private static final Logger LOG = LoggerFactory.getLogger(PortalWorkflowService.class);
    private static final Currency EUR = Currency.getInstance("EUR");

    private final CurrentActor currentActor;
    private final PracticeAccess practiceAccess;
    private final Clock clock;
    private final Duration offerValidity;
    private final PatientProfileRepository patientProfiles;
    private final PracticeRepository practices;
    private final PracticeLocationRepository practiceLocations;
    private final PracticeDoctorRepository practiceDoctors;
    private final PracticeRoomRepository practiceRooms;
    private final SearchRequestRepository searchRequests;
    private final AppointmentSlotRepository slots;
    private final AppointmentOfferRepository offers;
    private final BookingRepository bookings;
    private final PortalFeeRepository fees;
    private final PracticeContactRepository contacts;
    private final PracticeAppointmentRepository practiceAppointments;
    private final RecurringSlotQuotaRepository recurringSlotQuotas;
    private final PostalCodeGeoService geoService;
    private final PracticeCalendarGateway calendarGateway;
    private final PaymentProvider paymentProvider;

    public PortalWorkflowService(
            CurrentActor currentActor,
            PracticeAccess practiceAccess,
            Clock clock,
            @Value("${terminradar.offer-validity-minutes:30}") long offerValidityMinutes,
            PatientProfileRepository patientProfiles,
            PracticeRepository practices,
            PracticeLocationRepository practiceLocations,
            PracticeDoctorRepository practiceDoctors,
            PracticeRoomRepository practiceRooms,
            SearchRequestRepository searchRequests,
            AppointmentSlotRepository slots,
            AppointmentOfferRepository offers,
            BookingRepository bookings,
            PortalFeeRepository fees,
            PracticeContactRepository contacts,
            PracticeAppointmentRepository practiceAppointments,
            RecurringSlotQuotaRepository recurringSlotQuotas,
            PostalCodeGeoService geoService,
            PracticeCalendarGateway calendarGateway,
            PaymentProvider paymentProvider) {
        this.currentActor = currentActor;
        this.practiceAccess = practiceAccess;
        this.clock = clock;
        this.offerValidity = Duration.ofMinutes(offerValidityMinutes);
        this.patientProfiles = patientProfiles;
        this.practices = practices;
        this.practiceLocations = practiceLocations;
        this.practiceDoctors = practiceDoctors;
        this.practiceRooms = practiceRooms;
        this.searchRequests = searchRequests;
        this.slots = slots;
        this.offers = offers;
        this.bookings = bookings;
        this.fees = fees;
        this.contacts = contacts;
        this.practiceAppointments = practiceAppointments;
        this.recurringSlotQuotas = recurringSlotQuotas;
        this.geoService = geoService;
        this.calendarGateway = calendarGateway;
        this.paymentProvider = paymentProvider;
    }

    @PreAuthorize("hasRole('PATIENT')")
    @Transactional(readOnly = true)
    public PortalViews.PatientProfileView patientProfile() {
        PatientProfile patient = patientProfiles.findByUsername(currentActor.username())
                .orElseThrow(() -> new PortalException("Für dieses Konto fehlt das Patientenprofil."));
        return new PortalViews.PatientProfileView(
                patient.getDisplayName(), patient.getPostalCode(), patient.getCity());
    }

    @PreAuthorize("hasRole('PATIENT')")
    @Transactional
    public UUID createSearchRequest(SearchRequestCommand command) {
        PatientProfile patient = patientProfiles.findByUsername(currentActor.username())
                .orElseThrow(() -> new PortalException("Für dieses Konto fehlt das Patientenprofil."));
        validateSearchAvailability(command);
        String effectivePostalCode = command.postalCode().isBlank() ? patient.getPostalCode() : command.postalCode();
        String effectiveCity = command.city().isBlank() ? patient.getCity() : command.city();
        PostalCodeGeoService.GeoPoint point = geoService.resolve(effectivePostalCode)
                .orElse(new PostalCodeGeoService.GeoPoint(0, 0));
        SearchRequest request;
        if (command.dateRangeAvailability() == null) {
            request = new SearchRequest(
                    patient, command.specialty(), command.appointmentType(), effectiveCity, effectivePostalCode,
                    point.latitude(), point.longitude(), command.radiusKm(), command.availabilityWindows(),
                    command.shortNotice(), command.newPatient(), command.treatmentLanguage(),
                    command.billingType(), command.serviceTier(), command.neededBy(), Instant.now(clock));
        } else {
            request = new SearchRequest(
                    patient, command.specialty(), command.appointmentType(), effectiveCity, effectivePostalCode,
                    point.latitude(), point.longitude(), command.radiusKm(), command.dateRangeAvailability(),
                    command.shortNotice(), command.newPatient(), command.treatmentLanguage(),
                    command.billingType(), command.serviceTier(), command.neededBy(), Instant.now(clock));
        }
        return searchRequests.save(request).getId();
    }

    @PreAuthorize("hasRole('PATIENT')")
    @Transactional(readOnly = true)
    public List<PortalViews.PatientRequestView> patientRequests() {
        return searchRequests.findByPatient_UsernameOrderByCreatedAtDesc(currentActor.username()).stream()
                .map(this::toPatientRequestView).toList();
    }

    @PreAuthorize("hasRole('PATIENT')")
    @Transactional(readOnly = true)
    public List<PortalViews.PatientAvailabilityView> patientAvailabilities() {
        List<SearchRequest> openRequests = searchRequests
                .findByPatient_UsernameOrderByCreatedAtDesc(currentActor.username()).stream()
                .filter(request -> request.getStatus() == SearchRequestStatus.OPEN)
                .sorted(Comparator.comparing(SearchRequest::getCreatedAt)
                        .thenComparing(SearchRequest::getId))
                .toList();
        List<AppointmentSlot> availableSlots = slots.findByStatusOrderByStartAtAsc(SlotStatus.AVAILABLE);

        return availableSlots.stream()
                .flatMap(slot -> openRequests.stream()
                        .filter(request -> matches(slot, request))
                        .findFirst()
                        .stream()
                        .map(request -> toPatientAvailabilityView(slot, request)))
                .sorted(Comparator.comparing(PortalViews.PatientAvailabilityView::startsAt)
                        .thenComparing(PortalViews.PatientAvailabilityView::practiceName)
                        .thenComparing(PortalViews.PatientAvailabilityView::requestId))
                .toList();
    }

    @PreAuthorize("hasRole('PATIENT')")
    @Transactional(readOnly = true)
    public List<PortalViews.PatientOfferView> patientOffers() {
        return offers.findBySearchRequest_Patient_UsernameOrderByOfferedAtDesc(currentActor.username()).stream()
                .map(this::toPatientOfferView).toList();
    }

    @PreAuthorize("hasRole('PATIENT')")
    @Transactional(readOnly = true)
    public List<PortalViews.PatientBookingView> patientBookings() {
        return bookings.findBySearchRequest_Patient_UsernameOrderByBookedAtDesc(currentActor.username()).stream()
                .map(this::toPatientBookingView).toList();
    }

    @PreAuthorize("hasRole('PATIENT')")
    @Transactional(noRollbackFor = PortalException.class)
    public PortalViews.BookingReceipt acceptOffer(UUID offerId) {
        String username = currentActor.username();
        AppointmentOffer offer = offers.findByIdForUpdate(offerId)
                .orElseThrow(() -> new PortalException("Das Angebot wurde nicht gefunden."));
        assertPatientOwns(offer, username);
        if (offer.getStatus() == OfferStatus.ACCEPTED) {
            return existingReceipt(offer);
        }
        if (offer.getStatus() != OfferStatus.PENDING) {
            throw new PortalException("Dieses Angebot ist nicht mehr offen.");
        }

        Instant now = Instant.now(clock);
        AppointmentSlot slot = slots.findByIdForUpdate(offer.getAppointmentSlot().getId())
                .orElseThrow(() -> new PortalException("Der Termin wurde nicht gefunden."));
        SearchRequest request = searchRequests.findByIdForUpdate(offer.getSearchRequest().getId())
                .orElseThrow(() -> new PortalException("Die Suchanfrage wurde nicht gefunden."));
        if (offer.isExpiredAt(now)) {
            expireLockedOffer(offer, slot, request, now);
            throw new PortalException("Die Angebotsfrist ist abgelaufen. Die Praxis kann den Platz neu vergeben.");
        }
        if (slot.getStatus() != SlotStatus.OFFERED || request.getStatus() != SearchRequestStatus.OFFERED) {
            throw new PortalException("Der Termin ist nicht mehr verfügbar.");
        }

        offer.accept(now);
        slot.markBooked();
        request.markBooked();
        Booking booking = bookings.saveAndFlush(new Booking(offer, now));
        int amount = request.getServiceTier().getFeeCents();
        PaymentProvider.CaptureResult capture = paymentProvider.capture(new PaymentProvider.CaptureCommand(
                booking.getId(), amount, EUR, "BOOKING-" + booking.getId(),
                "Portalgebühr " + request.getServiceTier().getLabel()));
        PortalFee fee = new PortalFee(booking, request.getServiceTier(), capture.providerReference(), now);
        fee.markPaid(now);
        fees.saveAndFlush(fee);
        calendarGateway.markBooked(slot.getId(), booking.getId());
        return new PortalViews.BookingReceipt(booking.getId(), fee.getId(), amount, fee.getStatus());
    }

    @PreAuthorize("hasRole('PATIENT')")
    @Transactional
    public void declineOffer(UUID offerId) {
        String username = currentActor.username();
        AppointmentOffer offer = offers.findByIdForUpdate(offerId)
                .orElseThrow(() -> new PortalException("Das Angebot wurde nicht gefunden."));
        assertPatientOwns(offer, username);
        if (offer.getStatus() == OfferStatus.DECLINED) {
            return;
        }
        if (offer.getStatus() != OfferStatus.PENDING) {
            throw new PortalException("Dieses Angebot ist nicht mehr offen.");
        }
        AppointmentSlot slot = slots.findByIdForUpdate(offer.getAppointmentSlot().getId())
                .orElseThrow(() -> new PortalException("Der Termin wurde nicht gefunden."));
        SearchRequest request = searchRequests.findByIdForUpdate(offer.getSearchRequest().getId())
                .orElseThrow(() -> new PortalException("Die Suchanfrage wurde nicht gefunden."));
        offer.decline(Instant.now(clock));
        releaseSlotAfterUnsuccessfulOffer(slot);
        request.reopenAfterUnsuccessfulOffer();
    }

    @PreAuthorize("hasRole('PRACTICE')")
    @Transactional(readOnly = true)
    public PortalViews.PracticeProfileView ownPracticeProfile() {
        Practice practice = practices.findById(practiceAccess.requirePracticeId())
                .orElseThrow(() -> new PortalException("Die Praxis wurde nicht gefunden."));
        return toPracticeProfileView(practice);
    }

    @PreAuthorize("hasRole('PRACTICE')")
    @Transactional
    public PortalViews.PracticeResourcesView ownPracticeResources() {
        UUID practiceId = practiceAccess.requirePracticeId();
        Practice practice = findPracticeForUpdate(practiceId);
        ensureDefaultResources(practice);
        return toPracticeResourcesView(practiceId);
    }

    @PreAuthorize("hasRole('PRACTICE')")
    @Transactional
    public UUID createPracticeLocation(PracticeLocationCommand command) {
        Objects.requireNonNull(command, "command");
        Practice practice = findPracticeForUpdate(practiceAccess.requirePracticeId());
        ensureDefaultResources(practice);
        if (practiceLocations.existsByPractice_IdAndNameIgnoreCase(practice.getId(), command.name())) {
            throw new PortalException("Ein Standort mit diesem Namen ist bereits vorhanden.");
        }
        PostalCodeGeoService.GeoPoint point = geoService.resolve(command.postalCode())
                .orElse(new PostalCodeGeoService.GeoPoint(
                        practice.getLatitude(), practice.getLongitude()));
        PracticeLocation location = practiceLocations.saveAndFlush(new PracticeLocation(
                practice, command.name(), command.street(), command.postalCode(), command.city(),
                point.latitude(), point.longitude(), false));
        return location.getId();
    }

    @PreAuthorize("hasRole('PRACTICE')")
    @Transactional
    public UUID createPracticeDoctor(PracticeDoctorCommand command) {
        Objects.requireNonNull(command, "command");
        Practice practice = findPracticeForUpdate(practiceAccess.requirePracticeId());
        ensureDefaultResources(practice);
        if (practiceDoctors.existsByPractice_IdAndDisplayNameIgnoreCase(
                practice.getId(), command.displayName())) {
            throw new PortalException("Ein Arzt mit diesem Namen ist bereits vorhanden.");
        }
        return practiceDoctors.saveAndFlush(
                new PracticeDoctor(practice, command.displayName())).getId();
    }

    @PreAuthorize("hasRole('PRACTICE')")
    @Transactional
    public UUID createPracticeRoom(PracticeRoomCommand command) {
        Objects.requireNonNull(command, "command");
        UUID practiceId = practiceAccess.requirePracticeId();
        Practice practice = findPracticeForUpdate(practiceId);
        ensureDefaultResources(practice);
        PracticeLocation location = practiceLocations
                .findByIdAndPractice_Id(command.locationId(), practiceId)
                .filter(PracticeLocation::isActive)
                .orElseThrow(() -> new PortalException(
                        "Der ausgewählte Standort wurde nicht gefunden oder ist nicht aktiv."));
        if (practiceRooms.existsByLocation_IdAndNameIgnoreCase(location.getId(), command.name())) {
            throw new PortalException("Ein Raum mit diesem Namen ist an diesem Standort bereits vorhanden.");
        }
        return practiceRooms.saveAndFlush(
                new PracticeRoom(practice, location, command.name())).getId();
    }

    @PreAuthorize("hasRole('PRACTICE')")
    @Transactional
    public PortalViews.PracticeProfileView updatePracticeTreatmentLanguages(
            Set<SupportedLanguage> treatmentLanguages) {
        Practice practice = findPracticeForUpdate(practiceAccess.requirePracticeId());
        practice.replaceTreatmentLanguages(treatmentLanguages);
        return toPracticeProfileView(practices.saveAndFlush(practice));
    }

    @PreAuthorize("hasRole('PRACTICE')")
    @Transactional
    public UUID createPracticeAppointment(PracticeAppointmentCommand command) {
        Practice practice = findPracticeForUpdate(practiceAccess.requirePracticeId());
        requireFuturePracticeAppointment(command.startsAt());
        SchedulingResources resources = resolveSchedulingResources(
                practice, command.locationId(), command.doctorId(), command.roomId());
        assertNoSchedulingConflict(
                practice, resources, command.startsAt(), command.durationMinutes(), null, null);
        PracticeAppointment appointment = new PracticeAppointment(
                practice,
                resources.location(),
                resources.doctor(),
                resources.room(),
                command.patientReference(),
                command.specialty(),
                command.appointmentType(),
                command.startsAt(),
                command.durationMinutes(),
                Instant.now(clock));
        return practiceAppointments.saveAndFlush(appointment).getId();
    }

    @PreAuthorize("hasRole('PRACTICE')")
    @Transactional
    public void updatePracticeAppointment(UUID appointmentId, PracticeAppointmentCommand command) {
        PracticeAppointment appointment = ownedPracticeAppointmentForUpdate(appointmentId);
        if (appointment.getStatus() != PracticeAppointmentStatus.SCHEDULED) {
            throw new PortalException("Nur geplante Bestandstermine können bearbeitet werden.");
        }
        requireFuturePracticeAppointment(command.startsAt());
        SchedulingResources resources = resolveSchedulingResources(
                appointment.getPractice(), command.locationId(), command.doctorId(), command.roomId());
        assertNoSchedulingConflict(
                appointment.getPractice(), resources, command.startsAt(), command.durationMinutes(),
                appointment.getId(), null);
        appointment.update(
                command.patientReference(),
                command.specialty(),
                command.appointmentType(),
                command.startsAt(),
                command.durationMinutes(),
                resources.location(),
                resources.doctor(),
                resources.room());
    }

    @PreAuthorize("hasRole('PRACTICE')")
    @Transactional
    public void cancelPracticeAppointment(UUID appointmentId) {
        PracticeAppointment appointment = ownedPracticeAppointmentForUpdate(appointmentId);
        if (appointment.getStatus() == PracticeAppointmentStatus.CANCELLED) {
            return;
        }
        if (appointment.getStatus() == PracticeAppointmentStatus.RELEASED) {
            throw new PortalException("Ein bereits freigegebener Bestandstermin kann nicht abgesagt werden.");
        }
        requireFuturePracticeAppointment(appointment.getStartsAt());
        appointment.cancel();
    }

    @PreAuthorize("hasRole('PRACTICE')")
    @Transactional
    public UUID releasePracticeAppointment(UUID appointmentId, ReleaseAppointmentCommand command) {
        PracticeAppointment appointment = ownedPracticeAppointmentForUpdate(appointmentId);
        if (appointment.getStatus() == PracticeAppointmentStatus.RELEASED) {
            AppointmentSlot releasedSlot = appointment.getReleasedSlot();
            if (releasedSlot == null) {
                throw new PortalException("Zum freigegebenen Bestandstermin fehlt der Terminplatz.");
            }
            return releasedSlot.getId();
        }
        if (appointment.getStatus() == PracticeAppointmentStatus.CANCELLED) {
            throw new PortalException("Ein abgesagter Bestandstermin kann nicht mehr freigegeben werden.");
        }
        requireFuturePracticeAppointment(appointment.getStartsAt());
        SchedulingResources resources = resourcesForAppointment(appointment);
        assertNoSchedulingConflict(
                appointment.getPractice(), resources, appointment.getStartsAt(),
                appointment.getDurationMinutes(), appointment.getId(), null);

        String treatmentCost = command.treatmentCostInformation().isBlank()
                ? defaultTreatmentCostText(command.acceptedBillingTypes())
                : command.treatmentCostInformation();
        AppointmentSlot slot = slots.saveAndFlush(new AppointmentSlot(
                appointment.getPractice(),
                resources.location(),
                resources.doctor(),
                resources.room(),
                appointment.getSpecialty(),
                appointment.getAppointmentType(),
                appointment.getStartsAt(),
                appointment.getDurationMinutes(),
                command.acceptedBillingTypes(),
                command.acceptsNewPatients(),
                CalendarSource.LOCAL_DEMO,
                "LOCAL-DEMO-STOCK-" + appointment.getId(),
                treatmentCost));
        appointment.markReleased(slot);
        practiceAppointments.saveAndFlush(appointment);
        calendarGateway.publish(new PracticeCalendarGateway.PublishSlotCommand(
                slot.getId(), appointment.getPractice().getId(), slot.getSpecialty(), slot.getAppointmentType(),
                slot.getStartAt(), Duration.ofMinutes(slot.getDurationMinutes())));
        return slot.getId();
    }

    @PreAuthorize("hasRole('PRACTICE')")
    @Transactional(readOnly = true)
    public List<PortalViews.PracticeAppointmentView> practiceAppointments() {
        return practiceAppointments.findByPractice_IdOrderByStartsAtAsc(practiceAccess.requirePracticeId()).stream()
                .map(this::toPracticeAppointmentView)
                .toList();
    }

    @PreAuthorize("hasRole('PRACTICE')")
    @Transactional
    public RecurringSlotQuotaPreview previewRecurringSlotQuota(RecurringSlotQuotaCommand command) {
        Objects.requireNonNull(command, "command");
        UUID practiceId = practiceAccess.requirePracticeId();
        Practice practice = findPracticeForUpdate(practiceId);
        SchedulingResources resources = resolveSchedulingResources(
                practice, command.locationId(), command.doctorId(), command.roomId());
        List<RecurringCandidate> candidates = validatedRecurringCandidates(command);
        if (recurringSlotQuotas
                .findByPractice_IdAndIdempotencyKey(practiceId, command.idempotencyKey())
                .isPresent()) {
            return new RecurringSlotQuotaPreview(candidates.size(), List.of());
        }

        SchedulingConflictSources sources = recurringConflictSources(practiceId, command, false);
        List<RecurringSlotConflictView> conflicts = candidates.stream()
                .map(candidate -> recurringConflict(candidate, sources, resources))
                .filter(conflict -> !conflict.isEmpty())
                .map(this::toRecurringSlotConflictView)
                .toList();
        return new RecurringSlotQuotaPreview(candidates.size(), conflicts);
    }

    @PreAuthorize("hasRole('PRACTICE')")
    @Transactional
    public RecurringSlotQuotaReceipt createRecurringSlotQuota(RecurringSlotQuotaCommand command) {
        return createRecurringSlotQuota(command, List.of());
    }

    @PreAuthorize("hasRole('PRACTICE')")
    @Transactional
    public RecurringSlotQuotaReceipt createRecurringSlotQuota(
            RecurringSlotQuotaCommand command,
            List<RecurringSlotConflictDecision> conflictDecisions) {
        Objects.requireNonNull(command, "command");
        Objects.requireNonNull(conflictDecisions, "conflictDecisions");
        UUID practiceId = practiceAccess.requirePracticeId();
        Practice practice = findPracticeForUpdate(practiceId);

        RecurringSlotQuota existingQuota = recurringSlotQuotas
                .findByPractice_IdAndIdempotencyKey(practiceId, command.idempotencyKey())
                .orElse(null);
        if (existingQuota != null) {
            return recurringQuotaReceipt(existingQuota, true);
        }

        SchedulingResources resources = resolveSchedulingResources(
                practice, command.locationId(), command.doctorId(), command.roomId());
        List<RecurringCandidate> candidates = validatedRecurringCandidates(command);
        Map<LocalDateTime, RecurringSlotConflictDecision> decisionsByStart =
                recurringConflictDecisions(conflictDecisions, candidates);
        SchedulingConflictSources sources = recurringConflictSources(practiceId, command, true);

        List<RecurringCandidate> candidatesToGenerate = new ArrayList<>();
        Set<AppointmentSlot> slotsToCancel = new LinkedHashSet<>();
        int skippedConflicts = 0;
        for (RecurringCandidate candidate : candidates) {
            RecurringSlotConflictDecision decision = decisionsByStart.get(candidate.startAt());
            CandidateConflict conflict = recurringConflict(candidate, sources, resources);

            if (decision != null
                    && decision.resolution() == RecurringSlotConflictResolution.SKIP_RECURRING) {
                skippedConflicts++;
                continue;
            }
            if (conflict.isEmpty()) {
                candidatesToGenerate.add(candidate);
                continue;
            }
            if (decision == null
                    || decision.resolution() != RecurringSlotConflictResolution.CANCEL_SINGLE_SLOTS
                    || !conflict.replacementAllowed()
                    || !conflict.deletableSlotIds().equals(decision.expectedDeletableSlotIds())) {
                skippedConflicts++;
                continue;
            }

            conflict.items().stream()
                    .map(ExistingRecurringConflict::slot)
                    .filter(Objects::nonNull)
                    .forEach(slotsToCancel::add);
            candidatesToGenerate.add(candidate);
        }

        String treatmentCost = command.treatmentCostInformation().isBlank()
                ? defaultTreatmentCostText(command.acceptedBillingTypes())
                : command.treatmentCostInformation();
        RecurringSlotQuota quota = recurringSlotQuotas.saveAndFlush(new RecurringSlotQuota(
                practice,
                resources.location(),
                resources.doctor(),
                resources.room(),
                command.idempotencyKey(),
                command.specialty(),
                command.appointmentType(),
                command.weekday(),
                command.firstStartTime(),
                command.durationMinutes(),
                command.slotsPerOccurrence(),
                command.validFrom(),
                command.validUntil(),
                command.acceptedBillingTypes(),
                command.acceptsNewPatients(),
                treatmentCost,
                Instant.now(clock)));

        slotsToCancel.forEach(AppointmentSlot::cancel);
        List<AppointmentSlot> generatedSlots = candidatesToGenerate.stream()
                .map(candidate -> AppointmentSlot.fromRecurringQuota(
                        quota,
                        candidate.startAt(),
                        "LOCAL-DEMO-QUOTA-" + quota.getId() + "-" + candidate.sequence(),
                        Instant.now(clock)))
                .toList();

        slots.saveAllAndFlush(generatedSlots);
        quota.markGenerated(generatedSlots.size(), skippedConflicts);
        recurringSlotQuotas.saveAndFlush(quota);
        slotsToCancel.forEach(slot -> {
            try {
                calendarGateway.cancel(slot.getId(), "Durch Regelkontingent ersetzt");
            } catch (IllegalArgumentException ignoredAfterRestart) {
                // The local demo calendar is process-local; the database remains authoritative.
            }
        });
        generatedSlots.forEach(slot -> calendarGateway.publish(new PracticeCalendarGateway.PublishSlotCommand(
                slot.getId(), practice.getId(), slot.getSpecialty(), slot.getAppointmentType(),
                slot.getStartAt(), Duration.ofMinutes(slot.getDurationMinutes()))));
        return recurringQuotaReceipt(quota, false);
    }

    @PreAuthorize("hasRole('PRACTICE')")
    @Transactional(readOnly = true)
    public List<PortalViews.RecurringSlotQuotaView> recurringSlotQuotas() {
        return recurringSlotQuotas.findByPractice_IdOrderByCreatedAtDesc(practiceAccess.requirePracticeId()).stream()
                .map(this::toRecurringSlotQuotaView)
                .toList();
    }

    @PreAuthorize("hasRole('PRACTICE')")
    @Transactional
    public DeactivateRecurringSlotQuotaResult deactivateRecurringSlotQuota(UUID quotaId) {
        UUID practiceId = practiceAccess.requirePracticeId();
        RecurringSlotQuota quota = recurringSlotQuotas
                .findByIdAndPracticeIdForUpdate(quotaId, practiceId)
                .orElseThrow(() -> new PortalException(
                        "Das Regelkontingent wurde nicht gefunden oder gehört zu einer anderen Praxis."));
        if (quota.getStatus() == RecurringSlotQuotaStatus.CANCELLED) {
            return new DeactivateRecurringSlotQuotaResult(quotaId, 0, 0, true);
        }

        LocalDateTime now = LocalDateTime.now(clock);
        List<AppointmentSlot> quotaSlots = slots.findByRecurringQuota_Id(quotaId);
        int preserved = (int) quotaSlots.stream()
                .filter(slot -> slot.getStatus() == SlotStatus.OFFERED || slot.getStatus() == SlotStatus.BOOKED)
                .count();
        List<AppointmentSlot> cancellable = quotaSlots.stream()
                .filter(slot -> slot.getStatus() == SlotStatus.AVAILABLE)
                .filter(slot -> slot.getStartAt().isAfter(now))
                .toList();
        cancellable.forEach(AppointmentSlot::cancel);
        quota.cancel();
        slots.flush();
        recurringSlotQuotas.flush();
        cancellable.forEach(slot -> {
            try {
                calendarGateway.cancel(slot.getId(), "Regelkontingent durch die Praxis beendet");
            } catch (IllegalArgumentException ignoredAfterRestart) {
                // The local demo calendar is process-local; the database remains authoritative.
            }
        });
        return new DeactivateRecurringSlotQuotaResult(quotaId, cancellable.size(), preserved, false);
    }

    @PreAuthorize("hasRole('PRACTICE')")
    @Transactional
    public UUID createSlot(SlotCommand command) {
        Practice practice = findPracticeForUpdate(practiceAccess.requirePracticeId());
        if (!command.startsAt().isAfter(LocalDateTime.now(clock))) {
            throw new PortalException("Ein freier Termin muss in der Zukunft liegen.");
        }
        SchedulingResources resources = resolveSchedulingResources(
                practice, command.locationId(), command.doctorId(), command.roomId());
        assertNoSchedulingConflict(
                practice, resources, command.startsAt(), command.durationMinutes(), null, null);
        AppointmentSlot slot = slots.saveAndFlush(newLocalSlot(practice, resources, command));
        publishLocalSlot(slot);
        return slot.getId();
    }

    @PreAuthorize("hasRole('PRACTICE')")
    @Transactional(readOnly = true)
    public List<RowResult> previewSlotCsv(List<InputRow> rows) {
        return planSlotCsv(practiceAccess.requirePracticeId(), rows).stream()
                .map(CsvSlotPlan::result)
                .toList();
    }

    @PreAuthorize("hasRole('PRACTICE')")
    @Transactional
    public List<RowResult> releaseSlotCsv(List<InputRow> rows) {
        // The same lock guards manual slot creation and other practice scheduling changes.
        Practice practice = findPracticeForUpdate(practiceAccess.requirePracticeId());
        List<CsvSlotPlan> plan = planSlotCsv(practice.getId(), rows);
        List<AppointmentSlot> imported = new ArrayList<>();
        List<RowResult> results = new ArrayList<>(plan.size());
        for (CsvSlotPlan candidate : plan) {
            if (candidate.result().status() == Status.READY) {
                imported.add(slots.save(newLocalSlot(practice, candidate.resources(), candidate.command())));
                results.add(new RowResult(candidate.result().input(), Status.RELEASED, null));
            } else {
                results.add(candidate.result());
            }
        }
        publishImportedSlots(imported);
        return List.copyOf(results);
    }

    private List<CsvSlotPlan> planSlotCsv(UUID practiceId, List<InputRow> rows) {
        if (rows.size() > SlotCsvImport.MAX_ROWS) {
            throw new IllegalArgumentException("CSV import exceeds the maximum row count");
        }
        Map<CsvResourceIds, Optional<SchedulingResources>> resourceSelections = new HashMap<>();
        Map<LocalDate, SchedulingConflictSources> schedules = new HashMap<>();
        Set<SlotCommand> seen = new HashSet<>();
        List<CsvSlotPlan> ready = new ArrayList<>();
        List<CsvSlotPlan> plan = new ArrayList<>(rows.size());
        LocalDateTime now = LocalDateTime.now(clock);

        for (InputRow input : rows) {
            SlotCommand command = input.command();
            Issue issue = input.issue() == null ? validateCsvSlot(command, now) : input.issue();
            if (issue != null) {
                plan.add(new CsvSlotPlan(input, Status.INVALID, issue));
                continue;
            }
            CsvResourceIds ids = new CsvResourceIds(command.locationId(), command.doctorId(), command.roomId());
            Optional<SchedulingResources> selection = resourceSelections.computeIfAbsent(
                    ids, keys -> findCsvResources(practiceId, keys));
            if (selection.isEmpty()) {
                plan.add(new CsvSlotPlan(input, Status.INVALID, Issue.INVALID_RESOURCES));
                continue;
            }
            SchedulingResources resources = selection.get();
            SlotCommand normalized = new SlotCommand(
                    command.specialty(), command.appointmentType(), command.startsAt().truncatedTo(ChronoUnit.MICROS),
                    command.durationMinutes(), command.acceptedBillingTypes(), command.acceptsNewPatients(),
                    slotTreatmentCost(command), command.locationId(), command.doctorId(), command.roomId());
            SchedulingConflictSources existing = schedules.computeIfAbsent(normalized.startsAt().toLocalDate(),
                    day -> schedulingConflictSources(practiceId, day.minusDays(1).atStartOfDay(),
                            day.plusDays(2).atStartOfDay(), false));
            if (!seen.add(normalized) || existing.slots().stream().anyMatch(slot -> sameCsvSlot(slot, normalized))) {
                plan.add(new CsvSlotPlan(input, Status.DUPLICATE, null));
                continue;
            }
            TimeRange requested = TimeRange.of(normalized.startsAt(), normalized.durationMinutes());
            if (hasSchedulingConflict(resources, requested, existing, null, null)
                    || ready.stream().anyMatch(candidate -> conflictsWithCsvSlot(resources, requested, candidate))) {
                plan.add(new CsvSlotPlan(input, Status.CONFLICT, null));
                continue;
            }
            CsvSlotPlan candidate = new CsvSlotPlan(new RowResult(input, Status.READY, null), normalized, resources);
            plan.add(candidate);
            ready.add(candidate);
        }
        return plan;
    }

    private Issue validateCsvSlot(SlotCommand command, LocalDateTime now) {
        if (command == null || command.startsAt().getYear() > 9999) {
            return Issue.INVALID_START;
        }
        if (!command.startsAt().isAfter(now)) {
            return Issue.PAST_START;
        }
        if (!isUnambiguousBusinessTime(command.startsAt(), command.startsAt().plusMinutes(command.durationMinutes()))) {
            return Issue.INVALID_LOCAL_TIME;
        }
        if (command.treatmentCostInformation().length() > 300
                || command.treatmentCostInformation().indexOf('\0') >= 0) {
            return Issue.INVALID_COST;
        }
        return null;
    }

    private Optional<SchedulingResources> findCsvResources(UUID practiceId, CsvResourceIds ids) {
        // Unlike regular editing, the preview must never initialize or mutate resources.
        if (ids.locationId() == null || ids.doctorId() == null || ids.roomId() == null) {
            return Optional.empty();
        }
        return practiceLocations.findByIdAndPractice_Id(ids.locationId(), practiceId)
                .filter(PracticeLocation::isActive)
                .flatMap(location -> practiceDoctors.findByIdAndPractice_Id(ids.doctorId(), practiceId)
                        .filter(PracticeDoctor::isActive)
                        .flatMap(doctor -> practiceRooms.findByIdAndPractice_Id(ids.roomId(), practiceId)
                                .filter(PracticeRoom::isActive)
                                .filter(room -> room.getLocation().getId().equals(location.getId()))
                                .map(room -> new SchedulingResources(location, doctor, room))));
    }

    private boolean sameCsvSlot(AppointmentSlot slot, SlotCommand command) {
        return slot.getStartAt().equals(command.startsAt())
                && slot.getDurationMinutes() == command.durationMinutes()
                && Objects.equals(resourceId(slot.getLocation()), command.locationId())
                && Objects.equals(resourceId(slot.getDoctor()), command.doctorId())
                && Objects.equals(resourceId(slot.getRoom()), command.roomId())
                && slot.getSpecialty() == command.specialty()
                && slot.getAppointmentType() == command.appointmentType()
                && slot.isAcceptsNewPatients() == command.acceptsNewPatients()
                && slot.getTreatmentCostInformation().equals(command.treatmentCostInformation())
                && slot.getAcceptedBillingTypes().equals(command.acceptedBillingTypes());
    }

    private boolean conflictsWithCsvSlot(
            SchedulingResources resources, TimeRange requested, CsvSlotPlan candidate) {
        SchedulingResources existing = candidate.resources();
        return schedulingResourcesConflict(resources, existing.location(), existing.doctor(), existing.room())
                && requested.overlaps(TimeRange.of(
                        candidate.command().startsAt(), candidate.command().durationMinutes()));
    }

    private AppointmentSlot newLocalSlot(Practice practice, SchedulingResources resources, SlotCommand command) {
        return new AppointmentSlot(
                practice, resources.location(), resources.doctor(), resources.room(),
                command.specialty(), command.appointmentType(), command.startsAt(),
                command.durationMinutes(), command.acceptedBillingTypes(), command.acceptsNewPatients(),
                CalendarSource.LOCAL_DEMO, "LOCAL-DEMO-" + UUID.randomUUID(), slotTreatmentCost(command));
    }

    private String slotTreatmentCost(SlotCommand command) {
        return command.treatmentCostInformation().isBlank()
                ? defaultTreatmentCostText(command.acceptedBillingTypes()) : command.treatmentCostInformation();
    }

    private void publishLocalSlot(AppointmentSlot slot) {
        calendarGateway.publish(new PracticeCalendarGateway.PublishSlotCommand(
                slot.getId(), slot.getPractice().getId(), slot.getSpecialty(), slot.getAppointmentType(),
                slot.getStartAt(), Duration.ofMinutes(slot.getDurationMinutes())));
    }

    private void publishImportedSlots(List<AppointmentSlot> imported) {
        if (imported.isEmpty()) {
            return;
        }
        // Detect database failures before touching the in-memory calendar, which has no database transaction.
        slots.flush();
        List<UUID> published = new ArrayList<>(imported.size());
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == STATUS_ROLLED_BACK) {
                    for (UUID slotId : published) {
                        try {
                            calendarGateway.cancel(slotId, "CSV-Freigabe zurückgerollt");
                        } catch (RuntimeException exception) {
                            LOG.warn("Konnte zurückgerollten CSV-Termin {} im Kalender nicht stornieren", slotId, exception);
                        }
                    }
                }
            }
        });
        for (AppointmentSlot slot : imported) {
            publishLocalSlot(slot);
            published.add(slot.getId());
        }
    }

    @PreAuthorize("hasRole('PRACTICE')")
    @Transactional(readOnly = true)
    public List<PortalViews.PracticeSlotView> practiceSlots() {
        return slots.findByPractice_IdOrderByStartAtDesc(practiceAccess.requirePracticeId()).stream()
                .map(this::toPracticeSlotView).toList();
    }

    @PreAuthorize("hasRole('PRACTICE')")
    @Transactional(readOnly = true)
    public PortalViews.PracticeDemandView ownPracticeDemand() {
        List<AppointmentSlot> availableSlots = slots
                .findByPractice_IdOrderByStartAtDesc(practiceAccess.requirePracticeId()).stream()
                .filter(slot -> slot.getStatus() == SlotStatus.AVAILABLE)
                .toList();
        if (availableSlots.isEmpty()) {
            return new PortalViews.PracticeDemandView(0, 0);
        }

        long matchingPatients = searchRequests.findByStatusOrderByCreatedAtAsc(SearchRequestStatus.OPEN).stream()
                .filter(request -> availableSlots.stream().anyMatch(slot -> matches(slot, request)))
                .map(request -> request.getPatient().getId())
                .distinct()
                .count();
        return new PortalViews.PracticeDemandView(availableSlots.size(), matchingPatients);
    }

    @PreAuthorize("hasRole('PRACTICE')")
    @Transactional(readOnly = true)
    public List<PortalViews.PracticeMatchView> matchingRequests(UUID slotId) {
        AppointmentSlot slot = slots.findByIdAndPractice_Id(slotId, practiceAccess.requirePracticeId())
                .orElseThrow(() -> new PortalException("Der Termin wurde nicht gefunden oder gehört zu einer anderen Praxis."));
        if (slot.getStatus() != SlotStatus.AVAILABLE) {
            return List.of();
        }
        return searchRequests.findByStatusOrderByCreatedAtAsc(SearchRequestStatus.OPEN).stream()
                .filter(request -> matches(slot, request)).map(request -> toPracticeMatchView(slot, request)).toList();
    }

    @PreAuthorize("hasRole('PRACTICE')")
    @Transactional
    public UUID offerSlot(UUID slotId, UUID requestId) {
        UUID practiceId = practiceAccess.requirePracticeId();
        AppointmentSlot slot = slots.findByIdForUpdate(slotId)
                .orElseThrow(() -> new PortalException("Der Termin wurde nicht gefunden."));
        if (!slot.getPractice().getId().equals(practiceId)) {
            throw new PortalException("Dieser Termin gehört zu einer anderen Praxis.");
        }
        SearchRequest request = searchRequests.findByIdForUpdate(requestId)
                .orElseThrow(() -> new PortalException("Die Suchanfrage wurde nicht gefunden."));
        if (slot.getStatus() != SlotStatus.AVAILABLE || request.getStatus() != SearchRequestStatus.OPEN) {
            throw new PortalException("Termin oder Suchanfrage ist inzwischen nicht mehr frei.");
        }
        if (!matches(slot, request)) {
            throw new PortalException("Die Suchanfrage passt nicht zu diesem Termin.");
        }
        Instant now = Instant.now(clock);
        AppointmentOffer offer = new AppointmentOffer(slot, request, now, now.plus(offerValidity));
        slot.markOffered();
        request.markOffered();
        return offers.saveAndFlush(offer).getId();
    }

    @PreAuthorize("hasRole('PRACTICE')")
    @Transactional
    public void cancelBooking(UUID bookingId) {
        UUID practiceId = practiceAccess.requirePracticeId();
        Booking booking = bookings.findByIdForUpdate(bookingId)
                .orElseThrow(() -> new PortalException("Die Buchung wurde nicht gefunden."));
        if (!booking.getAppointmentSlot().getPractice().getId().equals(practiceId)) {
            throw new PortalException("Diese Buchung gehört zu einer anderen Praxis.");
        }
        if (booking.getStatus() == BookingStatus.CANCELLED_BY_PRACTICE) {
            return;
        }
        AppointmentSlot slot = slots.findByIdForUpdate(booking.getAppointmentSlot().getId())
                .orElseThrow(() -> new PortalException("Der Termin wurde nicht gefunden."));
        SearchRequest request = searchRequests.findByIdForUpdate(booking.getSearchRequest().getId())
                .orElseThrow(() -> new PortalException("Die Suchanfrage wurde nicht gefunden."));
        PortalFee fee = fees.findByBookingIdForUpdate(bookingId)
                .orElseThrow(() -> new PortalException("Die zugehörige Portalgebühr wurde nicht gefunden."));
        Instant now = Instant.now(clock);
        booking.cancelByPractice(now);
        slot.cancel();
        request.reopenAfterPracticeCancellation();
        if (fee.getStatus() == FeeStatus.OPEN) {
            fee.voidOpenFee(now);
        } else if (fee.getStatus() == FeeStatus.PAID) {
            paymentProvider.requestRefund(new PaymentProvider.RefundCommand(
                    booking.getId(), fee.getProviderReference(), fee.getAmountCents(), EUR,
                    "REFUND-" + booking.getId(), "Absage durch die Praxis"));
            fee.markRefundPending(now);
        }
        try {
            calendarGateway.cancel(slot.getId(), "Absage durch die Praxis");
        } catch (IllegalArgumentException ignoredAfterRestart) {
            // The local demo calendar is process-local; the database remains authoritative.
        }
    }

    @PreAuthorize("hasRole('STAFF')")
    @Transactional(readOnly = true)
    public List<PortalViews.StaffRequestView> personalSearchWorklist() {
        return searchRequests.findByServiceTierOrderByCreatedAtAsc(ServiceTier.PERSONAL_25).stream()
                .map(this::toStaffRequestView).toList();
    }

    @PreAuthorize("hasRole('STAFF')")
    @Transactional(readOnly = true)
    public List<PortalViews.StaffDemandView> staffDemandCockpit() {
        Map<StaffDemandKey, List<SearchRequest>> grouped = searchRequests
                .findByStatusOrderByCreatedAtAsc(SearchRequestStatus.OPEN).stream()
                .collect(Collectors.groupingBy(request -> new StaffDemandKey(
                        request.getSpecialty(), request.getAppointmentType(), request.getPostalCode())));

        return grouped.entrySet().stream()
                .map(entry -> {
                    List<SearchRequest> requests = entry.getValue();
                    SearchRequest oldest = requests.stream()
                            .min(Comparator.comparing(SearchRequest::getCreatedAt))
                            .orElseThrow();
                    long patientCount = requests.stream()
                            .map(request -> request.getPatient().getId())
                            .distinct()
                            .count();
                    long shortNoticePatientCount = requests.stream()
                            .filter(SearchRequest::isShortNotice)
                            .map(request -> request.getPatient().getId())
                            .distinct()
                            .count();
                    StaffDemandKey key = entry.getKey();
                    return new PortalViews.StaffDemandView(
                            key.specialty(), key.appointmentType(), key.postalCode(), oldest.getLocationText(),
                            patientCount, shortNoticePatientCount, local(oldest.getCreatedAt()));
                })
                .sorted(Comparator.comparingLong(PortalViews.StaffDemandView::patientCount).reversed()
                        .thenComparing(PortalViews.StaffDemandView::oldestRequestAt)
                        .thenComparing(demand -> demand.specialty().name())
                        .thenComparing(demand -> demand.appointmentType().name())
                        .thenComparing(PortalViews.StaffDemandView::postalCode))
                .toList();
    }

    @PreAuthorize("hasRole('STAFF')")
    @Transactional
    public UUID addPracticeContact(UUID requestId, ContactCommand command) {
        SearchRequest request = searchRequests.findByIdForUpdate(requestId)
                .orElseThrow(() -> new PortalException("Die Suchanfrage wurde nicht gefunden."));
        if (request.getServiceTier() != ServiceTier.PERSONAL_25) {
            throw new PortalException("Praxiskontakte gehören ausschließlich zur persönlichen Suche.");
        }
        Instant contactedAt = command.contactedAt().atZone(AppConfig.BUSINESS_TIME_ZONE).toInstant();
        if (contactedAt.isAfter(Instant.now(clock))) {
            throw new PortalException("Der Kontaktzeitpunkt darf nicht in der Zukunft liegen.");
        }
        PracticeContact contact = new PracticeContact(
                request, null, command.practiceName(), contactedAt,
                command.channel(), command.response(), command.note(), currentActor.username());
        if (request.getPersonalSearchStatus() == PersonalSearchStatus.NEW) {
            request.setPersonalSearchStatus(PersonalSearchStatus.IN_PROGRESS);
        }
        return contacts.save(contact).getId();
    }

    private PortalViews.BookingReceipt existingReceipt(AppointmentOffer offer) {
        Booking booking = bookings.findByAppointmentOffer_Id(offer.getId())
                .orElseThrow(() -> new PortalException("Die bestätigte Buchung ist noch nicht verfügbar."));
        PortalFee fee = fees.findByBooking_Id(booking.getId())
                .orElseThrow(() -> new PortalException("Die bestätigte Portalgebühr ist noch nicht verfügbar."));
        return new PortalViews.BookingReceipt(booking.getId(), fee.getId(), fee.getAmountCents(), fee.getStatus());
    }

    private void assertPatientOwns(AppointmentOffer offer, String username) {
        if (!offer.getSearchRequest().getPatient().getUsername().equals(username)) {
            throw new PortalException("Dieses Angebot gehört zu einem anderen Patientenkonto.");
        }
    }

    private PracticeAppointment ownedPracticeAppointmentForUpdate(UUID appointmentId) {
        UUID practiceId = practiceAccess.requirePracticeId();
        findPracticeForUpdate(practiceId);
        PracticeAppointment appointment = practiceAppointments.findByIdForUpdate(appointmentId)
                .orElseThrow(() -> new PortalException("Der Bestandstermin wurde nicht gefunden."));
        if (!appointment.getPractice().getId().equals(practiceId)) {
            throw new PortalException("Dieser Bestandstermin gehört zu einer anderen Praxis.");
        }
        return appointment;
    }

    private Practice findPracticeForUpdate(UUID practiceId) {
        return practices.findByIdForUpdate(practiceId)
                .orElseThrow(() -> new PortalException("Die Praxis wurde nicht gefunden."));
    }

    private void requireFuturePracticeAppointment(LocalDateTime startsAt) {
        if (!startsAt.isAfter(LocalDateTime.now(clock))) {
            throw new PortalException("Ein Bestandstermin muss in der Zukunft liegen.");
        }
    }

    private void expireLockedOffer(AppointmentOffer offer, AppointmentSlot slot,
                                   SearchRequest request, Instant now) {
        offer.expire(now);
        if (slot.getStatus() == SlotStatus.OFFERED) {
            releaseSlotAfterUnsuccessfulOffer(slot);
        }
        if (request.getStatus() == SearchRequestStatus.OFFERED) {
            request.reopenAfterUnsuccessfulOffer();
        }
    }

    private void releaseSlotAfterUnsuccessfulOffer(AppointmentSlot slot) {
        slot.releaseAfterUnsuccessfulOffer();
        if (slot.getStatus() == SlotStatus.CANCELLED) {
            try {
                calendarGateway.cancel(slot.getId(), "Beendetes Regelkontingent");
            } catch (IllegalArgumentException ignoredAfterRestart) {
                // The local demo calendar is process-local; the database remains authoritative.
            }
        }
    }

    private boolean matches(AppointmentSlot slot, SearchRequest request) {
        if (slot.getStatus() != SlotStatus.AVAILABLE || request.getStatus() != SearchRequestStatus.OPEN) return false;
        if (!slot.getStartAt().isAfter(LocalDateTime.now(clock))) return false;
        if (slot.getSpecialty() != request.getSpecialty()
                || slot.getAppointmentType() != request.getAppointmentType()
                || !slot.getAcceptedBillingTypes().contains(request.getBillingType())) return false;
        if (request.isNewPatient() && !slot.isAcceptsNewPatients()) return false;
        if (request.getTreatmentLanguage() != null
                && !slot.getPractice().getTreatmentLanguages().contains(request.getTreatmentLanguage())) return false;
        if (!geoService.isWithinRadius(
                request.getPostalCode(), slotPostalCode(slot), request.getRadiusKm())) return false;
        if (!request.isAvailableFor(slot.getStartAt(), slot.getDurationMinutes())) return false;
        if (request.getNeededBy() != null && slot.getStartAt().toLocalDate().isAfter(request.getNeededBy())) return false;
        long hoursUntilSlot = ChronoUnit.HOURS.between(LocalDateTime.now(clock), slot.getStartAt());
        return hoursUntilSlot >= 48 || request.isShortNotice();
    }

    private PortalViews.PatientRequestView toPatientRequestView(SearchRequest request) {
        return new PortalViews.PatientRequestView(
                request.getId(), request.getSpecialty(), request.getAppointmentType(), request.getLocationText(),
                request.getPostalCode(), request.getRadiusKm(), List.copyOf(request.getAvailabilityWindows()),
                request.getAvailabilityMode(), request.getDateRangeAvailability(),
                request.isShortNotice(), request.isNewPatient(), request.getTreatmentLanguage(),
                request.getBillingType(), request.getServiceTier(),
                request.getNeededBy(), request.getStatus(), local(request.getCreatedAt()));
    }

    private PortalViews.PatientOfferView toPatientOfferView(AppointmentOffer offer) {
        AppointmentSlot slot = offer.getAppointmentSlot();
        SearchRequest request = offer.getSearchRequest();
        return new PortalViews.PatientOfferView(
                offer.getId(), request.getId(), slot.getPractice().getName(), slotAddress(slot),
                slot.getSpecialty(), slot.getAppointmentType(), slot.getStartAt(), slot.getDurationMinutes(),
                Set.copyOf(offer.getOfferedTreatmentLanguages()), request.getTreatmentLanguage(),
                request.getBillingType(), request.getServiceTier().getFeeCents(),
                slot.getTreatmentCostInformation(), local(offer.getExpiresAt()), offer.getStatus(),
                resourceId(slot.getLocation()), slotLocationName(slot),
                resourceName(slot.getDoctor()), resourceName(slot.getRoom()));
    }

    private PortalViews.PatientAvailabilityView toPatientAvailabilityView(
            AppointmentSlot slot, SearchRequest request) {
        double distance = geoService.distanceInKilometers(
                request.getPostalCode(), slotPostalCode(slot));
        return new PortalViews.PatientAvailabilityView(
                slot.getId(), request.getId(), slot.getPractice().getName(),
                slotAddress(slot), slot.getSpecialty(), slot.getAppointmentType(),
                slot.getStartAt(), slot.getDurationMinutes(), Set.copyOf(slot.getAcceptedBillingTypes()),
                slot.isAcceptsNewPatients(), Set.copyOf(slot.getPractice().getTreatmentLanguages()),
                request.getTreatmentLanguage(), request.getBillingType(), roundDistance(distance),
                request.getServiceTier().getFeeCents(), slot.getTreatmentCostInformation(),
                resourceId(slot.getLocation()), slotLocationName(slot),
                resourceName(slot.getDoctor()), resourceName(slot.getRoom()));
    }

    private PortalViews.PatientBookingView toPatientBookingView(Booking booking) {
        PortalFee fee = fees.findByBooking_Id(booking.getId())
                .orElseThrow(() -> new PortalException("Zur Buchung fehlt die Portalgebühr."));
        AppointmentSlot slot = booking.getAppointmentSlot();
        return new PortalViews.PatientBookingView(
                booking.getId(), booking.getSearchRequest().getId(), booking.getAppointmentOffer().getId(),
                slot.getPractice().getName(), slotAddress(slot), slot.getAppointmentType(),
                slot.getStartAt(), slot.getDurationMinutes(),
                Set.copyOf(booking.getAppointmentOffer().getOfferedTreatmentLanguages()),
                booking.getSearchRequest().getTreatmentLanguage(), booking.getStatus(), fee.getAmountCents(),
                fee.getStatus(), fee.getProviderReference(),
                resourceId(slot.getLocation()), slotLocationName(slot),
                resourceName(slot.getDoctor()), resourceName(slot.getRoom()));
    }

    private PortalViews.PracticeProfileView toPracticeProfileView(Practice practice) {
        return new PortalViews.PracticeProfileView(
                practice.getId(), practice.getName(), Set.copyOf(practice.getTreatmentLanguages()));
    }

    private PortalViews.PracticeResourcesView toPracticeResourcesView(UUID practiceId) {
        List<PortalViews.PracticeLocationView> locations = practiceLocations
                .findByPractice_IdOrderByPrimaryLocationDescNameAsc(practiceId).stream()
                .map(location -> new PortalViews.PracticeLocationView(
                        location.getId(), location.getName(), location.getStreet(),
                        location.getPostalCode(), location.getCity(),
                        location.isPrimaryLocation(), location.isActive()))
                .toList();
        List<PortalViews.PracticeDoctorView> doctors = practiceDoctors
                .findByPractice_IdOrderByDisplayNameAsc(practiceId).stream()
                .map(doctor -> new PortalViews.PracticeDoctorView(
                        doctor.getId(), doctor.getDisplayName(), doctor.isActive()))
                .toList();
        List<PortalViews.PracticeRoomView> rooms = practiceRooms
                .findByPractice_IdOrderByLocation_NameAscNameAsc(practiceId).stream()
                .map(room -> new PortalViews.PracticeRoomView(
                        room.getId(), room.getName(), room.getLocation().getId(),
                        room.getLocation().getName(), room.isActive()))
                .toList();
        return new PortalViews.PracticeResourcesView(locations, doctors, rooms);
    }

    private PortalViews.PracticeAppointmentView toPracticeAppointmentView(PracticeAppointment appointment) {
        AppointmentSlot releasedSlot = appointment.getReleasedSlot();
        return new PortalViews.PracticeAppointmentView(
                appointment.getId(),
                appointment.getPatientReference(),
                appointment.getSpecialty(),
                appointment.getAppointmentType(),
                appointment.getStartsAt(),
                appointment.getDurationMinutes(),
                appointment.getStatus(),
                releasedSlot == null ? null : releasedSlot.getId(),
                releasedSlot == null ? null : releasedSlot.getStatus(),
                resourceId(appointment.getLocation()), resourceName(appointment.getLocation()),
                resourceId(appointment.getDoctor()), resourceName(appointment.getDoctor()),
                resourceId(appointment.getRoom()), resourceName(appointment.getRoom()));
    }

    private PortalViews.RecurringSlotQuotaView toRecurringSlotQuotaView(RecurringSlotQuota quota) {
        return new PortalViews.RecurringSlotQuotaView(
                quota.getId(),
                quota.getSpecialty(),
                quota.getAppointmentType(),
                quota.getWeekday(),
                quota.getFirstStartTime(),
                quota.getDurationMinutes(),
                quota.getSlotsPerOccurrence(),
                quota.getValidFrom(),
                quota.getValidUntil(),
                Set.copyOf(quota.getAcceptedBillingTypes()),
                quota.isAcceptsNewPatients(),
                quota.getTreatmentCostInformation(),
                quota.getStatus(),
                quota.getGeneratedSlotCount(),
                quota.getSkippedSlotCount(),
                quota.getCreatedAt(),
                resourceId(quota.getLocation()), resourceName(quota.getLocation()),
                resourceId(quota.getDoctor()), resourceName(quota.getDoctor()),
                resourceId(quota.getRoom()), resourceName(quota.getRoom()));
    }

    private PortalViews.PracticeSlotView toPracticeSlotView(AppointmentSlot slot) {
        AppointmentOffer activeOffer = offers.findByAppointmentSlot_IdAndStatus(slot.getId(), OfferStatus.PENDING).orElse(null);
        Booking booking = bookings.findByAppointmentSlot_Id(slot.getId()).orElse(null);
        return new PortalViews.PracticeSlotView(
                slot.getId(), slot.getSpecialty(), slot.getAppointmentType(), slot.getStartAt(),
                slot.getDurationMinutes(), Set.copyOf(slot.getAcceptedBillingTypes()), slot.isAcceptsNewPatients(),
                slot.getTreatmentCostInformation(), slot.getStatus(), calendarGateway.sourceLabel(),
                activeOffer == null ? null : activeOffer.getId(), activeOffer == null ? null : activeOffer.getStatus(),
                booking == null ? null : booking.getId(), booking == null ? null : booking.getStatus(),
                resourceId(slot.getLocation()), resourceName(slot.getLocation()),
                resourceId(slot.getDoctor()), resourceName(slot.getDoctor()),
                resourceId(slot.getRoom()), resourceName(slot.getRoom()));
    }

    private PortalViews.PracticeMatchView toPracticeMatchView(AppointmentSlot slot, SearchRequest request) {
        double distance = geoService.distanceInKilometers(request.getPostalCode(), slotPostalCode(slot));
        return new PortalViews.PracticeMatchView(
                request.getId(), request.getPatient().getDisplayName(), local(request.getCreatedAt()),
                request.getSpecialty(), request.getAppointmentType(), request.getPostalCode() + " " + request.getLocationText(),
                roundDistance(distance), List.copyOf(request.getAvailabilityWindows()), request.getAvailabilityMode(),
                request.getDateRangeAvailability(), request.isShortNotice(),
                request.isNewPatient(), request.getTreatmentLanguage(), request.getBillingType());
    }

    private PortalViews.StaffRequestView toStaffRequestView(SearchRequest request) {
        List<PortalViews.ContactView> contactViews = contacts.findBySearchRequest_IdOrderByContactedAtDesc(request.getId()).stream()
                .map(contact -> new PortalViews.ContactView(
                        contact.getId(), contact.getPracticeName(), local(contact.getContactedAt()),
                        contact.getChannel(), contact.getResponse(), contact.getNotes(), contact.getCreatedByUsername()))
                .toList();
        return new PortalViews.StaffRequestView(
                request.getId(), request.getPatient().getDisplayName(), request.getSpecialty(), request.getAppointmentType(),
                request.getPostalCode() + " " + request.getLocationText(), request.getRadiusKm(),
                List.copyOf(request.getAvailabilityWindows()), request.getAvailabilityMode(),
                request.getDateRangeAvailability(), request.getTreatmentLanguage(), request.getBillingType(),
                request.getNeededBy(), request.getPersonalSearchStatus(), request.getStatus(), local(request.getCreatedAt()), contactViews);
    }

    private SchedulingResources ensureDefaultResources(Practice practice) {
        PracticeLocation location = practiceLocations
                .findByPractice_IdAndActiveTrueOrderByPrimaryLocationDescNameAsc(practice.getId()).stream()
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
                .findByPractice_IdAndActiveTrueOrderByDisplayNameAsc(practice.getId()).stream()
                .filter(candidate -> candidate.getDisplayName().equalsIgnoreCase("Praxis-Team"))
                .findFirst()
                .orElseGet(() -> practiceDoctors.saveAndFlush(
                        new PracticeDoctor(practice, "Praxis-Team")));
        PracticeRoom room = practiceRooms.findByLocation_IdAndActiveTrueOrderByNameAsc(location.getId())
                .stream()
                .filter(candidate -> candidate.getName().equalsIgnoreCase("Behandlungsraum 1"))
                .findFirst()
                .orElseGet(() -> practiceRooms.saveAndFlush(
                        new PracticeRoom(practice, location, "Behandlungsraum 1")));
        return new SchedulingResources(location, doctor, room);
    }

    private SchedulingResources resolveSchedulingResources(
            Practice practice,
            UUID locationId,
            UUID doctorId,
            UUID roomId) {
        SchedulingResources defaults = ensureDefaultResources(practice);
        UUID practiceId = practice.getId();
        PracticeRoom requestedRoom = roomId == null
                ? null
                : practiceRooms.findByIdAndPractice_Id(roomId, practiceId)
                .filter(PracticeRoom::isActive)
                .orElseThrow(() -> new PortalException(
                        "Der ausgewählte Raum wurde nicht gefunden oder ist nicht aktiv."));
        PracticeLocation location;
        if (locationId != null) {
            location = practiceLocations.findByIdAndPractice_Id(locationId, practiceId)
                    .filter(PracticeLocation::isActive)
                    .orElseThrow(() -> new PortalException(
                            "Der ausgewählte Standort wurde nicht gefunden oder ist nicht aktiv."));
        } else if (requestedRoom != null) {
            location = requestedRoom.getLocation();
            if (!location.isActive()) {
                throw new PortalException(
                        "Der zum ausgewählten Raum gehörende Standort ist nicht aktiv.");
            }
        } else {
            location = defaults.location();
        }
        PracticeDoctor doctor = doctorId == null
                ? defaults.doctor()
                : practiceDoctors.findByIdAndPractice_Id(doctorId, practiceId)
                .filter(PracticeDoctor::isActive)
                .orElseThrow(() -> new PortalException(
                        "Der ausgewählte Arzt wurde nicht gefunden oder ist nicht aktiv."));
        PracticeRoom room;
        if (requestedRoom != null) {
            room = requestedRoom;
        } else {
            room = practiceRooms.findByLocation_IdAndActiveTrueOrderByNameAsc(location.getId())
                    .stream()
                    .findFirst()
                    .orElseThrow(() -> new PortalException(
                            "Am ausgewählten Standort ist noch kein aktiver Raum vorhanden."));
        }
        if (!room.getLocation().getId().equals(location.getId())) {
            throw new PortalException("Der ausgewählte Raum gehört nicht zum ausgewählten Standort.");
        }
        return new SchedulingResources(location, doctor, room);
    }

    private SchedulingResources resourcesForAppointment(PracticeAppointment appointment) {
        if (appointment.getLocation() != null
                && appointment.getDoctor() != null
                && appointment.getRoom() != null) {
            return new SchedulingResources(
                    appointment.getLocation(), appointment.getDoctor(), appointment.getRoom());
        }
        SchedulingResources resources = resolveSchedulingResources(
                appointment.getPractice(),
                appointment.getLocation() == null ? null : appointment.getLocation().getId(),
                appointment.getDoctor() == null ? null : appointment.getDoctor().getId(),
                appointment.getRoom() == null ? null : appointment.getRoom().getId());
        appointment.assignResources(resources.location(), resources.doctor(), resources.room());
        return resources;
    }

    private void assertNoSchedulingConflict(
            Practice practice,
            SchedulingResources resources,
            LocalDateTime startsAt,
            int durationMinutes,
            UUID ignoredAppointmentId,
            UUID ignoredSlotId) {
        TimeRange requested = TimeRange.of(startsAt, durationMinutes);
        LocalDateTime queryFrom = startsAt.minusDays(1);
        LocalDateTime queryUntil = requested.endAt().plusDays(1);
        SchedulingConflictSources existing = schedulingConflictSources(practice.getId(), queryFrom, queryUntil, true);
        if (hasSchedulingConflict(resources, requested, existing, ignoredAppointmentId, ignoredSlotId)) {
            throw new PortalException(
                    "Der ausgewählte Arzt oder Raum ist in diesem Zeitraum bereits belegt.");
        }
    }

    private boolean hasSchedulingConflict(
            SchedulingResources resources,
            TimeRange requested,
            SchedulingConflictSources existing,
            UUID ignoredAppointmentId,
            UUID ignoredSlotId) {
        return existing.slots().stream()
                .filter(slot -> slot.getStatus() != SlotStatus.CANCELLED)
                .filter(slot -> ignoredSlotId == null || !ignoredSlotId.equals(slot.getId()))
                .filter(slot -> schedulingResourcesConflict(
                        resources, slot.getLocation(), slot.getDoctor(), slot.getRoom()))
                .anyMatch(slot -> requested.overlaps(
                        TimeRange.of(slot.getStartAt(), slot.getDurationMinutes())))
                || existing.practiceAppointments().stream()
                .filter(appointment -> appointment.getStatus() == PracticeAppointmentStatus.SCHEDULED)
                .filter(appointment -> ignoredAppointmentId == null
                        || !ignoredAppointmentId.equals(appointment.getId()))
                .filter(appointment -> schedulingResourcesConflict(
                        resources,
                        appointment.getLocation(),
                        appointment.getDoctor(),
                        appointment.getRoom()))
                .anyMatch(appointment -> requested.overlaps(
                        TimeRange.of(appointment.getStartsAt(), appointment.getDurationMinutes())));
    }

    private boolean schedulingResourcesConflict(
            SchedulingResources requested,
            PracticeLocation existingLocation,
            PracticeDoctor existingDoctor,
            PracticeRoom existingRoom) {
        if (requested.location() == null || requested.doctor() == null || requested.room() == null
                || existingLocation == null || existingDoctor == null || existingRoom == null) {
            return true;
        }
        return requested.doctor().getId().equals(existingDoctor.getId())
                || requested.room().getId().equals(existingRoom.getId());
    }

    private String slotAddress(AppointmentSlot slot) {
        return slot.getLocation() == null
                ? slot.getPractice().getFullAddress()
                : slot.getLocation().getFullAddress();
    }

    private String slotPostalCode(AppointmentSlot slot) {
        return slot.getLocation() == null
                ? slot.getPractice().getPostalCode()
                : slot.getLocation().getPostalCode();
    }

    private String slotLocationName(AppointmentSlot slot) {
        return slot.getLocation() == null
                ? slot.getPractice().getName()
                : slot.getLocation().getName();
    }

    private UUID resourceId(PracticeLocation resource) {
        return resource == null ? null : resource.getId();
    }

    private UUID resourceId(PracticeDoctor resource) {
        return resource == null ? null : resource.getId();
    }

    private UUID resourceId(PracticeRoom resource) {
        return resource == null ? null : resource.getId();
    }

    private String resourceName(PracticeLocation resource) {
        return resource == null ? "" : resource.getName();
    }

    private String resourceName(PracticeDoctor resource) {
        return resource == null ? "" : resource.getDisplayName();
    }

    private String resourceName(PracticeRoom resource) {
        return resource == null ? "" : resource.getName();
    }

    private void validateSearchAvailability(SearchRequestCommand command) {
        LocalDateTime now = LocalDateTime.now(clock);
        DateRangeAvailability range = command.dateRangeAvailability();
        if (range == null) {
            boolean containsExpiredWindow = command.availabilityWindows().stream()
                    .anyMatch(window -> !window.getEnd().isAfter(now));
            if (containsExpiredWindow) {
                throw new PortalException("Zeitfenster müssen zumindest teilweise in der Zukunft liegen.");
            }
            return;
        }

        LocalDate today = LocalDate.now(clock);
        if (range.dateFrom().isBefore(today)) {
            throw new PortalException("Der gewünschte Zeitraum darf nicht in der Vergangenheit beginnen.");
        }

        LocalDate effectiveDateTo = range.dateTo();
        if (command.neededBy() != null) {
            if (command.neededBy().isBefore(range.dateFrom())) {
                throw new PortalException("Der späteste Termin darf nicht vor dem Beginn des Zeitraums liegen.");
            }
            if (command.neededBy().isBefore(effectiveDateTo)) {
                effectiveDateTo = command.neededBy();
            }
        }

        LocalDate finalDateTo = effectiveDateTo;
        boolean hasFutureWindow = range.dateFrom().datesUntil(finalDateTo.plusDays(1))
                .filter(date -> range.weekdays().contains(date.getDayOfWeek()))
                .anyMatch(date -> date.atTime(range.timeTo()).isAfter(now));
        if (!hasFutureWindow) {
            throw new PortalException(
                    "Der Zeitraum enthält kein zukünftiges Zeitfenster an den gewählten Wochentagen.");
        }
    }

    private LocalDateTime local(Instant instant) {
        return LocalDateTime.ofInstant(instant, AppConfig.BUSINESS_TIME_ZONE);
    }

    private double roundDistance(double value) {
        return Double.isFinite(value) ? Math.round(value * 10.0) / 10.0 : value;
    }

    private String defaultTreatmentCostText(Set<BillingType> acceptedTypes) {
        if (acceptedTypes.equals(Set.of(BillingType.STATUTORY))) {
            return "Kassenleistung; mögliche Zusatzleistungen werden von der Praxis separat erläutert.";
        }
        if (acceptedTypes.contains(BillingType.SELF_PAY)) {
            return "Behandlungskosten nach GOÄ; die Praxis informiert separat über den voraussichtlichen Betrag.";
        }
        return "Behandlungskosten nach Versicherungsstatus; nicht in der Portalgebühr enthalten.";
    }

    private RecurringSlotQuotaReceipt recurringQuotaReceipt(
            RecurringSlotQuota quota, boolean alreadyExisted) {
        return new RecurringSlotQuotaReceipt(
                quota.getId(), quota.getGeneratedSlotCount(), quota.getSkippedSlotCount(), alreadyExisted);
    }

    private List<RecurringCandidate> validatedRecurringCandidates(RecurringSlotQuotaCommand command) {
        LocalDate today = LocalDate.now(clock);
        if (command.validFrom().isBefore(today)) {
            throw new PortalException("Ein Regelkontingent darf nicht in der Vergangenheit beginnen.");
        }
        LocalDate firstOccurrence = command.validFrom()
                .with(TemporalAdjusters.nextOrSame(command.weekday()));
        if (firstOccurrence.isAfter(command.validUntil())) {
            throw new PortalException("Der Zeitraum enthält keinen Termin am gewählten Wochentag.");
        }
        return recurringCandidates(command, firstOccurrence, LocalDateTime.now(clock));
    }

    private Map<LocalDateTime, RecurringSlotConflictDecision> recurringConflictDecisions(
            List<RecurringSlotConflictDecision> decisions,
            List<RecurringCandidate> candidates) {
        Set<LocalDateTime> candidateStarts = candidates.stream()
                .map(RecurringCandidate::startAt)
                .collect(Collectors.toUnmodifiableSet());
        Map<LocalDateTime, RecurringSlotConflictDecision> byStart = new HashMap<>();
        for (RecurringSlotConflictDecision decision : decisions) {
            Objects.requireNonNull(decision, "conflictDecision");
            if (!candidateStarts.contains(decision.recurringStartsAt())) {
                throw new PortalException(
                        "Eine Konfliktentscheidung gehört nicht zu diesem Regelkontingent.");
            }
            if (byStart.putIfAbsent(decision.recurringStartsAt(), decision) != null) {
                throw new PortalException(
                        "Für einen Regeltermin darf nur eine Konfliktentscheidung übermittelt werden.");
            }
        }
        return Map.copyOf(byStart);
    }

    private SchedulingConflictSources recurringConflictSources(
            UUID practiceId,
            RecurringSlotQuotaCommand command,
            boolean forUpdate) {
        LocalDateTime queryFrom = command.validFrom().atStartOfDay().minusDays(1);
        LocalDateTime queryUntil = command.validUntil().plusDays(2).atStartOfDay();
        return schedulingConflictSources(practiceId, queryFrom, queryUntil, forUpdate);
    }

    private SchedulingConflictSources schedulingConflictSources(
            UUID practiceId,
            LocalDateTime queryFrom,
            LocalDateTime queryUntil,
            boolean forUpdate) {
        List<AppointmentSlot> existingSlots = forUpdate
                ? slots.findByPracticeIdAndStartAtRangeForUpdate(practiceId, queryFrom, queryUntil)
                : slots.findByPracticeIdAndStartAtRange(practiceId, queryFrom, queryUntil);
        List<PracticeAppointment> existingAppointments = practiceAppointments
                .findByPracticeIdAndStartsAtRange(practiceId, queryFrom, queryUntil);
        return new SchedulingConflictSources(existingSlots, existingAppointments);
    }

    private CandidateConflict recurringConflict(
            RecurringCandidate candidate,
            SchedulingConflictSources sources,
            SchedulingResources resources) {
        TimeRange candidateRange = new TimeRange(candidate.startAt(), candidate.endAt());
        List<ExistingRecurringConflict> conflicts = new ArrayList<>();

        sources.slots().stream()
                .filter(slot -> slot.getStatus() != SlotStatus.CANCELLED)
                .filter(slot -> schedulingResourcesConflict(
                        resources, slot.getLocation(), slot.getDoctor(), slot.getRoom()))
                .filter(slot -> candidateRange.overlaps(
                        TimeRange.of(slot.getStartAt(), slot.getDurationMinutes())))
                .map(this::recurringSlotConflict)
                .forEach(conflicts::add);
        sources.practiceAppointments().stream()
                .filter(appointment -> appointment.getStatus() == PracticeAppointmentStatus.SCHEDULED)
                .filter(appointment -> schedulingResourcesConflict(
                        resources, appointment.getLocation(), appointment.getDoctor(), appointment.getRoom()))
                .filter(appointment -> candidateRange.overlaps(
                        TimeRange.of(appointment.getStartsAt(), appointment.getDurationMinutes())))
                .map(appointment -> new ExistingRecurringConflict(
                        appointment.getId(),
                        RecurringSlotConflictKind.CONFIRMED_PRACTICE_APPOINTMENT,
                        appointment.getStartsAt(),
                        appointment.getDurationMinutes(),
                        appointment.getPatientReference(),
                        false,
                        null))
                .forEach(conflicts::add);
        conflicts.sort(Comparator.comparing(ExistingRecurringConflict::startsAt)
                .thenComparing(conflict -> conflict.kind().ordinal())
                .thenComparing(ExistingRecurringConflict::id));
        return new CandidateConflict(candidate, List.copyOf(conflicts));
    }

    private ExistingRecurringConflict recurringSlotConflict(AppointmentSlot slot) {
        RecurringSlotConflictKind kind;
        boolean deletable = false;
        if (slot.getStatus() == SlotStatus.OFFERED) {
            kind = RecurringSlotConflictKind.OFFERED_SLOT;
        } else if (slot.getStatus() == SlotStatus.BOOKED) {
            kind = RecurringSlotConflictKind.BOOKED_SLOT;
        } else if (slot.getRecurringQuota() != null) {
            kind = RecurringSlotConflictKind.RECURRING_SLOT;
        } else {
            kind = RecurringSlotConflictKind.FREE_SINGLE_SLOT;
            deletable = true;
        }
        return new ExistingRecurringConflict(
                slot.getId(), kind, slot.getStartAt(), slot.getDurationMinutes(), "", deletable, slot);
    }

    private RecurringSlotConflictView toRecurringSlotConflictView(CandidateConflict conflict) {
        List<RecurringSlotConflictItemView> existingConflicts = conflict.items().stream()
                .map(item -> new RecurringSlotConflictItemView(
                        item.id(),
                        item.kind(),
                        item.startsAt(),
                        item.durationMinutes(),
                        item.patientReference(),
                        item.deletable()))
                .toList();
        return new RecurringSlotConflictView(
                conflict.candidate().startAt(),
                conflict.candidate().durationMinutes(),
                existingConflicts,
                conflict.replacementAllowed());
    }

    private List<RecurringCandidate> recurringCandidates(
            RecurringSlotQuotaCommand command,
            LocalDate firstOccurrence,
            LocalDateTime now) {
        List<RecurringCandidate> candidates = new ArrayList<>();
        int sequence = 0;
        for (LocalDate date = firstOccurrence;
             !date.isAfter(command.validUntil());
             date = date.plusWeeks(1)) {
            for (int slotIndex = 0; slotIndex < command.slotsPerOccurrence(); slotIndex++) {
                LocalDateTime startAt = date.atTime(command.firstStartTime())
                        .plusMinutes((long) slotIndex * command.durationMinutes());
                LocalDateTime endAt = startAt.plusMinutes(command.durationMinutes());
                if (!startAt.isAfter(now)) {
                    throw new PortalException("Alle Termine eines Regelkontingents müssen in der Zukunft liegen.");
                }
                validateUnambiguousBusinessTime(startAt, endAt);
                candidates.add(new RecurringCandidate(++sequence, startAt, endAt));
            }
        }
        return candidates;
    }

    private void validateUnambiguousBusinessTime(LocalDateTime startAt, LocalDateTime endAt) {
        if (!isUnambiguousBusinessTime(startAt, endAt)) {
            throw new PortalException(
                    "Das Regelkontingent berührt eine Zeitumstellung. Bitte wählen Sie eine andere Uhrzeit.");
        }
    }

    private boolean isUnambiguousBusinessTime(LocalDateTime startAt, LocalDateTime endAt) {
        var rules = AppConfig.BUSINESS_TIME_ZONE.getRules();
        List<ZoneOffset> startOffsets = rules.getValidOffsets(startAt);
        List<ZoneOffset> endOffsets = rules.getValidOffsets(endAt);
        return startOffsets.size() == 1 && endOffsets.size() == 1 && startOffsets.getFirst().equals(endOffsets.getFirst());
    }

    private record StaffDemandKey(
            Specialty specialty, AppointmentType appointmentType, String postalCode) {
    }

    private record SchedulingResources(
            PracticeLocation location,
            PracticeDoctor doctor,
            PracticeRoom room) {

        private SchedulingResources {
            Objects.requireNonNull(location, "location");
            Objects.requireNonNull(doctor, "doctor");
            Objects.requireNonNull(room, "room");
        }
    }

    private record CsvResourceIds(UUID locationId, UUID doctorId, UUID roomId) {
    }

    private record CsvSlotPlan(RowResult result, SlotCommand command, SchedulingResources resources) {
        private CsvSlotPlan(InputRow input, Status status, Issue issue) {
            this(new RowResult(input, status, issue), null, null);
        }
    }

    private record RecurringCandidate(int sequence, LocalDateTime startAt, LocalDateTime endAt) {

        private int durationMinutes() {
            return Math.toIntExact(Duration.between(startAt, endAt).toMinutes());
        }
    }

    private record SchedulingConflictSources(
            List<AppointmentSlot> slots,
            List<PracticeAppointment> practiceAppointments) {

        private SchedulingConflictSources {
            slots = List.copyOf(slots);
            practiceAppointments = List.copyOf(practiceAppointments);
        }
    }

    private record ExistingRecurringConflict(
            UUID id,
            RecurringSlotConflictKind kind,
            LocalDateTime startsAt,
            int durationMinutes,
            String patientReference,
            boolean deletable,
            AppointmentSlot slot) {
    }

    private record CandidateConflict(
            RecurringCandidate candidate,
            List<ExistingRecurringConflict> items) {

        private CandidateConflict {
            items = List.copyOf(items);
        }

        private boolean isEmpty() {
            return items.isEmpty();
        }

        private boolean replacementAllowed() {
            return !items.isEmpty() && items.stream().allMatch(ExistingRecurringConflict::deletable);
        }

        private Set<UUID> deletableSlotIds() {
            return items.stream()
                    .filter(ExistingRecurringConflict::deletable)
                    .map(ExistingRecurringConflict::id)
                    .collect(Collectors.toUnmodifiableSet());
        }
    }

    private record TimeRange(LocalDateTime startAt, LocalDateTime endAt) {

        private TimeRange {
            if (!endAt.isAfter(startAt)) {
                throw new IllegalArgumentException("endAt must be after startAt");
            }
        }

        private static TimeRange of(LocalDateTime startAt, int durationMinutes) {
            return new TimeRange(startAt, startAt.plusMinutes(durationMinutes));
        }

        private boolean overlaps(TimeRange other) {
            return startAt.isBefore(other.endAt) && endAt.isAfter(other.startAt);
        }
    }
}
