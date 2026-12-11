package com.miva.domain;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

public interface ClassSessionRepository extends JpaRepository<ClassSession, Long> {

    /** Sessions in a date range, e.g. this week's timetable */
    List<ClassSession> findByStartsAtBetweenOrderByStartsAtAsc(Instant from, Instant to);

    boolean existsByScheduleIdAndStartsAt(Long scheduleId, Instant startsAt);

    /** Whether any dated session (booked or cancelled) came from this weekly slot */
    boolean existsByScheduleId(Long scheduleId);

    /** A class's sessions in a date range, e.g. the month shown in the registration calendar */
    List<ClassSession> findByDanceClassIdAndStartsAtBetweenOrderByStartsAtAsc(Long danceClassId, Instant from, Instant to);

    /**
     * Creates the session for a weekly slot on one date unless it already exists.
     * Safe when two people register for the same new date at once (unique schedule_id + starts_at).
     */
    @Modifying
    @Query(value = """
            INSERT INTO class_session (schedule_id, dance_class_id, instructor_id, starts_at, ends_at, capacity)
            VALUES (:scheduleId, :danceClassId, :instructorId, :startsAt, :endsAt, :capacity)
            ON CONFLICT (schedule_id, starts_at) DO NOTHING
            """, nativeQuery = true)
    void insertIfAbsent(@Param("scheduleId") Long scheduleId,
                        @Param("danceClassId") Long danceClassId,
                        @Param("instructorId") Long instructorId,
                        @Param("startsAt") Instant startsAt,
                        @Param("endsAt") Instant endsAt,
                        @Param("capacity") int capacity);

    /** The session for a weekly slot on one date, locked until the transaction ends so spots can't be oversold. */
    /** Deletes every dated session of a class (its bookings must be deleted first). Returns how many. */
    @Modifying
    @Query(value = "DELETE FROM class_session WHERE dance_class_id = :classId", nativeQuery = true)
    int deleteAllOfClass(@Param("classId") Long danceClassId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM ClassSession s WHERE s.schedule.id = :scheduleId AND s.startsAt = :startsAt")
    Optional<ClassSession> lockByScheduleAndStart(@Param("scheduleId") Long scheduleId, @Param("startsAt") Instant startsAt);
}
