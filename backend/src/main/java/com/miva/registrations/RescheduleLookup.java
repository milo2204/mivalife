package com.miva.registrations;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request body of POST /api/reschedule/lookup. Mirrored by RescheduleLookup in frontend/src/types.ts.
 *
 * @param query the email the student registered with, or their first and last name
 */
public record RescheduleLookup(@NotBlank @Size(max = 200) String query) {
}
