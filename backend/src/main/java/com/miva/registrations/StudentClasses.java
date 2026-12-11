package com.miva.registrations;

import java.util.List;

/**
 * Reply to POST /api/reschedule/lookup: the student found by email or name, and their upcoming classes.
 * Mirrored by StudentClasses in frontend/src/types.ts. Only the first name is sent back, no contact details.
 *
 * @param firstName to greet them
 * @param classes   upcoming booked classes, soonest first (empty = nothing to reschedule)
 */
public record StudentClasses(String firstName, List<ScheduledClass> classes) {
}
