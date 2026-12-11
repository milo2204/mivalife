package com.miva.registrations;

import java.time.LocalDate;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Request body of POST /api/reschedule: move one booked class to another date and time of the same class.
 * Mirrored by RescheduleRequest in frontend/src/types.ts.
 *
 * @param query      the same email or name used to find the student (the booking must be theirs)
 * @param bookingId  the class to move
 * @param scheduleId the new weekly time (of the same class)
 * @param date       the new date
 */
public record RescheduleRequest(@NotBlank @Size(max = 200) String query, @NotNull Long bookingId,
                                @NotNull Long scheduleId, @NotNull LocalDate date) {
}
