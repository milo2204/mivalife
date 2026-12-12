package com.miva.domain;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BookingRepository extends JpaRepository<Booking, Long> {

    List<Booking> findBySessionIdOrderByBookedAtAsc(Long sessionId);

    List<Booking> findByStudentIdOrderByBookedAtDesc(Long studentId);

    /** Every booking with its student, date and class loaded in one query (admin "Registered students"). */
    @Query("""
            SELECT b FROM Booking b
            JOIN FETCH b.student
            JOIN FETCH b.session s
            JOIN FETCH s.danceClass
            ORDER BY b.bookedAt DESC, s.startsAt ASC
            """)
    List<Booking> findAllWithStudentAndClass();

    /** Spots taken in a session, e.g. countBySessionIdAndStatusIn(id, List.of(BOOKED, ATTENDED)) */
    long countBySessionIdAndStatusIn(Long sessionId, List<BookingStatus> statuses);

    boolean existsBySessionIdAndStudentId(Long sessionId, Long studentId);

    Optional<Booking> findBySessionIdAndStudentId(Long sessionId, Long studentId);

    /**
     * Whether a student has a booking for any date of a class, ignoring the given status.
     * With CANCELLED: whether they already used their free first class of it.
     */
    boolean existsByStudentIdAndSessionDanceClassIdAndStatusNot(Long studentId, Long danceClassId, BookingStatus status);

    /** A class's bookings that aren't in the given status, e.g. not CANCELLED (admin "Delete class"). */
    long countBySessionDanceClassIdAndStatusNot(Long danceClassId, BookingStatus status);

    /** A class's bookings with the given payment check, e.g. VERIFIED = paid (admin "Delete class"). */
    long countBySessionDanceClassIdAndPaymentStatus(Long danceClassId, PaymentStatus status);

    /** Deletes every booking of a student (admin "Delete student"). Returns how many. */
    @Modifying(flushAutomatically = true)
    @Query(value = "DELETE FROM booking WHERE student_id = :studentId", nativeQuery = true)
    int deleteAllOfStudent(@Param("studentId") Long studentId);

    /** Deletes every booking of every date of a class, cancelled ones included. Returns how many. */
    @Modifying
    @Query(value = "DELETE FROM booking WHERE session_id IN (SELECT id FROM class_session WHERE dance_class_id = :classId)",
            nativeQuery = true)
    int deleteAllOfClass(@Param("classId") Long danceClassId);
}
