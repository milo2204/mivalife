package com.miva.registrations;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.mail.javamail.JavaMailSender;

import com.miva.domain.PaymentMethod;
import com.miva.mail.CancellationPolicy;
import com.miva.mail.EmailLayout;

import jakarta.mail.BodyPart;
import jakarta.mail.Part;
import jakarta.mail.Session;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimeMultipart;

/** Plain unit tests: no database and no real SMTP server needed. */
class RegistrationMailerTest {

    private final JavaMailSender sender = mock(JavaMailSender.class);
    private final RegistrationMailer mailer = new RegistrationMailer(provider(sender), "info@miva-life.com", "studio@example.com");
    private final RegistrationMailer.Student ana = new RegistrationMailer.Student("Ana Lopez", "ana@example.com", "407-555-0100");
    private final ReceiptFile receipt = ReceiptFile.of(new byte[] {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 1, 2});

    {
        when(sender.createMimeMessage()).thenAnswer(i -> new MimeMessage((Session) null));
    }

    private static ObjectProvider<JavaMailSender> provider(JavaMailSender sender) {
        StaticListableBeanFactory beans = new StaticListableBeanFactory();
        if (sender != null) {
            beans.addBean("mailSender", sender);
        }
        return beans.getBeanProvider(JavaMailSender.class);
    }

    /** A first-time student: 5 Bachata dates (free + a bundle of 4) and 1 Ballet date. */
    private static RegistrationResponse result(PaymentMethod method) {
        List<BookedDate> dates = new ArrayList<>();
        dates.add(date("2027-03-02", "Bachata", "0.00", Rate.FREE_FIRST_CLASS, null));
        dates.add(date("2027-03-03", "Ballet", "25.00", Rate.REGULAR, null));
        dates.add(date("2027-03-05", "Bachata", "16.00", Rate.FOUR_CLASS_RATE, 1));
        dates.add(date("2027-03-09", "Bachata", "16.00", Rate.FOUR_CLASS_RATE, 1));
        dates.add(date("2027-03-12", "Bachata", "16.00", Rate.FOUR_CLASS_RATE, 1));
        dates.add(date("2027-03-16", "Bachata", "16.00", Rate.FOUR_CLASS_RATE, 1));
        return new RegistrationResponse("registered", "Bachata and Ballet", dates, new BigDecimal("89.00"), method,
                method == PaymentMethod.ZELLE);
    }

    private static BookedDate date(String day, String className, String price, Rate rate, Integer bundle) {
        return new BookedDate(LocalDate.parse(day), "7:30 PM", Instant.parse(day + "T23:30:00Z"), className,
                new BigDecimal(price), rate, bundle);
    }

    @Test
    void studioGetsTheZelleReceiptAttached() throws Exception {
        MimeMessage mail = mailer.studioMessage(sender, result(PaymentMethod.ZELLE), ana, receipt);

        assertThat(mail.getAllRecipients()).extracting(a -> ((InternetAddress) a).getAddress())
                .containsExactly("info@miva-life.com");
        assertThat(((InternetAddress) mail.getReplyTo()[0]).getAddress()).isEqualTo("ana@example.com");
        assertThat(mail.getSubject()).isEqualTo("Zelle payment received: Ana Lopez, Bachata and Ballet");
        assertThat(text(mail)).contains("Ana Lopez paid through Zelle", "407-555-0100", "TOTAL");

        BodyPart attachment = attachment(mail);
        assertThat(attachment.getFileName()).isEqualTo("zelle-receipt.png");
        assertThat(attachment.getContentType()).startsWith("image/png");
    }

    @Test
    void studentConfirmationHasTheSummary() throws Exception {
        MimeMessage mail = mailer.studentMessage(sender, result(PaymentMethod.ZELLE), ana);

        assertThat(mail.getAllRecipients()).extracting(a -> ((InternetAddress) a).getAddress())
                .containsExactly("ana@example.com");
        assertThat(mail.getSubject()).isEqualTo("You're registered at MIVA LIFE: Bachata and Ballet");
        assertThat(text(mail)).contains("We have received your request. We will confirm your registration shortly. "
                        + "Please be attentive to your email.",
                "Bachata (5 classes)", "Tuesday, March 2 at 7:30 PM", "Bachata - 4-class bundle", "Subtotal",
                "$64.00", "Ballet - Wed, Mar 3 - 7:30 PM", "$89.00");
        // Not confirmed yet, so no "see you at the studio"
        assertThat(part(mail, "text/plain")).doesNotContain("See you at the studio", "arrive 10 minutes early");
        assertThat(part(mail, "text/html")).doesNotContain("See you at the studio", "arrive 10 minutes early");
    }

    @Test
    void inPersonConfirmationStillSaysSeeYouAtTheStudio() throws Exception {
        MimeMessage mail = mailer.studentMessage(sender, result(PaymentMethod.IN_PERSON), ana);

        assertThat(part(mail, "text/plain")).contains("See you at the studio. Please arrive 10 minutes early.");
    }

    @Test
    void everyEmailEndsWithTheCancellationPolicy() throws Exception {
        MimeMessage student = mailer.studentMessage(sender, result(PaymentMethod.IN_PERSON), ana);
        assertThat(part(student, "text/plain")).endsWith(CancellationPolicy.TEXT);
        assertThat(part(student, "text/html")).contains(CancellationPolicy.HTML);

        MimeMessage inPerson = mailer.studioInPersonMessage(sender, result(PaymentMethod.IN_PERSON), ana);
        assertThat(part(inPerson, "text/plain")).endsWith(CancellationPolicy.TEXT);
        assertThat(part(inPerson, "text/html")).contains(CancellationPolicy.HTML);
        MimeMessage zelle = mailer.studioMessage(sender, result(PaymentMethod.ZELLE), ana, receipt);
        assertThat(part(zelle, "text/plain")).contains(CancellationPolicy.TEXT);
        assertThat(part(zelle, "text/html")).contains(CancellationPolicy.HTML);
    }

    @Test
    void everyRegistrationEmailHasTheMivaLifeLook() throws Exception {
        List<MimeMessage> mails = List.of(
                mailer.studentMessage(sender, result(PaymentMethod.IN_PERSON), ana),
                mailer.studentMessage(sender, result(PaymentMethod.ZELLE), ana),
                mailer.studioInPersonMessage(sender, result(PaymentMethod.IN_PERSON), ana),
                mailer.studioMessage(sender, result(PaymentMethod.ZELLE), ana, receipt));
        for (MimeMessage mail : mails) {
            // Header with the logo image, olive accent, beige background, dark olive footer
            assertThat(part(mail, "text/html")).contains("src=\"cid:" + EmailLayout.LOGO_ID + "\"",
                    "background: " + EmailLayout.OLIVE_DARK, "background: " + EmailLayout.OLIVE,
                    "background: " + EmailLayout.BEIGE).doesNotContain("MIVA LIFE</span>");
            // The logo travels inside the email, as the PNG the header points to
            BodyPart logo = inline(mail, "<" + EmailLayout.LOGO_ID + ">");
            assertThat(logo.getContentType()).startsWith("image/png");
            assertThat(logo.getInputStream().readAllBytes()).startsWith((byte) 0x89, (byte) 'P', (byte) 'N', (byte) 'G');
        }
        // The studio still gets the receipt attached
        assertThat(attachment(mails.get(3)).getFileName()).isEqualTo("zelle-receipt.png");
    }

    @Test
    void summaryBundlesOnlyFullGroupsOfFour() {
        String summary = RegistrationMailer.summary(result(PaymentMethod.IN_PERSON));

        assertThat(summary).containsOnlyOnce("4-class bundle");
        // The free first date is not in the bundle: it is listed on its own
        assertThat(summary).containsPattern("Bachata - Tue, Mar 2 - 7:30 PM\\s+Free");
    }

    @Test
    void summaryNamesEachClassOfAMixedBundle() {
        List<BookedDate> dates = List.of(
                date("2027-03-02", "Bachata", "16.00", Rate.FOUR_CLASS_RATE, 1),
                date("2027-03-03", "Salsa", "16.00", Rate.FOUR_CLASS_RATE, 1),
                date("2027-03-05", "Bachata", "16.00", Rate.FOUR_CLASS_RATE, 1),
                date("2027-03-10", "Salsa", "16.00", Rate.FOUR_CLASS_RATE, 1));
        RegistrationResponse mixed = new RegistrationResponse("registered", "Bachata and Salsa", dates,
                new BigDecimal("64.00"), PaymentMethod.IN_PERSON, false);

        String summary = RegistrationMailer.summary(mixed);

        assertThat(summary).containsOnlyOnce("4-class bundle").doesNotContain("Bachata - 4-class bundle");
        assertThat(summary).containsPattern("Salsa - Wed, Mar 3 - 7:30 PM\\s+\\$16.00");
    }

    @Test
    void inPersonSaysHowMuchToPayAtTheStudio() throws Exception {
        MimeMessage mail = mailer.studentMessage(sender, result(PaymentMethod.IN_PERSON), ana);

        assertThat(text(mail)).contains("please pay $89.00 at the studio before your first class");
    }

    @Test
    void inPersonHasTheAvailabilityReminderInBold() throws Exception {
        MimeMessage mail = mailer.studentMessage(sender, result(PaymentMethod.IN_PERSON), ana);

        // Bold, with only "your reservation is subject to availability" in red
        assertThat(part(mail, "text/html")).contains("<p><strong>When selecting in-person payment, "
                + "<span style=\"color: #b3261e;\">your reservation is subject to availability</span>"
                + ", as spots are confirmed in the order payments are received.</strong></p>");
        assertThat(part(mail, "text/plain")).contains("REMINDER: " + RegistrationMailer.IN_PERSON_REMINDER);
    }

    @Test
    void inPersonKeepsTheRegisteredWording() throws Exception {
        MimeMessage mail = mailer.studentMessage(sender, result(PaymentMethod.IN_PERSON), ana);

        assertThat(text(mail)).contains("You're registered! You chose to pay in person")
                .doesNotContain("We will confirm your registration shortly");
    }

    @Test
    void zelleHasNoAvailabilityReminder() throws Exception {
        MimeMessage mail = mailer.studentMessage(sender, result(PaymentMethod.ZELLE), ana);

        assertThat(text(mail)).doesNotContain(RegistrationMailer.IN_PERSON_REMINDER);
    }

    @Test
    void htmlEmailEscapesTheStudentsName() throws Exception {
        RegistrationMailer.Student sneaky = new RegistrationMailer.Student("<b>Ana</b>", "ana@example.com", null);

        MimeMessage mail = mailer.studentMessage(sender, result(PaymentMethod.IN_PERSON), sneaky);

        assertThat(part(mail, "text/html")).contains("Hi &lt;b&gt;Ana&lt;/b&gt;,").doesNotContain("<b>Ana</b>");
    }

    /** The body part of this type (e.g. "text/html"), searching nested multiparts. */
    private static String part(MimeMessage mail, String type) throws Exception {
        mail.saveChanges();
        String found = partOf(mail, type);
        if (found == null) {
            throw new AssertionError("no " + type + " part");
        }
        return found;
    }

    private static String partOf(Part part, String type) throws Exception {
        if (part.isMimeType(type) && !Part.ATTACHMENT.equalsIgnoreCase(part.getDisposition())) {
            return (String) part.getContent();
        }
        if (part.getContent() instanceof MimeMultipart multipart) {
            for (int i = 0; i < multipart.getCount(); i++) {
                String found = partOf(multipart.getBodyPart(i), type);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    @Test
    void zelleAndInPersonBothEmailTheStudioAndTheStudent() {
        mailer.registered(result(PaymentMethod.ZELLE), ana, receipt);
        verify(sender, times(2)).send(any(MimeMessage.class));

        JavaMailSender other = mock(JavaMailSender.class);
        when(other.createMimeMessage()).thenAnswer(i -> new MimeMessage((Session) null));
        new RegistrationMailer(provider(other), "info@miva-life.com", "").registered(result(PaymentMethod.IN_PERSON), ana, null);
        verify(other, times(2)).send(any(MimeMessage.class));
    }

    @Test
    void aNewStudentAlsoEmailsTheStudioEvenForAFreeClass() throws Exception {
        RegistrationResponse free = result(null);
        RegistrationResponse firstTime = new RegistrationResponse(free.status(), free.className(), free.dates(),
                free.total(), null, false, true);

        mailer.registered(firstTime, ana, null);
        verify(sender, times(2)).send(any(MimeMessage.class));

        MimeMessage mail = mailer.studioNewStudentMessage(sender, firstTime, ana);
        assertThat(mail.getAllRecipients()).extracting(a -> ((InternetAddress) a).getAddress())
                .containsExactly("info@miva-life.com");
        assertThat(((InternetAddress) mail.getReplyTo()[0]).getAddress()).isEqualTo("ana@example.com");
        assertThat(mail.getSubject()).isEqualTo("New student: Ana Lopez, Bachata and Ballet");
        assertThat(text(mail)).contains("registered for the first time", "Ana Lopez", "ana@example.com",
                "407-555-0100", "Nothing to pay (free class)", "Bachata (5 classes)", "TOTAL");
        assertThat(part(mail, "text/plain")).endsWith(CancellationPolicy.TEXT);
    }

    @Test
    void aNewStudentPayingByZelleGetsBothStudioEmails() {
        RegistrationResponse zelle = result(PaymentMethod.ZELLE);
        mailer.registered(new RegistrationResponse(zelle.status(), zelle.className(), zelle.dates(), zelle.total(),
                PaymentMethod.ZELLE, true, true), ana, receipt);

        verify(sender, times(3)).send(any(MimeMessage.class));
    }

    @Test
    void freeClassesOnlyEmailTheStudent() {
        mailer.registered(result(null), ana, null);

        verify(sender, times(1)).send(any(MimeMessage.class));
    }

    @Test
    void studioGetsEverythingAboutAnInPersonRegistration() throws Exception {
        MimeMessage mail = mailer.studioInPersonMessage(sender, result(PaymentMethod.IN_PERSON), ana);

        assertThat(mail.getAllRecipients()).extracting(a -> ((InternetAddress) a).getAddress())
                .containsExactly("info@miva-life.com");
        assertThat(((InternetAddress) mail.getReplyTo()[0]).getAddress()).isEqualTo("ana@example.com");
        assertThat(mail.getSubject()).isEqualTo("In-person registration: Ana Lopez, Bachata and Ballet ($89.00 to collect)");
        assertThat(text(mail)).contains("chose to pay in person", "Nothing has been paid yet",
                "Ana Lopez", "ana@example.com", "407-555-0100", "Payment:     In person", "To collect:  $89.00",
                "Bachata (5 classes)", "Tuesday, March 2 at 7:30 PM", "Bachata - 4-class bundle", "$64.00",
                "Ballet - Wed, Mar 3 - 7:30 PM", "TOTAL", RegistrationMailer.IN_PERSON_REMINDER);
        assertThatThrownBy(() -> attachment(mail)).hasMessage("no attachment");
    }

    @Test
    void staysQuietWithoutAMailServer() {
        new RegistrationMailer(provider(null), "info@miva-life.com", "").registered(result(PaymentMethod.ZELLE), ana, receipt);

        verify(sender, never()).send(any(MimeMessage.class));
    }

    /** The plain-text body, whether the message is multipart or not. */
    private static String text(MimeMessage mail) throws Exception {
        mail.saveChanges();
        return textOf(mail);
    }

    private static String textOf(Part part) throws Exception {
        Object content = part.getContent();
        if (content instanceof String s) {
            return s;
        }
        if (!(content instanceof MimeMultipart)) {
            return ""; // the inline logo image
        }
        StringBuilder all = new StringBuilder();
        MimeMultipart multipart = (MimeMultipart) content;
        for (int i = 0; i < multipart.getCount(); i++) {
            BodyPart body = multipart.getBodyPart(i);
            if (!Part.ATTACHMENT.equalsIgnoreCase(body.getDisposition())) {
                all.append(textOf(body));
            }
        }
        return all.toString();
    }

    /** The body part with this Content-ID, searching nested multiparts. */
    private static BodyPart inline(MimeMessage mail, String contentId) throws Exception {
        mail.saveChanges();
        BodyPart found = inlineOf((MimeMultipart) mail.getContent(), contentId);
        if (found == null) {
            throw new AssertionError("no part " + contentId);
        }
        return found;
    }

    private static BodyPart inlineOf(MimeMultipart multipart, String contentId) throws Exception {
        for (int i = 0; i < multipart.getCount(); i++) {
            BodyPart body = multipart.getBodyPart(i);
            if (body instanceof jakarta.mail.internet.MimeBodyPart mime && contentId.equals(mime.getContentID())) {
                return body;
            }
            if (body.getContent() instanceof MimeMultipart nested) {
                BodyPart found = inlineOf(nested, contentId);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    private static BodyPart attachment(MimeMessage mail) throws Exception {
        mail.saveChanges();
        MimeMultipart multipart = (MimeMultipart) mail.getContent();
        for (int i = 0; i < multipart.getCount(); i++) {
            BodyPart body = multipart.getBodyPart(i);
            if (Part.ATTACHMENT.equalsIgnoreCase(body.getDisposition())) {
                return body;
            }
        }
        throw new AssertionError("no attachment");
    }
}
