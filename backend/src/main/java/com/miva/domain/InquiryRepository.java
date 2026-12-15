package com.miva.domain;

import java.time.Instant;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface InquiryRepository extends JpaRepository<InquiryEntity, Long> {

    List<InquiryEntity> findByStatusOrderByCreatedAtDesc(InquiryStatus status);

    /** A person's contact-form messages (privacy requests): sent from this email, or linked to their student record. */
    @Query("""
            SELECT i FROM InquiryEntity i
            WHERE lower(i.email) = lower(:email) OR (:studentId IS NOT NULL AND i.student.id = :studentId)
            ORDER BY i.createdAt DESC""")
    List<InquiryEntity> findOfPerson(@Param("email") String email, @Param("studentId") Long studentId);

    /** Retention: contact-form messages older than this go (PrivacyCleanup). */
    @Modifying
    @Query(value = "DELETE FROM inquiry WHERE created_at < :cutoff", nativeQuery = true)
    int deleteOlderThan(@Param("cutoff") Instant cutoff);
}
