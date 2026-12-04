package com.miva.inquiries;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import com.miva.domain.InquiryEntity;

/**
 * Emails the studio when someone sends the contact form.
 *
 * Off unless both are set (on the server, in /etc/miva/miva.env):
 *   MIVA_NOTIFY_TO     who gets the email, e.g. the studio owner's inbox
 *   SPRING_MAIL_HOST   the SMTP server (plus SPRING_MAIL_PORT/USERNAME/PASSWORD)
 * The email's Reply-To is the person who wrote, so "Reply" answers them directly.
 * The inquiry is always saved first; if sending fails it is only logged.
 */
@Component
public class InquiryNotifier {

    private static final Logger log = LoggerFactory.getLogger(InquiryNotifier.class);
    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("EEE MMM d, h:mm a z", Locale.US);

    private final ObjectProvider<JavaMailSender> mailSender;
    private final String to;
    private final String from;
    private final ZoneId zone;

    public InquiryNotifier(ObjectProvider<JavaMailSender> mailSender,
                           @Value("${miva.notify.to:}") String to,
                           @Value("${miva.notify.from:}") String from,
                           @Value("${miva.notify.time-zone:America/New_York}") String zone) {
        this.mailSender = mailSender;
        this.to = to.trim();
        this.from = from.trim();
        this.zone = ZoneId.of(zone);
    }

    /** One line in the log at startup saying whether the email is on, and if not, what is missing. */
    @EventListener(ApplicationReadyEvent.class)
    public void logSetup() {
        String missing = missingSettings();
        if (missing.isEmpty()) {
            log.info("INQUIRY email is ON: new inquiries go to {}", to);
        } else {
            log.warn("INQUIRY email is OFF: {} not set (see README, \"Email when someone sends the contact form\")", missing);
        }
    }

    @Async
    public void newInquiry(InquiryEntity inquiry) {
        JavaMailSender sender = mailSender.getIfAvailable();
        if (to.isEmpty() || sender == null) {
            log.info("INQUIRY #{} not emailed: {} not set", inquiry.getId(), missingSettings());
            return;
        }
        try {
            sender.send(message(inquiry));
            log.info("INQUIRY #{} emailed to {}", inquiry.getId(), to);
        } catch (MailException e) {
            log.error("INQUIRY #{} saved, but the notification email to {} failed: {}",
                    inquiry.getId(), to, e.getMessage());
        }
    }

    private String missingSettings() {
        StringBuilder missing = new StringBuilder();
        if (to.isEmpty()) {
            missing.append("MIVA_NOTIFY_TO");
        }
        if (mailSender.getIfAvailable() == null) {
            missing.append(missing.isEmpty() ? "" : " and ").append("SPRING_MAIL_HOST");
        }
        return missing.toString();
    }

    SimpleMailMessage message(InquiryEntity inquiry) {
        SimpleMailMessage mail = new SimpleMailMessage();
        mail.setTo(to.split("\\s*,\\s*"));
        if (!from.isEmpty()) {
            mail.setFrom(from);
        }
        mail.setReplyTo(inquiry.getEmail());
        String about = inquiry.getInterestedIn() == null ? "" : " (" + oneLine(inquiry.getInterestedIn()) + ")";
        mail.setSubject("New MIVA inquiry from " + oneLine(inquiry.getName()) + about);
        mail.setText("""
                New message from the website contact form.

                Name:        %s
                Email:       %s
                Phone:       %s
                Interested:  %s
                Received:    %s

                %s

                --
                Reply to this email to answer %s directly.
                Inquiry #%d in the database.
                """.formatted(
                inquiry.getName(),
                inquiry.getEmail(),
                orDash(inquiry.getPhone()),
                orDash(inquiry.getInterestedIn()),
                WHEN.format(inquiry.getCreatedAt().atZone(zone)),
                inquiry.getMessage(),
                inquiry.getName(),
                inquiry.getId()));
        return mail;
    }

    /** Keeps form text from adding lines to the email headers. */
    private static String oneLine(String value) {
        return value.replaceAll("[\\r\\n\\t]+", " ").strip();
    }

    private static String orDash(String value) {
        return value == null ? "-" : value;
    }
}
