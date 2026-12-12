package com.miva.domain;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StudentRepository extends JpaRepository<Student, Long> {

    Optional<Student> findByEmailIgnoreCase(String email);

    /** Students whose "first last" name is exactly this one, ignoring case (several people can share a name). */
    @Query("SELECT s FROM Student s WHERE lower(concat(s.firstName, ' ', s.lastName)) = lower(:fullName)")
    List<Student> findByFullName(String fullName);

    // Deleting a student (admin "Registered students"): run in this order, after deleting their bookings.

    /** Contact-form messages linked to the student stay, unlinked. */
    @Modifying(flushAutomatically = true)
    @Query(value = "UPDATE inquiry SET student_id = NULL WHERE student_id = :id", nativeQuery = true)
    int unlinkInquiries(@Param("id") Long studentId);

    /** A sign-in account linked to the student stays, unlinked. */
    @Modifying
    @Query(value = "UPDATE users SET student_id = NULL WHERE student_id = :id", nativeQuery = true)
    int unlinkUser(@Param("id") Long studentId);

    /** Deletes the student row; clears the persistence context so nothing loaded still points at it. */
    @Modifying(clearAutomatically = true)
    @Query(value = "DELETE FROM student WHERE id = :id", nativeQuery = true)
    int deleteRow(@Param("id") Long studentId);
}
