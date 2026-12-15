package com.miva.admin;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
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
import com.miva.domain.PaymentStatus;
import com.miva.mail.CancellationPolicy;
import com.miva.mail.EmailLayout;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;

/**
 * Emails the student when an admin marks their payment on the "Registered students" page:
 *   - Paid (VERIFIED): the studio verified their payment;
 *   - Not paid (NOT_VERIFIED): the studio could not verify it, and they need to pay.
 * Sent in the background with the contact-form SMTP settings (SPRING_MAIL_HOST ...); without them
 * nothing is sent. Replies go to the studio (miva.payment.notify-to, info@miva-life.com).
 */
@Component
public class PaymentCheckMailer {

    private static final Logger log = LoggerFactory.getLogger(PaymentCheckMailer.class);
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.US);

    private final ObjectProvider<JavaMailSender> mailSender;
    private final String studio;
    private final String from;

    public PaymentCheckMailer(ObjectProvider<JavaMailSender> mailSender,
                              @Value("${miva.payment.notify-to:info@miva-life.com}") String studio,
                              @Value("${miva.notify.from:}") String from) {
        this.mailSender = mailSender;
        this.studio = studio.trim();
        this.from = from.trim();
    }

    /** One date the payment check covers. price null = to be confirmed. */
    public record CheckedDate(String className, LocalDate date, String time, BigDecimal price) {
    }

    /** Whether emails can be sent at all (an SMTP server is set). */
    public boolean isOn() {
        return mailSender.getIfAvailable() != null;
    }

    @Async
    public void paymentChecked(String name, String email, PaymentStatus status, List<CheckedDate> dates) {
        JavaMailSender sender = mailSender.getIfAvailable();
        if (sender == null || status == PaymentStatus.PENDING) {
            return;
        }
        String what = (status == PaymentStatus.VERIFIED ? "payment verified" : "payment not verified")
                + " email to " + Masked.email(email);
        try {
            sender.send(message(sender, name, email, status, dates));
            log.info("PAYMENT {} sent", what);
        } catch (MailException | MessagingException e) {
            log.error("PAYMENT marked, but the {} failed: {}", what, e.getMessage());
        }
    }

    MimeMessage message(JavaMailSender sender, String name, String email, PaymentStatus status, List<CheckedDate> dates)
            throws MessagingException {
        MimeMessage message = sender.createMimeMessage();
        MimeMessageHelper mail = new MimeMessageHelper(message, true, "UTF-8");
        mail.setTo(email);
        if (!from.isEmpty()) {
            mail.setFrom(from);
        }
        if (!studio.isEmpty()) {
            mail.setReplyTo(studio.split("\\s*,\\s*")[0]);
        }
        boolean paid = status == PaymentStatus.VERIFIED;
        mail.setSubject(paid ? "MIVA LIFE: we verified your payment" : "MIVA LIFE: we could not verify your payment");
        String total = totalOf(dates);
        String body = paid
                ? """
                Hi %s,

                Good news: the studio verified your payment%s for the classes below. You're all set.

                %s
                See you at the studio. Please arrive 10 minutes early.

                MIVA LIFE
                """.formatted(oneLine(name), total == null ? "" : " of " + total, lines(dates))
                : """
                Hi %s,

                We could not verify your payment for the classes below, so your spots are not confirmed yet.
                Please pay %s before your first class:
                  - at the studio, or
                  - through Zelle to MIVA LIFE LLC (identifier MIVALIFE), with your name in the memo.

                %s
                If you already paid, reply to this email with your receipt and we'll check it again.

                MIVA LIFE
                """.formatted(oneLine(name), total == null ? "the amount due" : total, lines(dates));
        String who = EmailLayout.escape(oneLine(name));
        String html = paid
                ? EmailLayout.page("Your payment is verified",
                        EmailLayout.p("Hi " + who + ",")
                                + EmailLayout.box("<strong>Good news:</strong> the studio verified your payment"
                                        + (total == null ? "" : " of <strong>" + total + "</strong>")
                                        + " for the classes below. You're all set.", EmailLayout.Tone.OK)
                                + EmailLayout.columns(lines(dates))
                                + EmailLayout.p("See you at the studio. Please arrive 10 minutes early.")
                                + EmailLayout.signature())
                : EmailLayout.page("We could not verify your payment",
                        EmailLayout.p("Hi " + who + ",")
                                + EmailLayout.box("We could not verify your payment for the classes below, so your "
                                        + "spots are <strong>not confirmed yet</strong>.", EmailLayout.Tone.WARNING)
                                + EmailLayout.p("Please pay <strong>" + (total == null ? "the amount due" : total)
                                        + "</strong> before your first class:")
                                + "<ul style=\"margin: 0 0 16px; padding-left: 22px;\">"
                                + "<li>at the studio, or</li>"
                                + "<li>through Zelle to MIVA LIFE LLC (identifier <strong>MIVALIFE</strong>), "
                                + "with your name in the memo.</li></ul>"
                                + EmailLayout.columns(lines(dates))
                                + EmailLayout.p("If you already paid, reply to this email with your receipt and "
                                        + "we'll check it again.")
                                + EmailLayout.signature());
        mail.setText(body + CancellationPolicy.TEXT, html);
        EmailLayout.addLogo(mail);
        return message;
    }

    /** "  Bachata - Tue, Jan 5 - 7:30 PM   $16.00" per date, then the total. */
    static String lines(List<CheckedDate> dates) {
        StringBuilder text = new StringBuilder("YOUR CLASSES\n");
        for (CheckedDate d : dates) {
            text.append("  ").append(oneLine(d.className())).append(" - ").append(d.date().format(DAY))
                    .append(" - ").append(d.time()).append("   ")
                    .append(d.price() == null ? "To be confirmed" : money(d.price())).append('\n');
        }
        String total = totalOf(dates);
        text.append("TOTAL   ").append(total == null ? "To be confirmed" : total).append('\n');
        return text.toString();
    }

    /** "$64.00", or null if a price is still to be confirmed. */
    static String totalOf(List<CheckedDate> dates) {
        if (dates.stream().anyMatch(d -> d.price() == null)) {
            return null;
        }
        return money(dates.stream().map(CheckedDate::price).reduce(BigDecimal.ZERO, BigDecimal::add));
    }

    private static String money(BigDecimal amount) {
        return NumberFormat.getCurrencyInstance(Locale.US).format(amount);
    }

    /** Keeps a name or class on one line (no header or layout tricks). */
    private static String oneLine(String value) {
        return value == null ? "" : value.replaceAll("[\\r\\n\\t]+", " ").strip();
    }
}
