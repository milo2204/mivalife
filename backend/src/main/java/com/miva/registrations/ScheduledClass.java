package com.miva.registrations;

import java.time.Instant;
import java.time.LocalDate;

/**
 * One upcoming class a student booked, in the website's "Reschedule Classes" modal.
 * Mirrored by ScheduledClass in frontend/src/types.ts.
 *
 * @param bookingId    send it back to move this class
 * @param classId      class slug, e.g. "bachata" (its calendar: GET /api/classes/{classId}/dates)
 * @param className    e.g. "Bachata"
 * @param scheduleId   its weekly time
 * @param date         the day, in the studio's time zone
 * @param time         e.g. "7:30 PM"
 * @param startsAt     exact start
 * @param lastDate     the latest date it can be moved to: 30 days after the student registered for it
 * @param cannotChange why it can't be moved now (less than 1 hour before it starts, or the 30 days are
 *                     over); null = it can
 */
public record ScheduledClass(long bookingId, String classId, String className, long scheduleId, LocalDate date,
                             String time, Instant startsAt, LocalDate lastDate, String cannotChange) {
}
