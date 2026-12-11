package com.miva.classes;

import java.time.LocalDate;

/**
 * One weekly time of a class, with the availability of its next date, for the class cards.
 * Mirrored by ClassSlot in frontend/src/types.ts.
 *
 * @param label     e.g. "Tue 7:30 PM"
 * @param nextDate  the next date this time runs, or null if none in the coming weeks
 * @param spotsLeft spots left on nextDate (0 = full), or null without a next date
 * @param capacity  total spots on nextDate (the weekly time's capacity without a next date)
 */
public record ClassSlot(String label, LocalDate nextDate, Integer spotsLeft, int capacity) {
}
