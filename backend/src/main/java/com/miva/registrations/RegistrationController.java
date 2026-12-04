package com.miva.registrations;

import java.time.YearMonth;
import java.time.format.DateTimeParseException;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import jakarta.validation.Valid;

/**
 * The "Register" button on each class card:
 *   GET  /api/classes/{id}/dates?month=2026-12   dates the student can pick in the calendar
 *   POST /api/classes/{id}/registrations         book one or more of those dates (all or none)
 * To see who is coming, see "Who is booked" in docs/database.md.
 */
@RestController
@RequestMapping("/api/classes/{id}")
public class RegistrationController {

    private final Registrations registrations;

    public RegistrationController(Registrations registrations) {
        this.registrations = registrations;
    }

    @GetMapping("/dates")
    public ClassMonth dates(@PathVariable String id, @RequestParam(required = false) String month) {
        return registrations.datesIn(id, parseMonth(month));
    }

    @PostMapping("/registrations")
    @ResponseStatus(HttpStatus.CREATED)
    public RegistrationResponse register(@PathVariable String id, @Valid @RequestBody Registration registration) {
        return registrations.register(id, registration);
    }

    private static YearMonth parseMonth(String month) {
        if (month == null || month.isBlank()) {
            return null;
        }
        try {
            return YearMonth.parse(month.trim());
        } catch (DateTimeParseException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "month must look like 2026-12");
        }
    }
}
