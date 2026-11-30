package com.kiefer.arzttermin.repository;

import com.kiefer.arzttermin.domain.UserSessionAudit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.UUID;

public interface UserSessionAuditRepository extends JpaRepository<UserSessionAudit, UUID> {

    Page<UserSessionAudit> findAllByOrderByStartedAtDescIdDesc(Pageable pageable);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = """
            INSERT INTO user_session_audit (id, started_at, last_seen_at)
            VALUES (:id, :startedAt, :startedAt)
            ON CONFLICT (id) DO NOTHING
            """, nativeQuery = true)
    int insertIfAbsent(@Param("id") UUID id, @Param("startedAt") Instant startedAt);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = """
            UPDATE user_session_audit
               SET username = COALESCE(username, :username),
                   authenticated_at = COALESCE(authenticated_at, :authenticatedAt),
                   last_seen_at = GREATEST(last_seen_at, :authenticatedAt),
                   version = version + 1
             WHERE id = :id
               AND ended_at IS NULL
            """, nativeQuery = true)
    int recordAuthentication(@Param("id") UUID id,
                             @Param("username") String username,
                             @Param("authenticatedAt") Instant authenticatedAt);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = """
            UPDATE user_session_audit
               SET last_seen_at = GREATEST(last_seen_at, :seenAt),
                   version = version + 1
             WHERE id = :id
               AND ended_at IS NULL
            """, nativeQuery = true)
    int recordActivity(@Param("id") UUID id, @Param("seenAt") Instant seenAt);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = """
            UPDATE user_session_audit
               SET ended_at = GREATEST(last_seen_at, :endedAt),
                   version = version + 1
             WHERE id = :id
               AND ended_at IS NULL
            """, nativeQuery = true)
    int close(@Param("id") UUID id, @Param("endedAt") Instant endedAt);
}
