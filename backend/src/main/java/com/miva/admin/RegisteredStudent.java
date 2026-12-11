package com.miva.admin;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.miva.domain.BookingStatus;
import com.miva.domain.PaymentMethod;
import com.miva.domain.PaymentStatus;

/**
 * A student who registered for at least one class, for the admin page's "Registered students".
 * Mirrored by RegisteredStudent in frontend/src/admin/adminTypes.ts.
 *
 * @param id             student id
 * @param name           first and last name
 * @param email          the student's email
 * @param phone          or null
 * @param paymentMethods how they chose to pay, over all their bookings (IN_PERSON, ZELLE); empty = only free classes
 * @param classes        bookings that hold a spot (not cancelled)
 * @param total          sum of those bookings' prices; null if a price is still to be confirmed
 * @param lastBookedAt   their most recent registration
 * @param bookings       every booking, most recently registered first
 */
public record RegisteredStudent(long id, String name, String email, String phone, List<PaymentMethod> paymentMethods,
                                int classes, BigDecimal total, Instant lastBookedAt, List<Booking> bookings) {

    /**
     * One booked date.
     *
     * @param date          the day, in the studio's time zone
     * @param time          e.g. "7:30 PM"
     * @param startsAt      exact start (to tell past and upcoming dates apart)
     * @param price         what this date costs (0 = free first class), or null if to be confirmed
     * @param paymentMethod IN_PERSON, ZELLE, or null for a free class
     * @param paymentStatus whether the studio verified the payment (Paid / Not paid on the admin page)
     * @param toPay         whether there is something to pay (false for free classes): only these get Paid / Not paid
     * @param bundleId      shared by the 4 bookings of one 4-class bundle; null = not bought in a bundle
     */
    public record Booking(long id, String className, LocalDate date, String time, Instant startsAt, BigDecimal price,
                          PaymentMethod paymentMethod, BookingStatus status, Instant bookedAt,
                          PaymentStatus paymentStatus, boolean toPay, UUID bundleId) {
    }
}
