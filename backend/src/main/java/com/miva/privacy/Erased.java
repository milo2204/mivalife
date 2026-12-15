package com.miva.privacy;

/**
 * What erasing a person did (admin page, Privacy). Mirrored by Erased in frontend/src/admin/adminTypes.ts.
 *
 * @param student           their student record was erased (name, email and phone replaced; the rest emptied)
 * @param bookingsKept      their bookings kept for the accounts: amount and payment status, no longer anyone's
 * @param upcomingCancelled of those, classes still to come that were cancelled, freeing the spots
 * @param messagesDeleted   contact-form messages deleted
 * @param accountDeleted    their sign-in account was deleted
 */
public record Erased(boolean student, int bookingsKept, int upcomingCancelled, int messagesDeleted,
                     boolean accountDeleted) {
}
