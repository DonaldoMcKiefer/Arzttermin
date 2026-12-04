package com.kiefer.arzttermin.repository;

import com.kiefer.arzttermin.domain.PracticeMembership;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PracticeMembershipRepository extends JpaRepository<PracticeMembership, UUID> {

    @EntityGraph(attributePaths = {"account", "practice"})
    Optional<PracticeMembership> findByAccount_Username(String username);

    @EntityGraph(attributePaths = {"account", "practice"})
    Optional<PracticeMembership> findByAccount_UsernameAndRevokedAtIsNull(String username);

    @EntityGraph(attributePaths = "account")
    List<PracticeMembership> findByPractice_IdOrderByInvitedAtAsc(UUID practiceId);

    Optional<PracticeMembership> findByInvitationHash(String invitationHash);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select membership from PracticeMembership membership where membership.invitationHash = :hash")
    Optional<PracticeMembership> findByInvitationHashForUpdate(@Param("hash") String invitationHash);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select membership from PracticeMembership membership where membership.id = :id"
            + " and membership.practice.id = :practiceId")
    Optional<PracticeMembership> findForUpdate(@Param("practiceId") UUID practiceId, @Param("id") UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select membership from PracticeMembership membership where membership.account.username = :email")
    Optional<PracticeMembership> findByEmailForUpdate(@Param("email") String email);
}
