package com.miva.registrations;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

/**
 * The "Reschedule Classes" button above the class list:
 *   POST /api/reschedule/lookup   {query}: the student with that email or name, and their upcoming classes
 *   POST /api/reschedule          move one of them to another date and time of the same class, then email the
 *                                 student and the studio
 * The new date comes from the class's calendar (GET /api/classes/{id}/dates). Rules: up to 30 days after
 * registering for the class, and up to 1 hour before it starts (see Registrations.reschedule).
 * POST, so the email or name isn't in URLs and server logs.
 */
@RestController
@RequestMapping("/api/reschedule")
public class RescheduleController {

    private final Registrations registrations;
    private final RescheduleMailer mailer;

    public RescheduleController(Registrations registrations, RescheduleMailer mailer) {
        this.registrations = registrations;
        this.mailer = mailer;
    }

    @PostMapping("/lookup")
    public StudentClasses lookup(@Valid @RequestBody RescheduleLookup lookup) {
        return registrations.findClasses(lookup.query());
    }

    /** Moves the class (its own transaction, committed on return), then emails in the background. */
    @PostMapping
    public RescheduleResult reschedule(@Valid @RequestBody RescheduleRequest request) {
        Registrations.Moved moved = registrations.reschedule(request);
        mailer.rescheduled(moved.fullName(), moved.email(), moved.result());
        return moved.result();
    }
}
