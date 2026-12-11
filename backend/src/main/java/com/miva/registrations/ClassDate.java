package com.miva.registrations;

import java.time.Instant;
import java.time.LocalDate;

/**
 * One date a class can be booked, shown in the website's registration calendar.
 * Mirrored by ClassDate in frontend/src/types.ts.
 *
 * @param scheduleId which weekly slot this is (send it back when registering)
 * @param date       the day, in the studio's time zone, e.g. 2026-12-08
 * @param time       start time for display, e.g. "7:30 PM"
 * @param startsAt   exact start
 * @param spotsLeft  0 = full
 * @param capacity   total spots of that date
 * @param classId    class slug, e.g. "bachata" (tells classes apart in the mixed-classes calendar)
 * @param className  e.g. "Bachata"
 */
public record ClassDate(long scheduleId, LocalDate date, String time, Instant startsAt, int spotsLeft,
                        int capacity, String classId, String className) {
}
