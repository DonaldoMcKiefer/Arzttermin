package com.kiefer.arzttermin.config;

import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Fixed synthetic identities used to explore all roles in the local pilot. */
@Component
public class DemoUserAccountDirectory {

    private final Map<String, UserDetails> users;

    public DemoUserAccountDirectory(PasswordEncoder passwordEncoder) {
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
        UserDetails user = users.get(normalize(username));
        if (user == null) {
            throw new UsernameNotFoundException("Unknown account");
        }
        // Authentication erases credentials from the returned object. Return a copy so
        // concurrent and subsequent demo logins cannot mutate the shared directory entry.
        return User.withUserDetails(user).build();
    }

    public boolean contains(String username) {
        return users.containsKey(normalize(username));
    }

    private static String normalize(String username) {
        if (username == null) {
            return "";
        }
        return username.strip().toLowerCase(Locale.ROOT);
    }
}
