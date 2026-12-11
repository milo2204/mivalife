package com.miva.domain;

/** Whether the studio verified a booking's payment (column booking.payment_status). */
public enum PaymentStatus {
    /** not checked yet */
    PENDING,
    /** the studio confirmed the payment */
    VERIFIED,
    /** the studio could not confirm it; the student was asked to pay */
    NOT_VERIFIED
}
