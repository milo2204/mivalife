package com.miva.domain;

import java.time.Instant;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ClassSessionRepository extends JpaRepository<ClassSession, Long> {

    /** Sessions in a date range, e.g. this week's timetable */
    List<ClassSession> findByStartsAtBetweenOrderByStartsAtAsc(Instant from, Instant to);

    boolean existsByScheduleIdAndStartsAt(Long scheduleId, Instant startsAt);
}
