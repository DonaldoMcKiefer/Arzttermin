package com.kiefer.arzttermin.service;

import com.kiefer.arzttermin.config.DemoUserAccountDirectory;
import com.kiefer.arzttermin.config.PortalAccountPrincipal;
import com.kiefer.arzttermin.domain.PortalUserAccount;
import com.kiefer.arzttermin.domain.Practice;
import com.kiefer.arzttermin.domain.PracticeApplication;
import com.kiefer.arzttermin.domain.PracticeLocation;
import com.kiefer.arzttermin.domain.PracticeMembership;
import com.kiefer.arzttermin.location.PostalCodeGeoService;
import com.kiefer.arzttermin.repository.PatientProfileRepository;
import com.kiefer.arzttermin.repository.PortalUserAccountRepository;
import com.kiefer.arzttermin.repository.PracticeApplicationRepository;
import com.kiefer.arzttermin.repository.PracticeLocationRepository;
import com.kiefer.arzttermin.repository.PracticeMembershipRepository;
import com.kiefer.arzttermin.repository.PracticeRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.text.Normalizer;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

import static com.kiefer.arzttermin.domain.PracticeApplication.Status.APPROVED;
import static com.kiefer.arzttermin.domain.PracticeApplication.Status.EMAIL_UNCONFIRMED;
import static com.kiefer.arzttermin.domain.PracticeApplication.Status.PENDING_REVIEW;
import static com.kiefer.arzttermin.domain.PracticeMembership.Role.ADMIN;
import static com.kiefer.arzttermin.domain.PracticeMembership.Role.EMPLOYEE;

@Service
@Transactional
public class PracticeOnboardingService {

    private static final Duration CONFIRMATION_VALIDITY = Duration.ofHours(48);
    private static final Duration INVITATION_VALIDITY = Duration.ofHours(72);
    private static final Duration RESEND_INTERVAL = Duration.ofMinutes(2);
    private static final String PRIVACY_VERSION = "practice-pilot-2026-12";
    private static final Pattern EMAIL = Pattern.compile(
            "^[A-Z0-9.!#$%&'*+/=?^_`{|}~-]+@[A-Z0-9](?:[A-Z0-9-]{0,61}[A-Z0-9])?(?:\\.[A-Z0-9](?:[A-Z0-9-]{0,61}[A-Z0-9])?)+$",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern POSTAL_CODE = Pattern.compile("[0-9]{5}");
    private static final Pattern PHONE = Pattern.compile("[+0-9() ./-]{5,40}");
    private static final Pattern TOKEN = Pattern.compile("[A-Za-z0-9_-]{43}");
    private static final Set<PracticeApplication.Status> OPEN_STATUSES = Set.of(EMAIL_UNCONFIRMED, PENDING_REVIEW);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final PracticeApplicationRepository applications;
    private final PracticeMembershipRepository memberships;
    private final PracticeRepository practices;
    private final PracticeLocationRepository locations;
    private final PortalUserAccountRepository accounts;
    private final PatientProfileRepository patientProfiles;
    private final DemoUserAccountDirectory reservedAccounts;
    private final PracticeAccess practiceAccess;
    private final CurrentActor currentActor;
    private final PostalCodeGeoService geocoding;
    private final PasswordEncoder passwordEncoder;
    private final PracticeOnboardingMailer mailer;
    private final Clock clock;

    public PracticeOnboardingService(PracticeApplicationRepository applications,
                                     PracticeMembershipRepository memberships,
                                     PracticeRepository practices,
                                     PracticeLocationRepository locations,
                                     PortalUserAccountRepository accounts,
                                     PatientProfileRepository patientProfiles,
                                     DemoUserAccountDirectory reservedAccounts,
                                     PracticeAccess practiceAccess,
                                     CurrentActor currentActor,
                                     PostalCodeGeoService geocoding,
                                     PasswordEncoder passwordEncoder,
                                     PracticeOnboardingMailer mailer,
                                     Clock clock) {
        this.applications = applications;
        this.memberships = memberships;
        this.practices = practices;
        this.locations = locations;
        this.accounts = accounts;
        this.patientProfiles = patientProfiles;
        this.reservedAccounts = reservedAccounts;
        this.practiceAccess = practiceAccess;
        this.currentActor = currentActor;
        this.geocoding = geocoding;
        this.passwordEncoder = passwordEncoder;
        this.mailer = mailer;
        this.clock = clock;
    }

    public void apply(ApplicationCommand command) {
        ApplicationCommand form = validateApplication(command);
        Instant now = clock.instant();
        String fingerprint = fingerprint(form.practiceName(), form.street(), form.postalCode());
        Optional<PracticeApplication> approved = applications
                .findFirstByEmailAndPracticeFingerprintAndStatusOrderBySubmittedAtDesc(form.email(), fingerprint, APPROVED);
        if (approved.isPresent()) {
            resendPendingAdministrator(approved.get(), now);
            return;
        }
        if (!isEmailAvailable(form.email())) {
            return;
        }

        Optional<PracticeApplication> open = applications.findByEmailAndStatusIn(form.email(), OPEN_STATUSES);
        if (open.isPresent()) {
            PracticeApplication application = open.get();
            if (application.getStatus() != EMAIL_UNCONFIRMED || !canResend(application.getConfirmationSentAt(), now)) {
                return;
            }
            if (application.isConfirmationValidAt(now)) {
                if (application.getPracticeFingerprint().equals(fingerprint)) {
                    sendConfirmation(application, now);
                }
                return;
            }
            applications.delete(application);
            applications.flush();
        }

        PracticeApplication application = new PracticeApplication(form.practiceName(), form.street(),
                form.postalCode(), form.city(), form.practicePhone(), form.applicantName(), form.applicantRole(),
                form.email(), fingerprint, PRIVACY_VERSION, now);
        sendConfirmation(application, now);
    }

    public void confirmApplication(String token) {
        Instant now = clock.instant();
        PracticeApplication application = applications.findByConfirmationHash(checkedTokenHash(token))
                .filter(candidate -> candidate.isConfirmationValidAt(now))
                .orElseThrow(() -> new PracticeOnboardingException("invalid_link"));
        application.confirm(now);
    }

    @PreAuthorize("hasRole('STAFF')")
    @Transactional(readOnly = true)
    public List<ApplicationView> pendingApplications() {
        return applications.findByStatusOrderBySubmittedAtAsc(PENDING_REVIEW).stream()
                .map(application -> new ApplicationView(application.getId(), application.getPracticeName(),
                        application.getStreet(), application.getPostalCode(), application.getCity(),
                        application.getPracticePhone(), application.getApplicantName(), application.getApplicantRole(),
                        application.getEmail(), application.getSubmittedAt()))
                .toList();
    }

    @PreAuthorize("hasRole('STAFF')")
    public void approve(UUID id) {
        PracticeApplication application = pendingApplicationForUpdate(id);
        if (practices.findByPostalCode(application.getPostalCode()).stream().anyMatch(practice ->
                fingerprint(practice.getName(), practice.getStreet(), practice.getPostalCode())
                        .equals(application.getPracticeFingerprint()))) {
            throw new PracticeOnboardingException("duplicate_practice");
        }

        Instant now = clock.instant();
        PostalCodeGeoService.GeoPoint point = geocoding.resolve(application.getPostalCode())
                .orElse(new PostalCodeGeoService.GeoPoint(0, 0));
        Practice practice = practices.save(new Practice("practice." + UUID.randomUUID(), application.getPracticeName(),
                application.getStreet(), application.getPostalCode(), application.getCity(), application.getPracticePhone(),
                point.latitude(), point.longitude()));
        locations.save(new PracticeLocation(practice, "Hauptstandort", practice.getStreet(), practice.getPostalCode(),
                practice.getCity(), practice.getLatitude(), practice.getLongitude(), true));
        application.approve(practice, currentActor.username(), now);
        try {
            // The partial unique index also covers simultaneous reviews by different staff accounts.
            applications.flush();
        } catch (DataIntegrityViolationException duplicate) {
            throw new PracticeOnboardingException("duplicate_practice");
        }
        PortalUserAccount account = newInvitedAccount(application.getEmail(), now);
        sendInvite(new PracticeMembership(practice, account, ADMIN, application.getApplicantName()), now);
    }

    @PreAuthorize("hasRole('STAFF')")
    public void reject(UUID id) {
        PracticeApplication application = pendingApplicationForUpdate(id);
        application.reject(currentActor.username(), clock.instant());
        mailer.rejectApplication(application.getEmail(), application.getPracticeName());
    }

    @Transactional(readOnly = true)
    public boolean canManageEmployees() {
        return practiceAccess.isPracticeAdmin();
    }

    @PreAuthorize("hasRole('PRACTICE')")
    @Transactional(readOnly = true)
    public List<EmployeeView> listEmployees() {
        UUID practiceId = practiceAccess.requireAdminPracticeId();
        Instant now = clock.instant();
        return memberships.findByPractice_IdOrderByInvitedAtAsc(practiceId).stream()
                .map(membership -> new EmployeeView(membership.getId(), membership.getName(),
                        membership.getAccount().getUsername(), membership.isAdministrator(), status(membership, now)))
                .toList();
    }

    @PreAuthorize("hasRole('PRACTICE')")
    public void inviteEmployee(String emailAddress) {
        UUID practiceId = practiceAccess.requireAdminPracticeId();
        String email = validateEmail(emailAddress);
        Instant now = clock.instant();
        Optional<PracticeMembership> existing = memberships.findByEmailForUpdate(email);
        if (existing.isPresent()) {
            PracticeMembership employee = existing.get();
            if (!employee.getPractice().getId().equals(practiceId) || !canInviteEmployee(employee)) {
                throw new PracticeOnboardingException("email_unavailable");
            }
            resendEmployee(employee, now);
            return;
        }
        Practice practice = practices.getReferenceById(practiceId);
        PortalUserAccount account = newInvitedAccount(email, now);
        sendInvite(new PracticeMembership(practice, account, EMPLOYEE, ""), now);
    }

    @PreAuthorize("hasRole('PRACTICE')")
    public void revokeEmployee(UUID id) {
        PracticeMembership employee = employeeForUpdate(id);
        if (employee.isActive()) {
            employee.revoke(clock.instant());
        }
    }

    @PreAuthorize("hasRole('PRACTICE')")
    public void resendInvitation(UUID id) {
        PracticeMembership employee = employeeForUpdate(id);
        if (!canInviteEmployee(employee)) {
            throw new PracticeOnboardingException("employee_unavailable");
        }
        resendEmployee(employee, clock.instant());
    }

    @Transactional(readOnly = true)
    public InviteView inspectInvite(String token) {
        PracticeMembership membership = memberships.findByInvitationHash(checkedTokenHash(token))
                .filter(candidate -> candidate.hasValidInvitation(clock.instant()))
                .orElseThrow(() -> new PracticeOnboardingException("invalid_link"));
        return new InviteView(membership.getPractice().getName(), membership.getAccount().getUsername(), membership.getName());
    }

    public void acceptInvite(String token, String name, String password, String confirmation, boolean privacyAccepted) {
        String displayName = requiredText(name, 160, "invalid_name");
        validatePassword(password, confirmation);
        requirePrivacy(privacyAccepted);
        Instant now = clock.instant();
        PracticeMembership membership = memberships.findByInvitationHashForUpdate(checkedTokenHash(token))
                .filter(candidate -> candidate.hasValidInvitation(now))
                .orElseThrow(() -> new PracticeOnboardingException("invalid_link"));
        membership.accept(displayName, passwordEncoder.encode(password), PRIVACY_VERSION, now);
    }

    @Transactional(readOnly = true)
    public boolean canChangeOwnPassword() {
        return authenticatedNamedAccount()
                .flatMap(memberships::findByAccount_Username)
                .filter(this::currentlyAuthenticated)
                .isPresent();
    }

    @PreAuthorize("hasRole('PRACTICE')")
    public void changeOwnPassword(String current, String password, String confirmation) {
        String username = authenticatedNamedAccount().orElseThrow(PracticeOnboardingService::inactiveMembership);
        PracticeMembership membership = memberships.findByEmailForUpdate(username)
                .filter(this::currentlyAuthenticated)
                .orElseThrow(PracticeOnboardingService::inactiveMembership);
        PortalUserAccount account = membership.getAccount();
        if (current == null || current.length() > 72 || current.getBytes(StandardCharsets.UTF_8).length > 72
                || !passwordEncoder.matches(current, account.getPasswordHash())) {
            throw new PracticeOnboardingException("current_password");
        }
        validatePassword(password, confirmation);
        account.replacePracticePassword(passwordEncoder.encode(password));
    }

    private PracticeApplication pendingApplicationForUpdate(UUID id) {
        return applications.findByIdForUpdate(id)
                .filter(application -> application.getStatus() == PENDING_REVIEW)
                .orElseThrow(() -> new PracticeOnboardingException("application_unavailable"));
    }

    private PracticeMembership employeeForUpdate(UUID id) {
        return memberships.findForUpdate(practiceAccess.requireAdminPracticeId(), id)
                .filter(membership -> !membership.isAdministrator())
                .orElseThrow(() -> new PracticeOnboardingException("employee_unavailable"));
    }

    private boolean canInviteEmployee(PracticeMembership membership) {
        return !membership.isAdministrator() && !membership.getAccount().isEnabled();
    }

    private void resendEmployee(PracticeMembership employee, Instant now) {
        if (employee.hasValidInvitation(now) && !canResend(employee.getInvitedAt(), now)) {
            throw new PracticeOnboardingException("employee_unavailable");
        }
        sendInvite(employee, now);
    }

    private void resendPendingAdministrator(PracticeApplication application, Instant now) {
        memberships.findByEmailForUpdate(application.getEmail())
                .filter(PracticeMembership::isAdministrator)
                .filter(membership -> membership.getPractice().getId().equals(application.getPractice().getId()))
                .filter(membership -> !membership.getAccount().isEnabled() && canResend(membership.getInvitedAt(), now))
                .ifPresent(membership -> sendInvite(membership, now));
    }

    private boolean isEmailAvailable(String email) {
        return !accounts.existsByUsername(email) && !patientProfiles.existsByUsernameIgnoreCase(email)
                && !reservedAccounts.contains(email);
    }

    private PortalUserAccount newInvitedAccount(String email, Instant now) {
        if (!isEmailAvailable(email)) {
            throw new PracticeOnboardingException("email_unavailable");
        }
        try {
            return accounts.saveAndFlush(PortalUserAccount.invitedPracticeUser(
                    email, passwordEncoder.encode(newToken()), now));
        } catch (DataIntegrityViolationException duplicate) {
            throw new PracticeOnboardingException("email_unavailable");
        }
    }

    private void sendConfirmation(PracticeApplication application, Instant now) {
        String token = newToken();
        application.sendConfirmation(hash(token), now.plus(CONFIRMATION_VALIDITY), now);
        try {
            applications.saveAndFlush(application);
        } catch (DataIntegrityViolationException duplicate) {
            throw new PracticeOnboardingException("application_unavailable");
        }
        mailer.confirmEmail(application.getEmail(), application.getPracticeName(), token);
    }

    private void sendInvite(PracticeMembership membership, Instant now) {
        String token = newToken();
        membership.invite(hash(token), now.plus(INVITATION_VALIDITY), now);
        memberships.saveAndFlush(membership);
        mailer.activateAccount(membership.getAccount().getUsername(), membership.getPractice().getName(), token);
    }

    private static boolean canResend(Instant lastSent, Instant now) {
        return lastSent == null || !now.isBefore(lastSent.plus(RESEND_INTERVAL));
    }

    private static String status(PracticeMembership membership, Instant now) {
        if (!membership.isActive()) {
            return "REVOKED";
        }
        if (membership.getAccount().isEnabled()) {
            return "ACTIVE";
        }
        return membership.hasValidInvitation(now) ? "INVITED" : "EXPIRED";
    }

    private Optional<String> authenticatedNamedAccount() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.isAuthenticated()
                && authentication.getPrincipal() instanceof PortalAccountPrincipal
                && authentication.getAuthorities().stream().anyMatch(role -> role.getAuthority().equals("ROLE_PRACTICE"))) {
            return Optional.of(authentication.getName());
        }
        return Optional.empty();
    }

    private boolean currentlyAuthenticated(PracticeMembership membership) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return membership.isActive() && membership.getAccount().isEnabled() && authentication != null
                && authentication.getPrincipal() instanceof PortalAccountPrincipal principal
                && principal.matches(membership.getAccount());
    }

    private static AccessDeniedException inactiveMembership() {
        return new AccessDeniedException("A valid practice account is required");
    }

    private static ApplicationCommand validateApplication(ApplicationCommand command) {
        if (command == null) {
            throw new PracticeOnboardingException("invalid_practice");
        }
        requirePrivacy(command.privacyAccepted());
        String practiceName = requiredText(command.practiceName(), 180, "invalid_practice");
        String street = requiredText(command.street(), 180, "invalid_practice");
        String postalCode = clean(command.postalCode());
        String city = requiredText(command.city(), 120, "invalid_practice");
        String phone = clean(command.practicePhone());
        if (!POSTAL_CODE.matcher(postalCode).matches() || !PHONE.matcher(phone).matches()
                || phone.chars().filter(Character::isDigit).count() < 5) {
            throw new PracticeOnboardingException("invalid_practice");
        }
        return new ApplicationCommand(practiceName, street, postalCode, city, phone,
                requiredText(command.applicantName(), 160, "invalid_contact"),
                requiredText(command.applicantRole(), 80, "invalid_contact"), validateEmail(command.email()), true);
    }

    private static String requiredText(String text, int maxLength, String error) {
        String value = clean(text);
        if (value.length() < 2 || value.length() > maxLength || value.codePoints().anyMatch(Character::isISOControl)) {
            throw new PracticeOnboardingException(error);
        }
        return value;
    }

    private static String validateEmail(String text) {
        String email = clean(text).toLowerCase(Locale.ROOT);
        if (email.length() > 100 || !EMAIL.matcher(email).matches()) {
            throw new PracticeOnboardingException("invalid_email");
        }
        return email;
    }

    private static String clean(String text) {
        return text == null ? "" : text.strip();
    }

    private static void requirePrivacy(boolean accepted) {
        if (!accepted) {
            throw new PracticeOnboardingException("privacy_required");
        }
    }

    private static void validatePassword(String password, String confirmation) {
        if (password == null || password.isBlank() || password.codePointCount(0, password.length()) < 12) {
            throw new PracticeOnboardingException("password_too_short");
        }
        if (password.length() > 72 || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new PracticeOnboardingException("password_too_long");
        }
        if (!password.equals(confirmation)) {
            throw new PracticeOnboardingException("password_mismatch");
        }
    }

    private static String fingerprint(String name, String street, String postalCode) {
        return hash(normalizeForComparison(name) + "\n" + normalizeForComparison(street) + "\n" + postalCode);
    }

    private static String normalizeForComparison(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT).replaceAll("(?U)\\s+", " ").strip();
    }

    private static String newToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static String checkedTokenHash(String token) {
        if (token == null || !TOKEN.matcher(token).matches()) {
            throw new PracticeOnboardingException("invalid_link");
        }
        return hash(token);
    }

    private static String hash(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException error) {
            throw new IllegalStateException("SHA-256 is unavailable", error);
        }
    }

    public record ApplicationCommand(String practiceName, String street, String postalCode, String city,
                                     String practicePhone, String applicantName, String applicantRole,
                                     String email, boolean privacyAccepted) {
    }

    public record ApplicationView(UUID id, String practiceName, String street, String postalCode, String city,
                                  String practicePhone, String applicantName, String applicantRole, String email,
                                  Instant submittedAt) {
    }

    public record EmployeeView(UUID id, String name, String email, boolean administrator, String status) {
    }

    public record InviteView(String practiceName, String email, String name) {
    }
}
