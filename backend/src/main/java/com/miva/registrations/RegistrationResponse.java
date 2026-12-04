package com.miva.registrations;

import java.time.Instant;
import java.time.LocalDate;

/** Reply to POST /api/classes/{id}/registrations. Mirrored by RegistrationResponse in frontend/src/types.ts. */
public record RegistrationResponse(String status, String className, LocalDate date, String time, Instant startsAt) {
}
