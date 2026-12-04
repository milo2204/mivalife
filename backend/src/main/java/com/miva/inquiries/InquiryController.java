package com.miva.inquiries;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.miva.domain.InquiryEntity;
import com.miva.domain.InquiryRepository;

import jakarta.validation.Valid;

/**
 * Receives contact-form messages, saves them in the inquiry table and emails the studio
 * (see InquiryNotifier; off until MIVA_NOTIFY_TO and SPRING_MAIL_HOST are set).
 * To see new ones on the server:
 *   sudo -u postgres psql miva -c "SELECT created_at, name, email, interested_in, message FROM inquiry WHERE status = 'NEW' ORDER BY created_at DESC;"
 */
@RestController
@RequestMapping("/api/inquiries")
public class InquiryController {

    private static final Logger log = LoggerFactory.getLogger(InquiryController.class);

    private final InquiryRepository inquiries;
    private final InquiryNotifier notifier;

    public InquiryController(InquiryRepository inquiries, InquiryNotifier notifier) {
        this.inquiries = inquiries;
        this.notifier = notifier;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public InquiryResponse create(@Valid @RequestBody Inquiry inquiry) {
        InquiryEntity saved = inquiries.save(new InquiryEntity(
                inquiry.name().trim(),
                inquiry.email().trim(),
                blankToNull(inquiry.phone()),
                blankToNull(inquiry.interestedIn()),
                inquiry.message().trim()));
        log.info("INQUIRY #{} from '{}' <{}> about '{}'",
                saved.getId(), saved.getName(), saved.getEmail(), saved.getInterestedIn());
        notifier.newInquiry(saved);   // runs in the background; a mail problem never fails the form
        return InquiryResponse.received();
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
