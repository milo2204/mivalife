package com.miva.registrations;

/** Which price a booked date gets. Mirrored by Rate in frontend/src/types.ts. */
public enum Rate {
    /** The student's first class of this class: $0. */
    FREE_FIRST_CLASS,
    /** In a bundle (a full group of 4 dates of classes with the same prices): dance_class.price_4_classes each. */
    FOUR_CLASS_RATE,
    /** dance_class.price */
    REGULAR
}
