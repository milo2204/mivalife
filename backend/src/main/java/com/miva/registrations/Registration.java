package com.miva.registrations;

import java.time.LocalDate;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Body of POST /api/classes/{id}/registrations. Mirrored by Registration in frontend/src/types.ts. */
public record Registration(
        @NotNull Long scheduleId,
        @NotNull LocalDate date,
        @NotBlank @Size(max = 60) String firstName,
        @NotBlank @Size(max = 60) String lastName,
        @NotBlank @Email @Size(max = 200) String email,
        @Size(max = 30) String phone) {
}
