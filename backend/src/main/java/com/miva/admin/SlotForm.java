package com.miva.admin;

import java.time.LocalDate;
import java.time.LocalTime;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * Body of POST /api/admin/classes/{id}/schedules: a new weekly time. Mirrored by SlotForm in
 * frontend/src/admin/adminTypes.ts.
 *
 * @param dayOfWeek   1 = Monday ... 7 = Sunday
 * @param startTime   "19:30"
 * @param durationMin null = the class's duration
 * @param capacity    null = the class's default capacity
 * @param validFrom   null = today
 * @param validUntil  null = no end date
 */
public record SlotForm(
        @NotNull @Min(1) @Max(7) Integer dayOfWeek,
        @NotNull LocalTime startTime,
        @Min(5) @Max(480) Integer durationMin,
        @Min(1) @Max(500) Integer capacity,
        Long instructorId,
        LocalDate validFrom,
        LocalDate validUntil) {
}
