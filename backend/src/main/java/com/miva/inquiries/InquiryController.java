package com.miva.inquiries;

import java.time.Clock;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.miva.domain.InquiryEntity;
import com.miva.domain.InquiryRepository;
import com.miva.i18n.Lang;
import com.miva.privacy.Masked;
import com.miva.privacy.PrivacyPolicy;

import jakarta.validation.Valid;

/**
 * Receives contact-form messages, saves them in the inquiry table and emails the studio
 * (see InquiryNotifier; off until MIVA_NOTIFY_TO and SPRING_MAIL_HOST are set). The sender must tick
 * "I have read the privacy policy"; messages are deleted after a year (PrivacyCleanup).
 * To see new ones on the server:
 *   sudo -u postgres psql miva -c "SELECT created_at, name, email, interested_in, message FROM inquiry WHERE status = 'NEW' ORDER BY created_at DESC;"
 */
@RestController
@RequestMapping("/api/inquiries")
public class InquiryController {

    private static final Logger log = LoggerFactory.getLogger(InquiryController.class);

    private final InquiryRepository inquiries;
    private final InquiryNotifier notifier;
    private final Clock clock;

    public InquiryController(InquiryRepository inquiries, InquiryNotifier notifier, ObjectProvider<Clock> clock) {
        this.inquiries = inquiries;
        this.notifier = notifier;
        this.clock = clock.getIfAvailable(Clock::systemUTC);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public InquiryResponse create(@Valid @RequestBody Inquiry inquiry) {
        if (!inquiry.privacyAccepted()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, Lang.t(
                    "Please confirm you have read the privacy policy.",
                    "Por favor confirma que leíste la política de privacidad."));
        }
        InquiryEntity message = new InquiryEntity(
                inquiry.name().trim(),
                inquiry.email().trim(),
                blankToNull(inquiry.phone()),
                blankToNull(inquiry.interestedIn()),
                inquiry.message().trim());
        message.acceptPrivacyPolicy(clock.instant(), PrivacyPolicy.VERSION);
        InquiryEntity saved = inquiries.save(message);
        log.info("INQUIRY #{} from <{}> about '{}'", saved.getId(), Masked.email(saved.getEmail()),
                saved.getInterestedIn());
        notifier.newInquiry(saved);   // runs in the background; a mail problem never fails the form
        return InquiryResponse.received();
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
