package com.miva.registrations;

import java.time.YearMonth;
import java.time.format.DateTimeParseException;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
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
    private final RegistrationMailer mailer;

    public RegistrationController(Registrations registrations, RegistrationMailer mailer) {
        this.registrations = registrations;
        this.mailer = mailer;
    }

    @GetMapping("/dates")
    public ClassMonth dates(@PathVariable String id, @RequestParam(required = false) String month) {
        return registrations.datesIn(id, parseMonth(month));
    }

    @PostMapping(path = "/registrations", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public RegistrationResponse register(@PathVariable String id, @Valid @RequestBody Registration registration) {
        return book(id, registration, null);
    }

    /** Multipart: a "registration" JSON part and the Zelle "receipt" image (emailed, never saved). */
    @PostMapping(path = "/registrations", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public RegistrationResponse registerWithReceipt(@PathVariable String id,
                                                    @Valid @RequestPart("registration") Registration registration,
                                                    @RequestPart(name = "receipt", required = false) MultipartFile receipt) {
        return book(id, registration, ReceiptFile.from(receipt));
    }

    /** Books (its own transaction, committed on return), then emails in the background. */
    private RegistrationResponse book(String id, Registration registration, ReceiptFile receipt) {
        RegistrationResponse result = registrations.register(id, registration, receipt);
        mailer.registered(result, student(registration), receipt);
        return result;
    }

    static RegistrationMailer.Student student(Registration r) {
        return new RegistrationMailer.Student((r.firstName().trim() + " " + r.lastName().trim()), r.email().trim(),
                r.phone());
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
