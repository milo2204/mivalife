package com.miva.registrations;

import java.math.BigDecimal;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.miva.domain.PaymentMethod;

/**
 * Reply to POST /api/classes/{id}/registrations and POST /api/registrations.
 * Mirrored by RegistrationResponse in frontend/src/types.ts.
 *
 * @param className      the class booked, or several joined, e.g. "Bachata and Ballet"
 * @param dates          every date booked, soonest first, with its price
 * @param total          sum of the dates' prices; null when a class has no price set yet
 * @param paymentMethod  how the student will pay; null when there was nothing to pay
 * @param receiptReceived true when a Zelle receipt came with the registration (it is emailed to the
 *                        studio, never saved)
 * @param newStudent     true when this was the student's first registration (their email wasn't known);
 *                        only for the studio's "new student" email, never sent to the website (it would tell
 *                        anyone whether an email address has registered before)
 */
public record RegistrationResponse(String status, String className, List<BookedDate> dates, BigDecimal total,
                                   PaymentMethod paymentMethod, boolean receiptReceived,
                                   @JsonIgnore boolean newStudent) {

    public RegistrationResponse(String status, String className, List<BookedDate> dates, BigDecimal total,
                                PaymentMethod paymentMethod, boolean receiptReceived) {
        this(status, className, dates, total, paymentMethod, receiptReceived, false);
    }
}
