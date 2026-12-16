package com.miva.classes;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;

/**
 * One weekly time of a class, with the availability of its next date, for the class cards.
 * Mirrored by ClassSlot in frontend/src/types.ts.
 *
 * @param label     e.g. "Tue 7:30 PM"
 * @param day       the weekday it runs, e.g. TUESDAY
 * @param startTime when it starts, e.g. 19:30
 * @param endTime   when it ends (start + the time's length), e.g. 20:30
 * @param nextDate  the next date this time runs, or null if none in the coming weeks
 * @param spotsLeft spots left on nextDate (0 = full), or null without a next date
 * @param capacity  total spots on nextDate (the weekly time's capacity without a next date)
 */
public record ClassSlot(String label, DayOfWeek day, LocalTime startTime, LocalTime endTime,
                        LocalDate nextDate, Integer spotsLeft, int capacity) {
}
