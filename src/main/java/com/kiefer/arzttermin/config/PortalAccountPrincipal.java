package com.kiefer.arzttermin.config;

import com.kiefer.arzttermin.domain.PortalUserAccount;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.userdetails.User;

import java.util.UUID;

/** Captures the credential version when a named account signs in. */
public class PortalAccountPrincipal extends User {

    private static final long serialVersionUID = 1L;

    private final UUID accountId;
    private final long loginVersion;

    public PortalAccountPrincipal(PortalUserAccount account) {
        super(account.getUsername(), account.getPasswordHash(), account.isEnabled(), true, true, true,
                AuthorityUtils.createAuthorityList("ROLE_" + account.getRole()));
        this.accountId = account.getId();
        this.loginVersion = account.getLoginVersion();
    }

    public boolean matches(PortalUserAccount account) {
        return accountId != null && accountId.equals(account.getId()) && loginVersion == account.getLoginVersion();
    }
}
