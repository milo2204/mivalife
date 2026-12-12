package com.miva.admin;

/**
 * Answer to deleting registrations on "Registered students". Mirrored by BookingsDeleted in
 * frontend/src/admin/adminTypes.ts.
 *
 * @param bookings how many bookings were deleted (a 4-class bundle counts 4)
 * @param student  the student's updated row; null when they have no bookings left or the student was deleted
 */
public record BookingsDeleted(int bookings, RegisteredStudent student) {
}
