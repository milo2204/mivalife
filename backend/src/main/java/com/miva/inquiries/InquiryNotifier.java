package com.miva.inquiries;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import com.miva.domain.InquiryEntity;
import com.miva.mail.CancellationPolicy;
import com.miva.mail.EmailLayout;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;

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

    @Async
    public void newInquiry(InquiryEntity inquiry) {
        JavaMailSender sender = mailSender.getIfAvailable();
        if (to.isEmpty() || sender == null) {
            log.debug("Inquiry email is off (set MIVA_NOTIFY_TO and SPRING_MAIL_HOST to turn it on)");
            return;
        }
        try {
            sender.send(message(sender, inquiry));
            log.info("INQUIRY #{} emailed to {}", inquiry.getId(), to);
        } catch (MailException | MessagingException e) {
            log.error("INQUIRY #{} saved, but the notification email to {} failed: {}",
                    inquiry.getId(), to, e.getMessage());
        }
    }

    /** Plain text plus the MIVA LIFE HTML version (EmailLayout); mail apps show the HTML one. */
    MimeMessage message(JavaMailSender sender, InquiryEntity inquiry) throws MessagingException {
        MimeMessage message = sender.createMimeMessage();
        MimeMessageHelper mail = new MimeMessageHelper(message, true, "UTF-8");
        mail.setTo(to.split("\\s*,\\s*"));
        if (!from.isEmpty()) {
            mail.setFrom(from);
        }
        mail.setReplyTo(inquiry.getEmail());
        String about = inquiry.getInterestedIn() == null ? "" : " (" + oneLine(inquiry.getInterestedIn()) + ")";
        mail.setSubject("New MIVA inquiry from " + oneLine(inquiry.getName()) + about);
        String received = WHEN.format(inquiry.getCreatedAt().atZone(zone));
        String html = EmailLayout.page("New message from the website",
                EmailLayout.p("Someone sent the contact form on the website.")
                        + EmailLayout.details("Name", inquiry.getName(), "Email", inquiry.getEmail(),
                                "Phone", orDash(inquiry.getPhone()), "Interested in", orDash(inquiry.getInterestedIn()),
                                "Received", received)
                        + EmailLayout.subheading("Message")
                        + EmailLayout.box(EmailLayout.escape(inquiry.getMessage()).replace("\r\n", "\n")
                                .replace("\n", "<br>"), EmailLayout.Tone.OK)
                        + EmailLayout.note("Reply to this email to answer " + EmailLayout.escape(inquiry.getName())
                                + " directly. Inquiry #" + inquiry.getId() + " in the database."));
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
                received,
                inquiry.getMessage(),
                inquiry.getName(),
                inquiry.getId()) + CancellationPolicy.TEXT, html);
        EmailLayout.addLogo(mail);
        return message;
    }

    /** Keeps form text from adding lines to the email headers. */
    private static String oneLine(String value) {
        return value.replaceAll("[\\r\\n\\t]+", " ").strip();
    }

    private static String orDash(String value) {
        return value == null ? "-" : value;
    }
}
