package com.miva.registrations;

import java.util.List;

/**
 * Reply to GET /api/classes/{id}/dates?month=2026-12. Mirrored by ClassMonth in frontend/src/types.ts.
 *
 * @param classId   class slug, e.g. "bachata"
 * @param month     "2026-12"
 * @param firstMonth earliest month with bookable dates (the calendar can't go back further)
 * @param lastMonth  latest month with bookable dates (the calendar can't go further ahead)
 * @param dates     bookable dates in the month, in order; past dates are left out
 */
public record ClassMonth(String classId, String month, String firstMonth, String lastMonth, List<ClassDate> dates) {
}
