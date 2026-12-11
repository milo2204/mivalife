package com.miva.registrations;

import java.math.BigDecimal;
import java.util.List;

/**
 * Reply to POST /api/registrations/quote: the price of each picked date, before booking.
 * Mirrored by Quote in frontend/src/types.ts.
 *
 * @param dates every pick, soonest first, with its price
 * @param total sum of the prices; null when a class has no price set yet
 */
public record Quote(List<BookedDate> dates, BigDecimal total) {
}
