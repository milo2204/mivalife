package com.miva.inquiries;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

/**
 * Receives contact-form messages.
 *
 * For now each inquiry is written to the application log, which you can read on
 * the server with: journalctl -u miva | grep INQUIRY
 * Next step: save to PostgreSQL and/or send an email notification.
 */
@RestController
@RequestMapping("/api/inquiries")
public class InquiryController {

    private static final Logger log = LoggerFactory.getLogger(InquiryController.class);

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public InquiryResponse create(@Valid @RequestBody Inquiry inquiry) {
        log.info("INQUIRY name='{}' email='{}' phone='{}' interestedIn='{}' message='{}'",
                inquiry.name(), inquiry.email(), inquiry.phone(), inquiry.interestedIn(),
                inquiry.message().replaceAll("\\s+", " "));
        return InquiryResponse.received();
    }
}
