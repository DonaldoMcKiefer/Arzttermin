package com.kiefer.arzttermin.config;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** Configured portal reviewer and fixed synthetic identities used by the local pilot. */
@Component
public class DemoUserAccountDirectory {

    private static final Pattern REVIEWER_EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    private static final Pattern BCRYPT_HASH = Pattern.compile("\\$2[aby]\\$[0-9]{2}\\$[./A-Za-z0-9]{53}");

    private final Map<String, UserDetails> users;
    private final boolean demoAccountsEnabled;
    private final UserDetails reviewer;

    public DemoUserAccountDirectory(PasswordEncoder passwordEncoder) {
        this(passwordEncoder, true, "", "");
    }

    @Autowired
    public DemoUserAccountDirectory(
            PasswordEncoder passwordEncoder,
            @Value("${terminradar.demo-accounts-enabled:true}") boolean demoAccountsEnabled,
            @Value("${terminradar.reviewer-email:}") String reviewerEmail,
            @Value("${terminradar.reviewer-password-hash:}") String reviewerPasswordHash) {
        this.demoAccountsEnabled = demoAccountsEnabled;
        this.reviewer = configuredReviewer(reviewerEmail, reviewerPasswordHash);
        String password = passwordEncoder.encode(DemoCredentials.PASSWORD);
        List<UserDetails> accounts = List.of(
                User.withUsername("patient.anna").password(password).roles("PATIENT").build(),
                User.withUsername("patient.ben").password(password).roles("PATIENT").build(),
                User.withUsername("patient.clara").password(password).roles("PATIENT").build(),
                User.withUsername("praxis.haut").password(password).roles("PRACTICE").build(),
                User.withUsername("praxis.derma.friedrich").password(password).roles("PRACTICE").build(),
                User.withUsername("praxis.derma.invaliden").password(password).roles("PRACTICE").build(),
                User.withUsername("praxis.derma.goerlitzer").password(password).roles("PRACTICE").build(),
                User.withUsername("praxis.ortho.spreebogen").password(password).roles("PRACTICE").build(),
                User.withUsername("praxis.gyn.kreuzberg").password(password).roles("PRACTICE").build(),
                User.withUsername("praxis.augen.mitte").password(password).roles("PRACTICE").build(),
                User.withUsername("praxis.hno.prenzlauer").password(password).roles("PRACTICE").build(),
                User.withUsername("praxis.hausarzt.friedrich").password(password).roles("PRACTICE").build(),
                User.withUsername("praxis.hausarzt.kreuzberg").password(password).roles("PRACTICE").build(),
                User.withUsername("praxis.ortho.prenzlauer").password(password).roles("PRACTICE").build(),
                User.withUsername("praxis.gyn.mitte").password(password).roles("PRACTICE").build(),
                User.withUsername("praxis.augen.kreuzberg").password(password).roles("PRACTICE").build(),
                User.withUsername("praxis.hno.friedrich").password(password).roles("PRACTICE").build(),
                User.withUsername("praxis.derma.prenzlauer").password(password).roles("PRACTICE").build(),
                User.withUsername("portal.mia").password(password).roles("STAFF").build());
        this.users = accounts.stream().collect(Collectors.toUnmodifiableMap(
                account -> normalize(account.getUsername()), Function.identity()));
    }

    public UserDetails loadUserByUsername(String username) {
        String normalized = normalize(username);
        UserDetails user = reviewer != null && reviewer.getUsername().equals(normalized)
                ? reviewer
                : demoAccountsEnabled ? users.get(normalized) : null;
        if (user == null) {
            throw new UsernameNotFoundException("Unknown account");
        }
        // Authentication erases credentials from the returned object. Return a copy so
        // concurrent and subsequent demo logins cannot mutate the shared directory entry.
        return User.withUserDetails(user).build();
    }

    public boolean contains(String username) {
        String normalized = normalize(username);
        return users.containsKey(normalized) || reviewer != null && reviewer.getUsername().equals(normalized);
    }

    public boolean isEnabledDemoPractice(String username) {
        UserDetails user = users.get(normalize(username));
        return demoAccountsEnabled && user != null && user.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_PRACTICE"));
    }

    private static UserDetails configuredReviewer(String email, String hash) {
        if (email.isBlank() && hash.isBlank()) {
            return null;
        }
        String username = normalize(email);
        if (username.length() > 100 || !REVIEWER_EMAIL.matcher(username).matches()
                || !BCRYPT_HASH.matcher(hash).matches()) {
            throw new IllegalArgumentException("Configure a reviewer email address and BCrypt password hash together");
        }
        return User.withUsername(username).password(hash).roles("STAFF").build();
    }

    private static String normalize(String username) {
        if (username == null) {
            return "";
        }
        return username.strip().toLowerCase(Locale.ROOT);
    }
}
