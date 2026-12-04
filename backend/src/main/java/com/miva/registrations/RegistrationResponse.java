package com.miva.registrations;

import java.util.List;

/**
 * Reply to POST /api/classes/{id}/registrations. Mirrored by RegistrationResponse in frontend/src/types.ts.
 *
 * @param dates every date booked, soonest first
 */
public record RegistrationResponse(String status, String className, List<BookedDate> dates) {
}
