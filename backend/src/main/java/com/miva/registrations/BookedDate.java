package com.miva.registrations;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/**
 * One date a registration booked (or, in a quote, would book). Mirrored by BookedDate in
 * frontend/src/types.ts.
 *
 * @param price  what this date costs in US dollars; null = the class has no price set yet
 * @param rate   which price applied
 * @param bundle which 4-class bundle of this registration the date is in (1, 2, ...); a bundle's 4 dates
 *               may be of different classes with the same prices. null = not in a bundle (fewer than 4
 *               same-priced dates left over, or the class has no 4-class rate)
 */
public record BookedDate(LocalDate date, String time, Instant startsAt, String className,
                         BigDecimal price, Rate rate, Integer bundle) {
}
