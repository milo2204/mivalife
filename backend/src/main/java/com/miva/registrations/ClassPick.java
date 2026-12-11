package com.miva.registrations;

import java.time.LocalDate;

import jakarta.validation.constraints.NotNull;

/**
 * One date (and weekly slot) picked in the registration calendar. Mirrored by ClassPick in frontend/src/types.ts.
 *
 * @param scheduleId the weekly slot, from ClassDate.scheduleId
 * @param date       the day, e.g. 2026-12-08
 */
public record ClassPick(@NotNull Long scheduleId, @NotNull LocalDate date) {
}
