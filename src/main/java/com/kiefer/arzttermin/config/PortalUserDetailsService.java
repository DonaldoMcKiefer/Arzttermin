package com.kiefer.arzttermin.config;

import com.kiefer.arzttermin.domain.PortalUserAccount;
import com.kiefer.arzttermin.repository.PortalUserAccountRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.Locale;

/** Loads persisted accounts, the configured reviewer and enabled demo identities. */
@Service
public class PortalUserDetailsService implements UserDetailsService {

    private final PortalUserAccountRepository accounts;
    private final DemoUserAccountDirectory demoUsers;

    public PortalUserDetailsService(
            PortalUserAccountRepository accounts,
            DemoUserAccountDirectory demoUsers) {
        this.accounts = accounts;
        this.demoUsers = demoUsers;
    }

    @Override
    public UserDetails loadUserByUsername(String rawUsername) throws UsernameNotFoundException {
        String username = normalize(rawUsername);
        return accounts.findByUsername(username)
                .<UserDetails>map(PortalAccountPrincipal::new)
                .orElseGet(() -> demoUsers.loadUserByUsername(username));
    }

    private String normalize(String username) {
        if (username == null) {
            throw new UsernameNotFoundException("Unknown account");
        }
        return username.strip().toLowerCase(Locale.ROOT);
    }
}
