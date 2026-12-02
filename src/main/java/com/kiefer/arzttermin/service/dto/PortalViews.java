package com.kiefer.arzttermin.service.dto;

import com.kiefer.arzttermin.domain.*;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public final class PortalViews {

    private PortalViews() {
    }

    public record PatientProfileView(
            String displayName, String postalCode, String city) {
    }

    public record PatientRequestView(
            UUID id, Specialty specialty, AppointmentType appointmentType, String city, String postalCode,
            int radiusKm, List<AvailabilityWindow> windows, AvailabilityMode availabilityMode,
            DateRangeAvailability dateRangeAvailability, boolean shortNotice, boolean newPatient,
            SupportedLanguage treatmentLanguage, BillingType billingType, ServiceTier serviceTier, LocalDate neededBy,
            SearchRequestStatus status, LocalDateTime createdAt) {
    }

    public record PatientAvailabilityView(
            UUID slotId, UUID requestId, String practiceName, String practiceAddress,
            Specialty specialty, AppointmentType appointmentType, LocalDateTime startsAt,
            int durationMinutes, Set<BillingType> acceptedBillingTypes, boolean acceptsNewPatients,
            Set<SupportedLanguage> practiceTreatmentLanguages, SupportedLanguage requestedTreatmentLanguage,
            BillingType requestedBillingType, double distanceKm, int portalFeeCents,
            String treatmentCostInformation,
            UUID locationId, String locationName, String doctorName, String roomName) {
    }

    public record PatientOfferView(
            UUID id, UUID requestId, String practiceName, String practiceAddress,
            Specialty specialty, AppointmentType appointmentType, LocalDateTime startsAt, int durationMinutes,
            Set<SupportedLanguage> practiceTreatmentLanguages, SupportedLanguage requestedTreatmentLanguage,
            BillingType billingType, int portalFeeCents, String treatmentCostInformation,
            LocalDateTime expiresAt, OfferStatus status,
            UUID locationId, String locationName, String doctorName, String roomName) {
    }

    public record PatientBookingView(
            UUID id, UUID requestId, UUID offerId, String practiceName, String practiceAddress,
            AppointmentType appointmentType, LocalDateTime startsAt, int durationMinutes,
            Set<SupportedLanguage> practiceTreatmentLanguages, SupportedLanguage requestedTreatmentLanguage,
            BookingStatus status, int portalFeeCents, FeeStatus feeStatus, String paymentReference,
            UUID locationId, String locationName, String doctorName, String roomName) {
    }

    public record PracticeProfileView(
            UUID id, String name, Set<SupportedLanguage> treatmentLanguages) {
    }

    public record PracticeResourcesView(
            List<PracticeLocationView> locations,
            List<PracticeDoctorView> doctors,
            List<PracticeRoomView> rooms) {
    }

    public record PracticeLocationView(
            UUID id, String name, String street, String postalCode, String city,
            boolean primaryLocation, boolean active) {
    }

    public record PracticeDoctorView(
            UUID id, String displayName, boolean active) {
    }

    public record PracticeRoomView(
            UUID id, String name, UUID locationId, String locationName, boolean active) {
    }

    /** Aggregate only: intentionally exposes no request or patient identifiers. */
    public record PracticeDemandView(
            int availableSlotCount, long matchingPatientCount) {
    }

    public record PracticeSlotView(
            UUID id, Specialty specialty, AppointmentType appointmentType, LocalDateTime startsAt,
            int durationMinutes, Set<BillingType> acceptedBillingTypes, boolean acceptsNewPatients,
            String treatmentCostInformation, SlotStatus status, String calendarSourceLabel,
            UUID activeOfferId, OfferStatus activeOfferStatus, UUID bookingId, BookingStatus bookingStatus,
            UUID locationId, String locationName, UUID doctorId, String doctorName,
            UUID roomId, String roomName) {
    }

    public record PracticeAppointmentView(
            UUID id, String patientReference, Specialty specialty, AppointmentType appointmentType,
            LocalDateTime startsAt, int durationMinutes, PracticeAppointmentStatus status,
            UUID releasedSlotId, SlotStatus releasedSlotStatus,
            UUID locationId, String locationName, UUID doctorId, String doctorName,
            UUID roomId, String roomName) {
    }

    public record RecurringSlotQuotaView(
            UUID id, Specialty specialty, AppointmentType appointmentType,
            DayOfWeek weekday, LocalTime firstStartTime,
            int durationMinutes, int slotsPerOccurrence,
            LocalDate validFrom, LocalDate validUntil,
            Set<BillingType> acceptedBillingTypes, boolean acceptsNewPatients,
            String treatmentCostInformation, RecurringSlotQuotaStatus status,
            int generatedSlotCount, int skippedConflictCount, Instant createdAt,
            UUID locationId, String locationName, UUID doctorId, String doctorName,
            UUID roomId, String roomName) {

        public RecurringSlotQuotaView(
                UUID id, Specialty specialty, AppointmentType appointmentType,
                DayOfWeek weekday, LocalTime firstStartTime,
                int durationMinutes, int slotsPerOccurrence,
                LocalDate validFrom, LocalDate validUntil,
                Set<BillingType> acceptedBillingTypes, boolean acceptsNewPatients,
                String treatmentCostInformation, RecurringSlotQuotaStatus status,
                int generatedSlotCount, int skippedConflictCount, Instant createdAt) {
            this(id, specialty, appointmentType, weekday, firstStartTime,
                    durationMinutes, slotsPerOccurrence, validFrom, validUntil,
                    acceptedBillingTypes, acceptsNewPatients, treatmentCostInformation,
                    status, generatedSlotCount, skippedConflictCount, createdAt,
                    null, "", null, "", null, "");
        }
    }

    /** Intentionally contains neither service tier nor portal fee. */
    public record PracticeMatchView(
            UUID requestId, String patientDisplayName, LocalDateTime createdAt,
            Specialty specialty, AppointmentType appointmentType, String location,
            double distanceKm, List<AvailabilityWindow> windows, AvailabilityMode availabilityMode,
            DateRangeAvailability dateRangeAvailability, boolean shortNotice,
            boolean newPatient, SupportedLanguage treatmentLanguage, BillingType billingType) {
    }

    public record StaffRequestView(
            UUID requestId, String patientDisplayName, Specialty specialty, AppointmentType appointmentType,
            String location, int radiusKm, List<AvailabilityWindow> windows, AvailabilityMode availabilityMode,
            DateRangeAvailability dateRangeAvailability, SupportedLanguage treatmentLanguage,
            BillingType billingType, LocalDate neededBy,
            PersonalSearchStatus personalSearchStatus, SearchRequestStatus requestStatus,
            LocalDateTime createdAt, List<ContactView> contacts) {
    }

    public record StaffDemandView(
            Specialty specialty, AppointmentType appointmentType, String postalCode, String location,
            long patientCount, long shortNoticePatientCount, LocalDateTime oldestRequestAt) {
    }

    public record ContactView(
            UUID id, String practiceName, LocalDateTime contactedAt, ContactChannel channel,
            ContactResponse response, String note, String recordedBy) {
    }

    public record BookingReceipt(UUID bookingId, UUID feeId, int amountCents, FeeStatus feeStatus) {
    }
}
