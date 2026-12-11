package com.miva.registrations;

import java.time.LocalDate;

/**
 * Reply to POST /api/reschedule. Mirrored by RescheduleResult in frontend/src/types.ts.
 *
 * @param className e.g. "Bachata"
 * @param fromDate  the old date
 * @param fromTime  e.g. "7:30 PM"
 * @param toDate    the new date
 * @param toTime    e.g. "7:30 PM"
 * @param student   the student's classes after the move
 */
public record RescheduleResult(String className, LocalDate fromDate, String fromTime, LocalDate toDate, String toTime,
                               StudentClasses student) {
}
