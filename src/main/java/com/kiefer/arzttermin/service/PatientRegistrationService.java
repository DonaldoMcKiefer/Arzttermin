package com.kiefer.arzttermin.service;

import com.kiefer.arzttermin.domain.PatientProfile;
import com.kiefer.arzttermin.domain.PortalUserAccount;
import com.kiefer.arzttermin.config.DemoUserAccountDirectory;
import com.kiefer.arzttermin.location.PostalCodeGeoService;
import com.kiefer.arzttermin.repository.PatientProfileRepository;
import com.kiefer.arzttermin.repository.PortalUserAccountRepository;
import com.kiefer.arzttermin.service.dto.PatientRegistrationCommand;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
import java.util.regex.Pattern;

import static com.kiefer.arzttermin.service.PatientRegistrationFailure.CITY_INVALID;
import static com.kiefer.arzttermin.service.PatientRegistrationFailure.DISPLAY_NAME_INVALID;
import static com.kiefer.arzttermin.service.PatientRegistrationFailure.EMAIL_ALREADY_REGISTERED;
import static com.kiefer.arzttermin.service.PatientRegistrationFailure.EMAIL_INVALID;
import static com.kiefer.arzttermin.service.PatientRegistrationFailure.PASSWORD_MISMATCH;
import static com.kiefer.arzttermin.service.PatientRegistrationFailure.PASSWORD_TOO_LONG;
import static com.kiefer.arzttermin.service.PatientRegistrationFailure.PASSWORD_TOO_SHORT;
import static com.kiefer.arzttermin.service.PatientRegistrationFailure.POSTAL_CODE_INVALID;
import static com.kiefer.arzttermin.service.PatientRegistrationFailure.PRIVACY_CONSENT_REQUIRED;

@Service
public class PatientRegistrationService {

    static final String PRIVACY_VERSION = "pilot-2026-12";
    private static final int MIN_PASSWORD_CHARACTERS = 12;
    private static final int MAX_PASSWORD_BYTES = 72;
    private static final Pattern EMAIL = Pattern.compile(
            "^[A-Z0-9.!#$%&'*+/=?^_`{|}~-]+@[A-Z0-9](?:[A-Z0-9-]{0,61}[A-Z0-9])?(?:\\.[A-Z0-9](?:[A-Z0-9-]{0,61}[A-Z0-9])?)+$",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern POSTAL_CODE = Pattern.compile("\\d{5}");

    private final Clock clock;
    private final PasswordEncoder passwordEncoder;
    private final PatientProfileRepository patientProfiles;
    private final PortalUserAccountRepository accounts;
    private final PostalCodeGeoService geoService;
    private final DemoUserAccountDirectory demoUsers;

    public PatientRegistrationService(
            Clock clock,
            PasswordEncoder passwordEncoder,
            PatientProfileRepository patientProfiles,
            PortalUserAccountRepository accounts,
            PostalCodeGeoService geoService,
            DemoUserAccountDirectory demoUsers) {
        this.clock = clock;
        this.passwordEncoder = passwordEncoder;
        this.patientProfiles = patientProfiles;
        this.accounts = accounts;
        this.geoService = geoService;
        this.demoUsers = demoUsers;
    }

    @Transactional
    public RegistrationReceipt register(PatientRegistrationCommand command) {
        if (command == null) {
            throw new PatientRegistrationException(EMAIL_INVALID);
        }

        String displayName = normalizedText(command.displayName());
        String username = normalizeEmail(command.email());
        String postalCode = normalizedText(command.postalCode());
        String city = normalizedText(command.city());
        validate(displayName, username, postalCode, city, command);

        if (accounts.existsByUsername(username)
                || patientProfiles.existsByUsernameIgnoreCase(username)
                || isDemoUsername(username)) {
            throw new PatientRegistrationException(EMAIL_ALREADY_REGISTERED);
        }

        PostalCodeGeoService.GeoPoint point = geoService.resolve(postalCode)
                .orElse(new PostalCodeGeoService.GeoPoint(0, 0));
        Instant now = Instant.now(clock);

        try {
            PatientProfile profile = patientProfiles.saveAndFlush(new PatientProfile(
                    username, displayName, postalCode, city, point.latitude(), point.longitude()));
            accounts.saveAndFlush(new PortalUserAccount(
                    username,
                    passwordEncoder.encode(command.password()),
                    profile,
                    now,
                    PRIVACY_VERSION,
                    now));
            return new RegistrationReceipt(username);
        } catch (DataIntegrityViolationException exception) {
            // The database constraint is the final guard against concurrent duplicate registrations.
            throw new PatientRegistrationException(EMAIL_ALREADY_REGISTERED);
        }
    }

    private void validate(
            String displayName,
            String username,
            String postalCode,
            String city,
            PatientRegistrationCommand command) {
        if (displayName.length() < 2 || displayName.length() > 160) {
            throw new PatientRegistrationException(DISPLAY_NAME_INVALID);
        }
        if (username.length() > 100 || !EMAIL.matcher(username).matches()) {
            throw new PatientRegistrationException(EMAIL_INVALID);
        }
        if (!POSTAL_CODE.matcher(postalCode).matches()) {
            throw new PatientRegistrationException(POSTAL_CODE_INVALID);
        }
        if (city.length() < 2 || city.length() > 120) {
            throw new PatientRegistrationException(CITY_INVALID);
        }
        String password = command.password();
        if (password == null || password.isBlank()
                || password.codePointCount(0, password.length()) < MIN_PASSWORD_CHARACTERS) {
            throw new PatientRegistrationException(PASSWORD_TOO_SHORT);
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
            throw new PatientRegistrationException(PASSWORD_TOO_LONG);
        }
        if (!password.equals(command.passwordConfirmation())) {
            throw new PatientRegistrationException(PASSWORD_MISMATCH);
        }
        if (!command.privacyAccepted()) {
            throw new PatientRegistrationException(PRIVACY_CONSENT_REQUIRED);
        }
    }

    private String normalizeEmail(String email) {
        return normalizedText(email).toLowerCase(Locale.ROOT);
    }

    private String normalizedText(String value) {
        return value == null ? "" : value.strip();
    }

    private boolean isDemoUsername(String username) {
        return demoUsers.contains(username);
    }

    public record RegistrationReceipt(String username) {
    }
}
