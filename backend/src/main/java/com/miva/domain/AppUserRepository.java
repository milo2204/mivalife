package com.miva.domain;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AppUserRepository extends JpaRepository<AppUser, Long> {

    Optional<AppUser> findByEmailIgnoreCase(String email);

    List<AppUser> findAllByOrderByFirstNameAscLastNameAscIdAsc();

    long countByRoleId(Long roleId);

    Optional<AppUser> findByInstructorId(Long instructorId);

    Optional<AppUser> findByStudentId(Long studentId);

    /** Before deleting a user: the months they opened and payments they checked stay, without the name. */
    @Modifying(flushAutomatically = true)
    @Query(value = "UPDATE registration_month SET opened_by = NULL WHERE opened_by = :id", nativeQuery = true)
    int unlinkOpenedMonths(@Param("id") Long userId);

    @Modifying(flushAutomatically = true)
    @Query(value = "UPDATE booking SET payment_checked_by = NULL WHERE payment_checked_by = :id", nativeQuery = true)
    int unlinkCheckedPayments(@Param("id") Long userId);
}
