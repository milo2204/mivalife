package com.miva.domain;

import java.time.Instant;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PasswordResetTokenRepository extends JpaRepository<PasswordResetToken, Long> {

    Optional<PasswordResetToken> findByTokenHash(String tokenHash);

    /** Before deleting a user: removes their links through JPA, so none stays in memory pointing at them. */
    void deleteByUserId(Long userId);

    /** A new link replaces the user's older ones; setting the password ends them all. */
    @Modifying(flushAutomatically = true)
    @Query(value = "DELETE FROM password_reset_token WHERE user_id = :userId", nativeQuery = true)
    int deleteAllOfUser(@Param("userId") Long userId);

    /** Retention: links that expired before this (used or not) go (PrivacyCleanup). */
    @Modifying
    @Query(value = "DELETE FROM password_reset_token WHERE expires_at < :cutoff", nativeQuery = true)
    int deleteExpiredBefore(@Param("cutoff") Instant cutoff);
}
