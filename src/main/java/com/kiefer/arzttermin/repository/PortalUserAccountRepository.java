package com.kiefer.arzttermin.repository;

import com.kiefer.arzttermin.domain.PortalUserAccount;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface PortalUserAccountRepository extends JpaRepository<PortalUserAccount, UUID> {
    Optional<PortalUserAccount> findByUsername(String username);

    boolean existsByUsername(String username);
}
