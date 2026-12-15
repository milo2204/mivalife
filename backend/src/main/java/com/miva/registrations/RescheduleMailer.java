package com.miva.registrations;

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

import com.miva.privacy.Masked;
import com.miva.mail.CancellationPolicy;
import com.miva.mail.EmailLayout;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;

/**
 * After a student moves a class on the website ("Reschedule Classes"), emails:
 *   - the student: their class's new date and time;
 *   - the studio (miva.payment.notify-to, info@miva-life.com): who moved which class, from when to when.
 * Sent in the background with the contact-form SMTP settings (SPRING_MAIL_HOST ...); without them nothing is sent.
 */
@Component
public class RescheduleMailer {

    private static final Logger log = LoggerFactory.getLogger(RescheduleMailer.class);
    private static final DateTimeFormatter LONG_DATE = DateTimeFormatter.ofPattern("EEEE, MMMM d", Locale.US);

    private final ObjectProvider<JavaMailSender> mailSender;
    private final String studio;
    private final String from;

    public RescheduleMailer(ObjectProvider<JavaMailSender> mailSender,
                            @Value("${miva.payment.notify-to:info@miva-life.com}") String studio,
                            @Value("${miva.notify.from:}") String from) {
        this.mailSender = mailSender;
        this.studio = studio.trim();
        this.from = from.trim();
    }

    @Async
    public void rescheduled(String name, String email, RescheduleResult result) {
        JavaMailSender sender = mailSender.getIfAvailable();
        if (sender == null) {
            log.info("RESCHEDULED: no mail server set (SPRING_MAIL_HOST), so no email was sent");
            return;
        }
        send(sender, "class changed email to " + Masked.email(email), studentMessage(sender, name, email, result));
        if (!studio.isEmpty()) {
            send(sender, "class changed email to " + studio, studioMessage(sender, name, email, result));
        }
    }

    private static void send(JavaMailSender sender, String what, MessageBuilder message) {
        try {
            sender.send(message.build());
            log.info("RESCHEDULED: {} sent", what);
        } catch (MailException | MessagingException e) {
            log.error("RESCHEDULED, but the {} failed: {}", what, e.getMessage());
        }
    }

    @FunctionalInterface
    interface MessageBuilder {
        MimeMessage build() throws MessagingException;
    }

    MessageBuilder studentMessage(JavaMailSender sender, String name, String email, RescheduleResult r) {
        return () -> {
            MimeMessage message = sender.createMimeMessage();
            MimeMessageHelper mail = new MimeMessageHelper(message, true, "UTF-8");
            mail.setTo(email);
            if (!from.isEmpty()) {
                mail.setFrom(from);
            }
            if (!studio.isEmpty()) {
                mail.setReplyTo(studio.split("\\s*,\\s*")[0]);
            }
            mail.setSubject("MIVA LIFE: your " + oneLine(r.className()) + " class was changed");
            String html = EmailLayout.page("Your class was changed",
                    EmailLayout.p("Hi " + EmailLayout.escape(oneLine(name)) + ",")
                            + EmailLayout.p("Your <strong>" + EmailLayout.escape(r.className())
                                    + "</strong> class was changed.")
                            + changeTable(r)
                            + EmailLayout.p("Your payment stays the same. See you at the studio. "
                                    + "Please arrive 10 minutes early.")
                            + EmailLayout.signature());
            mail.setText("""
                    Hi %s,

                    Your %s class was changed.

                      Before:  %s at %s
                      Now:     %s at %s

                    Your payment stays the same. See you at the studio. Please arrive 10 minutes early.

                    MIVA LIFE
                    """.formatted(oneLine(name), r.className(), r.fromDate().format(LONG_DATE), r.fromTime(),
                    r.toDate().format(LONG_DATE), r.toTime()) + CancellationPolicy.TEXT, html);
            EmailLayout.addLogo(mail);
            return message;
        };
    }

    /** Before (struck through, gray) and Now (bold, in an olive box). */
    private static String changeTable(RescheduleResult r) {
        String before = EmailLayout.escape(r.fromDate().format(LONG_DATE) + " at " + r.fromTime());
        String now = EmailLayout.escape(r.toDate().format(LONG_DATE) + " at " + r.toTime());
        return EmailLayout.box("<table role=\"presentation\" cellpadding=\"0\" cellspacing=\"0\" border=\"0\">"
                + "<tr><td style=\"padding: 3px 18px 3px 0; font-size: 13px; font-weight: 600; color: "
                + EmailLayout.GRAY + ";\">Before</td>"
                + "<td style=\"padding: 3px 0; color: " + EmailLayout.GRAY + "; text-decoration: line-through;\">"
                + before + "</td></tr>"
                + "<tr><td style=\"padding: 3px 18px 3px 0; font-size: 13px; font-weight: 600; color: "
                + EmailLayout.OLIVE + ";\">Now</td>"
                + "<td style=\"padding: 3px 0;\"><strong>" + now + "</strong></td></tr></table>",
                EmailLayout.Tone.OK);
    }

    MessageBuilder studioMessage(JavaMailSender sender, String name, String email, RescheduleResult r) {
        return () -> {
            MimeMessage message = sender.createMimeMessage();
            MimeMessageHelper mail = new MimeMessageHelper(message, true, "UTF-8");
            mail.setTo(studio.split("\\s*,\\s*"));
            if (!from.isEmpty()) {
                mail.setFrom(from);
            }
            mail.setReplyTo(email);
            mail.setSubject("Class changed: " + oneLine(name) + ", " + oneLine(r.className()));
            String html = EmailLayout.page("A student changed a class",
                    EmailLayout.p("<strong>" + EmailLayout.escape(name) + "</strong> ("
                            + EmailLayout.escape(email) + ") changed their <strong>"
                            + EmailLayout.escape(r.className()) + "</strong> class on the website.")
                            + changeTable(r)
                            + EmailLayout.note("Reply to this email to answer " + EmailLayout.escape(name)
                                    + " directly."));
            mail.setText("""
                    %s (%s) changed their %s class on the website.

                      Before:  %s at %s
                      Now:     %s at %s

                    --
                    Reply to this email to answer %s directly.
                    """.formatted(name, email, r.className(), r.fromDate().format(LONG_DATE), r.fromTime(),
                    r.toDate().format(LONG_DATE), r.toTime(), name) + CancellationPolicy.TEXT, html);
            EmailLayout.addLogo(mail);
            return message;
        };
    }

    private static String oneLine(String value) {
        return value == null ? "" : value.replaceAll("[\\r\\n\\t]+", " ").strip();
    }
}
