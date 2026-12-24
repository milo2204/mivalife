package com.miva.registrations;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import com.miva.privacy.Masked;
import com.miva.domain.PaymentMethod;
import com.miva.mail.CancellationPolicy;
import com.miva.mail.EmailLayout;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;

/**
 * Emails sent once a registration is booked, in the background (the student never waits on SMTP):
 *   - to the studio (miva.payment.notify-to, info@miva-life.com) when the student paid through Zelle,
 *     with the receipt image attached: "this registration was paid". The image is only attached,
 *     never saved;
 *   - to the studio when the student will pay in person: everything they picked and the amount to
 *     collect at the studio;
 *   - to the studio when someone registers for the first time (an email address never seen before):
 *     "new student", with their contact details and what they booked, whatever they pay (also free);
 *   - to the student, a confirmation with the same information as the summary page.
 * Uses the same SMTP settings as the contact-form email (SPRING_MAIL_HOST ...); without them nothing
 * is sent. A failed email is logged: the registration stands.
 */
@Component
public class RegistrationMailer {

    private static final Logger log = LoggerFactory.getLogger(RegistrationMailer.class);
    private static final DateTimeFormatter LONG_DATE = DateTimeFormatter.ofPattern("EEEE, MMMM d", Locale.US);
    private static final DateTimeFormatter SHORT_DATE = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.US);

    private final ObjectProvider<JavaMailSender> mailSender;
    private final String studio;
    private final String from;

    public RegistrationMailer(ObjectProvider<JavaMailSender> mailSender,
                              @Value("${miva.payment.notify-to:info@miva-life.com}") String studio,
                              @Value("${miva.notify.from:}") String from) {
        this.mailSender = mailSender;
        this.studio = studio.trim();
        this.from = from.trim();
    }

    /** Who registered, as typed on the website. */
    public record Student(String name, String email, String phone) {
    }

    @Async
    public void registered(RegistrationResponse result, Student student, ReceiptFile receipt) {
        JavaMailSender sender = mailSender.getIfAvailable();
        if (sender == null) {
            log.debug("Registration emails are off (set SPRING_MAIL_HOST to turn them on)");
            return;
        }
        if (result.paymentMethod() == PaymentMethod.ZELLE && receipt != null && !studio.isEmpty()) {
            send(sender, "Zelle payment email to " + studio, () -> studioMessage(sender, result, student, receipt));
        }
        if (result.paymentMethod() == PaymentMethod.IN_PERSON && !studio.isEmpty()) {
            send(sender, "in-person registration email to " + studio, () -> studioInPersonMessage(sender, result, student));
        }
        if (result.newStudent() && !studio.isEmpty()) {
            send(sender, "new student email to " + studio, () -> studioNewStudentMessage(sender, result, student));
        }
        send(sender, "confirmation email to " + Masked.email(student.email()), () -> studentMessage(sender, result, student));
    }

    private interface Build {
        MimeMessage build() throws MessagingException;
    }

    private static void send(JavaMailSender sender, String what, Build build) {
        try {
            sender.send(build.build());
            log.info("REGISTRATION {} sent", what);
        } catch (MailException | MessagingException e) {
            log.error("REGISTRATION booked, but the {} failed: {}", what, e.getMessage());
        }
    }

    /** To the studio: a Zelle payment came in, with the receipt image attached. */
    MimeMessage studioMessage(JavaMailSender sender, RegistrationResponse result, Student student, ReceiptFile receipt)
            throws MessagingException {
        MimeMessage message = sender.createMimeMessage();
        MimeMessageHelper mail = new MimeMessageHelper(message, true, "UTF-8");
        mail.setTo(studio.split("\\s*,\\s*"));
        if (!from.isEmpty()) {
            mail.setFrom(from);
        }
        mail.setReplyTo(student.email());
        mail.setSubject("Zelle payment received: " + oneLine(student.name()) + ", " + oneLine(result.className()));
        String phone = student.phone() == null || student.phone().isBlank() ? "-" : student.phone();
        String plain = """
                %s paid through Zelle for the classes below. The receipt they uploaded is attached.
                Please check it against the studio's Zelle account.

                Name:   %s
                Email:  %s
                Phone:  %s

                %s
                --
                Reply to this email to answer %s directly.
                """.formatted(student.name(), student.name(), student.email(), phone,
                summary(result), student.name()) + CancellationPolicy.TEXT;
        String html = EmailLayout.page("Zelle payment received",
                EmailLayout.p("<strong>" + html(student.name()) + "</strong> paid through Zelle for the classes "
                        + "below. The receipt they uploaded is attached.")
                        + EmailLayout.box("Please check it against the studio's Zelle account.", EmailLayout.Tone.OK)
                        + EmailLayout.details("Name", student.name(), "Email", student.email(), "Phone", phone,
                                "Payment", "Zelle")
                        + EmailLayout.columns(summary(result))
                        + EmailLayout.note("Reply to this email to answer " + html(student.name()) + " directly."));
        mail.setText(plain, html);
        mail.addAttachment(receipt.fileName(), new ByteArrayResource(receipt.data()), receipt.contentType());
        EmailLayout.addLogo(mail);
        return message;
    }

    /** To the studio: someone registered for the first time; who they are and what they booked. */
    MimeMessage studioNewStudentMessage(JavaMailSender sender, RegistrationResponse result, Student student)
            throws MessagingException {
        MimeMessage message = sender.createMimeMessage();
        MimeMessageHelper mail = new MimeMessageHelper(message, true, "UTF-8");
        mail.setTo(studio.split("\\s*,\\s*"));
        if (!from.isEmpty()) {
            mail.setFrom(from);
        }
        mail.setReplyTo(student.email());
        mail.setSubject("New student: " + oneLine(student.name()) + ", " + oneLine(result.className()));
        String phone = student.phone() == null || student.phone().isBlank() ? "-" : student.phone();
        String payment = newStudentPayment(result);
        String html = EmailLayout.page("New student",
                EmailLayout.p("<strong>" + html(student.name()) + "</strong> registered for the first time. "
                        + "Welcome them at their first class!")
                        + EmailLayout.details("Name", student.name(), "Email", student.email(), "Phone", phone,
                                "Payment", payment)
                        + EmailLayout.columns(summary(result))
                        + EmailLayout.note("Reply to this email to answer " + html(student.name()) + " directly."));
        mail.setText("""
                %s registered for the first time. Welcome them at their first class!

                Name:     %s
                Email:    %s
                Phone:    %s
                Payment:  %s

                %s
                --
                Reply to this email to answer %s directly.
                """.formatted(student.name(), student.name(), student.email(), phone, payment,
                summary(result), student.name()) + CancellationPolicy.TEXT, html);
        EmailLayout.addLogo(mail);
        return message;
    }

    private static String newStudentPayment(RegistrationResponse result) {
        if (result.paymentMethod() == null) {
            return "Nothing to pay (free class)";
        }
        return result.paymentMethod() == PaymentMethod.ZELLE
                ? "Zelle (see the Zelle payment email)"
                : "In person (see the in-person registration email)";
    }

    /** To the studio: someone registered and will pay in person; everything they picked and what to collect. */
    MimeMessage studioInPersonMessage(JavaMailSender sender, RegistrationResponse result, Student student)
            throws MessagingException {
        MimeMessage message = sender.createMimeMessage();
        MimeMessageHelper mail = new MimeMessageHelper(message, true, "UTF-8");
        mail.setTo(studio.split("\\s*,\\s*"));
        if (!from.isEmpty()) {
            mail.setFrom(from);
        }
        mail.setReplyTo(student.email());
        String toCollect = result.total() == null ? "to be confirmed (a class has no price set)" : money(result.total());
        mail.setSubject("In-person registration: " + oneLine(student.name()) + ", " + oneLine(result.className())
                + (result.total() == null ? "" : " (" + money(result.total()) + " to collect)"));
        String phone = student.phone() == null || student.phone().isBlank() ? "-" : student.phone();
        String html = EmailLayout.page("New in-person registration",
                EmailLayout.p("<strong>" + html(student.name()) + "</strong> registered and chose to pay in person, "
                        + "at the studio before their first class. Nothing has been paid yet.")
                        + EmailLayout.details("Name", student.name(), "Email", student.email(), "Phone", phone,
                                "Payment", "In person", "To collect", toCollect)
                        + EmailLayout.columns(summary(result))
                        + EmailLayout.box("They were reminded: " + html(IN_PERSON_REMINDER), EmailLayout.Tone.WARNING)
                        + EmailLayout.note("Reply to this email to answer " + html(student.name()) + " directly."));
        mail.setText("""
                %s registered and chose to pay in person, at the studio before their first class.
                Nothing has been paid yet.

                Name:        %s
                Email:       %s
                Phone:       %s
                Payment:     In person
                To collect:  %s

                %s
                They were reminded: %s

                --
                Reply to this email to answer %s directly.
                """.formatted(student.name(), student.name(), student.email(), phone,
                toCollect, summary(result), IN_PERSON_REMINDER, student.name()) + CancellationPolicy.TEXT, html);
        EmailLayout.addLogo(mail);
        return message;
    }

    /**
     * Shown in bold in the in-person confirmation email, with only IN_PERSON_REMINDER_RED in red. Same
     * words as the In person box on the payment page (frontend/src/registration/PaymentPage.tsx):
     * change both together.
     */
    static final String IN_PERSON_REMINDER = "When selecting in-person payment, your reservation is subject to "
            + "availability, as spots are confirmed in the order payments are received.";
    static final String IN_PERSON_REMINDER_RED = "your reservation is subject to availability";

    /** The reminder as HTML: bold, with only its red part in red. */
    static String inPersonReminderHtml() {
        return "<p><strong>" + html(IN_PERSON_REMINDER).replace(html(IN_PERSON_REMINDER_RED),
                "<span style=\"color: #b3261e;\">" + html(IN_PERSON_REMINDER_RED) + "</span>") + "</strong></p>";
    }

    /**
     * To the student: what they booked and how they pay, like the summary page. Sent as plain text plus
     * an HTML version (mail apps show the HTML one), so the in-person reminder can be bold.
     */
    MimeMessage studentMessage(JavaMailSender sender, RegistrationResponse result, Student student)
            throws MessagingException {
        MimeMessage message = sender.createMimeMessage();
        MimeMessageHelper mail = new MimeMessageHelper(message, true, "UTF-8");
        mail.setTo(student.email());
        if (!from.isEmpty()) {
            mail.setFrom(from);
        }
        if (!studio.isEmpty()) {
            mail.setReplyTo(studio.split("\\s*,\\s*")[0]);
        }
        mail.setSubject("You're registered at MIVA LIFE: " + oneLine(result.className()));

        boolean inPerson = result.paymentMethod() == PaymentMethod.IN_PERSON;
        String greeting = "Hi " + student.name() + ",";
        // Zelle: the studio still has to check the payment before confirming
        String registered = result.paymentMethod() == PaymentMethod.ZELLE
                ? "We have received your request. We will confirm your registration shortly. "
                        + "Please be attentive to your email."
                : "You're registered! " + paymentLine(result);
        String summary = summary(result);
        // Not for Zelle: the registration isn't confirmed until the studio checks the payment
        String closing = result.paymentMethod() == PaymentMethod.ZELLE
                ? "" : "See you at the studio. Please arrive 10 minutes early.";

        String plain = greeting + "\n\n" + registered + "\n\n"
                + (inPerson ? "REMINDER: " + IN_PERSON_REMINDER + "\n\n" : "")
                + summary + "\n" + (closing.isEmpty() ? "" : closing + "\n\n") + "MIVA LIFE\n"
                + CancellationPolicy.TEXT;
        String html = EmailLayout.page(
                result.paymentMethod() == PaymentMethod.ZELLE ? "We received your request" : "You're registered!",
                EmailLayout.p(html(greeting))
                        + EmailLayout.p(html(registered))
                        + (inPerson ? EmailLayout.box(inPersonReminderHtml(), EmailLayout.Tone.WARNING) : "")
                        // The summary is laid out in columns, so keep its spacing
                        + EmailLayout.columns(summary)
                        + (closing.isEmpty() ? "" : EmailLayout.p(html(closing)))
                        + EmailLayout.signature());
        mail.setText(plain, html);
        EmailLayout.addLogo(mail);
        return message;
    }

    /** Escapes text typed by the student (their name) and our own text for HTML. */
    private static String html(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }

    /** How to pay, for in-person and free registrations (Zelle has its own wording). */
    private static String paymentLine(RegistrationResponse result) {
        if (result.paymentMethod() == PaymentMethod.IN_PERSON) {
            return result.total() == null
                    ? "You chose to pay in person: please pay at the studio before your first class."
                    : "You chose to pay in person: please pay " + money(result.total())
                    + " at the studio before your first class.";
        }
        return "There is nothing to pay: these are free first classes.";
    }

    /**
     * The summary page as text: the classes, then the cost (each 4-class bundle with its subtotal,
     * every other date on its own line) and the total.
     */
    static String summary(RegistrationResponse result) {
        StringBuilder text = new StringBuilder("YOUR CLASSES\n");
        Map<String, List<BookedDate>> byClass = new LinkedHashMap<>();
        result.dates().forEach(d -> byClass.computeIfAbsent(d.className(), k -> new ArrayList<>()).add(d));
        byClass.forEach((name, dates) -> {
            text.append("  ").append(name).append(" (").append(dates.size())
                    .append(dates.size() == 1 ? " class)\n" : " classes)\n");
            dates.forEach(d -> text.append("    ").append(d.date().format(LONG_DATE)).append(" at ")
                    .append(d.time()).append('\n'));
        });

        text.append("\nCOST\n");
        // A bundle's 4 dates may be of different classes (same prices): then each line names its class
        Map<Integer, List<BookedDate>> bundles = new TreeMap<>();
        result.dates().stream().filter(d -> d.bundle() != null)
                .forEach(d -> bundles.computeIfAbsent(d.bundle(), k -> new ArrayList<>()).add(d));
        bundles.forEach((number, inBundle) -> {
            boolean oneClass = inBundle.stream().map(BookedDate::className).distinct().count() == 1;
            text.append("  ").append(oneClass ? inBundle.getFirst().className() + " - " : "").append("4-class bundle")
                    .append(bundles.size() > 1 ? " " + number : "").append('\n');
            inBundle.forEach(d -> text.append(line("    " + (oneClass ? "" : d.className() + " - ")
                    + d.date().format(SHORT_DATE) + " - " + d.time(), price(d))));
            text.append(line("    Subtotal", sum(inBundle)));
        });
        result.dates().stream().filter(d -> d.bundle() == null).forEach(d -> text.append(
                line("  " + d.className() + " - " + d.date().format(SHORT_DATE) + " - " + d.time(), price(d))));
        text.append(line("TOTAL", result.total() == null ? "To be confirmed at the studio" : money(result.total())));
        return text.toString();
    }

    private static String line(String left, String right) {
        return String.format("%-44s %s%n", left, right);
    }

    private static String price(BookedDate d) {
        if (d.rate() == Rate.FREE_FIRST_CLASS) {
            return "Free";
        }
        return d.price() == null ? "To be confirmed" : money(d.price());
    }

    private static String sum(List<BookedDate> dates) {
        if (dates.stream().anyMatch(d -> d.price() == null)) {
            return "To be confirmed";
        }
        return money(dates.stream().map(BookedDate::price).reduce(BigDecimal.ZERO, BigDecimal::add));
    }

    private static String money(BigDecimal amount) {
        return NumberFormat.getCurrencyInstance(Locale.US).format(amount);
    }

    /** Keeps form text from adding lines to the email headers. */
    private static String oneLine(String value) {
        return value.replaceAll("[\\r\\n\\t]+", " ").strip();
    }
}
