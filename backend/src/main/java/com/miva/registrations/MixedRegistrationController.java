package com.miva.registrations;

import java.time.YearMonth;
import java.time.format.DateTimeParseException;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import jakarta.validation.Valid;

/**
 * The "Register mixed classes" button above the class list: one calendar with every class.
 *   GET  /api/calendar?month=2026-12   every class's bookable dates in the month
 *   POST /api/registrations            book dates of any classes at once (all or none): JSON, or
 *                                      multipart with a "registration" JSON part and the Zelle
 *                                      "receipt" image (emailed to the studio, never saved)
 *   POST /api/registrations/quote      what picks would cost, before booking (used by both register buttons)
 * Same rules as RegistrationController (open months, capacity, free first class per class).
 */
@RestController
@RequestMapping("/api")
public class MixedRegistrationController {

    private final Registrations registrations;
    private final RegistrationMailer mailer;

    public MixedRegistrationController(Registrations registrations, RegistrationMailer mailer) {
        this.registrations = registrations;
        this.mailer = mailer;
    }

    @GetMapping("/calendar")
    public ClassMonth calendar(@RequestParam(required = false) String month) {
        return registrations.calendarIn(parseMonth(month));
    }

    @PostMapping(path = "/registrations", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public RegistrationResponse register(@Valid @RequestBody Registration registration) {
        return book(registration, null);
    }

    @PostMapping(path = "/registrations", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public RegistrationResponse registerWithReceipt(@Valid @RequestPart("registration") Registration registration,
                                                    @RequestPart(name = "receipt", required = false) MultipartFile receipt) {
        return book(registration, ReceiptFile.from(receipt));
    }

    /** What the picks would cost (prices, free first class, 4-class rate); books nothing. */
    @PostMapping("/registrations/quote")
    public Quote quote(@Valid @RequestBody QuoteRequest request) {
        return registrations.quote(request);
    }

    /** Books (its own transaction, committed on return), then emails in the background. */
    private RegistrationResponse book(Registration registration, ReceiptFile receipt) {
        RegistrationResponse result = registrations.registerMixed(registration, receipt);
        mailer.registered(result, RegistrationController.student(registration), receipt);
        return result;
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
