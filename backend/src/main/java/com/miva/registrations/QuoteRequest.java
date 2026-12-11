package com.miva.registrations;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Body of POST /api/registrations/quote: what these picks would cost. Mirrored by QuoteRequest in
 * frontend/src/types.ts.
 *
 * @param email decides the free first class (a class this email never took has its first date free);
 *              blank = treated as a new student
 */
public record QuoteRequest(
        @NotEmpty @Size(max = 30) List<@Valid @NotNull ClassPick> picks,
        @Email @Size(max = 200) String email) {
}
