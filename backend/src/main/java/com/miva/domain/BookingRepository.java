package com.miva.domain;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface BookingRepository extends JpaRepository<Booking, Long> {

    List<Booking> findBySessionIdOrderByBookedAtAsc(Long sessionId);

    List<Booking> findByStudentIdOrderByBookedAtDesc(Long studentId);

    /** Spots taken in a session, e.g. countBySessionIdAndStatusIn(id, List.of(BOOKED, ATTENDED)) */
    long countBySessionIdAndStatusIn(Long sessionId, List<BookingStatus> statuses);

    boolean existsBySessionIdAndStudentId(Long sessionId, Long studentId);

    Optional<Booking> findBySessionIdAndStudentId(Long sessionId, Long studentId);
}
