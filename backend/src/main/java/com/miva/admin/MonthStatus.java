package com.miva.admin;

import java.time.Instant;

/**
 * One month on the admin page's "Registration" list. Mirrored by MonthStatus in
 * frontend/src/admin/adminTypes.ts.
 *
 * @param month    "2027-01"
 * @param open     students can register for dates in it
 * @param openedAt null when closed
 * @param openedBy email of the admin who opened it; null when closed or opened by a migration
 */
public record MonthStatus(String month, boolean open, Instant openedAt, String openedBy) {
}
