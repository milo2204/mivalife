package com.miva.registrations;

import java.util.List;

/**
 * Reply to GET /api/classes/{id}/dates?month=2026-12. Mirrored by ClassMonth in frontend/src/types.ts.
 *
 * @param classId    class slug, e.g. "bachata"; null in the every-class calendar (GET /api/calendar)
 * @param month      "2026-12"
 * @param firstMonth the current month (the calendar can't go back further)
 * @param lastMonth  the latest month an admin opened for registration, or the current month if none
 *                   (the calendar can't go further ahead)
 * @param open       whether an admin opened this month for registration; if not, dates is empty
 * @param dates      bookable dates in the month, in order; past dates are left out
 */
public record ClassMonth(String classId, String month, String firstMonth, String lastMonth, boolean open,
                         List<ClassDate> dates) {
}
