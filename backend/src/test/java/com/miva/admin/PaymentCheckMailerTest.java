package com.miva.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.mail.javamail.JavaMailSender;

import com.miva.domain.PaymentStatus;
import com.miva.mail.EmailLayout;
import com.miva.mail.MailParts;

import jakarta.mail.Session;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;

/** Plain unit tests: no database and no real SMTP server needed. */
class PaymentCheckMailerTest {

    private final JavaMailSender sender = mock(JavaMailSender.class);
    private final PaymentCheckMailer mailer = mailer(sender);
    private final List<PaymentCheckMailer.CheckedDate> dates = List.of(
            new PaymentCheckMailer.CheckedDate("Bachata", LocalDate.of(2027, 3, 5), "7:30 PM", new BigDecimal("20.00")),
            new PaymentCheckMailer.CheckedDate("Ballet", LocalDate.of(2027, 3, 9), "6:00 PM", new BigDecimal("25.00")));

    {
        when(sender.createMimeMessage()).thenAnswer(i -> new MimeMessage((Session) null));
    }

    private static PaymentCheckMailer mailer(JavaMailSender sender) {
        StaticListableBeanFactory beans = new StaticListableBeanFactory();
        if (sender != null) {
            beans.addBean("mailSender", sender);
        }
        return new PaymentCheckMailer(beans.getBeanProvider(JavaMailSender.class), "info@miva-life.com", "");
    }

    @Test
    void paidTellsTheStudentTheStudioVerifiedTheirPayment() throws Exception {
        MimeMessage mail = mailer.message(sender, "Ana", "ana@example.com", PaymentStatus.VERIFIED, dates);

        assertThat(((InternetAddress) mail.getAllRecipients()[0]).getAddress()).isEqualTo("ana@example.com");
        assertThat(((InternetAddress) mail.getReplyTo()[0]).getAddress()).isEqualTo("info@miva-life.com");
        assertThat(mail.getSubject()).isEqualTo("MIVA LIFE: we verified your payment");
        assertThat(MailParts.plain(mail)).contains("Hi Ana,", "the studio verified your payment of $45.00",
                "Bachata - Fri, Mar 5 - 7:30 PM   $20.00", "Ballet - Tue, Mar 9 - 6:00 PM   $25.00", "TOTAL   $45.00")
                .doesNotContain("could not verify")
                .endsWith(com.miva.mail.CancellationPolicy.TEXT);
        // The MIVA LIFE look, with the same information
        assertThat(MailParts.html(mail)).contains("background: " + EmailLayout.OLIVE_DARK, "Your payment is verified",
                "the studio verified your payment of <strong>$45.00</strong>", "Bachata - Fri, Mar 5 - 7:30 PM",
                com.miva.mail.CancellationPolicy.HTML);
    }

    @Test
    void notPaidAsksTheStudentToPay() throws Exception {
        MimeMessage mail = mailer.message(sender, "Ana", "ana@example.com", PaymentStatus.NOT_VERIFIED, dates);

        assertThat(mail.getSubject()).isEqualTo("MIVA LIFE: we could not verify your payment");
        assertThat(MailParts.html(mail)).contains("We could not verify your payment", "not confirmed yet",
                "Please pay <strong>$45.00</strong>", "MIVALIFE");
        assertThat(MailParts.plain(mail)).contains("We could not verify your payment",
                "Please pay $45.00 before your first class", "at the studio", "Zelle to MIVA LIFE LLC (identifier MIVALIFE)",
                "If you already paid, reply to this email with your receipt", "Bachata - Fri, Mar 5 - 7:30 PM");
    }

    @Test
    void aPriceToBeConfirmedHasNoTotal() {
        List<PaymentCheckMailer.CheckedDate> unknown = List.of(
                new PaymentCheckMailer.CheckedDate("Bachata", LocalDate.of(2027, 3, 5), "7:30 PM", null));

        assertThat(PaymentCheckMailer.totalOf(unknown)).isNull();
        assertThat(PaymentCheckMailer.lines(unknown)).contains("To be confirmed");
    }

    @Test
    void backToNotCheckedSendsNothing() {
        mailer.paymentChecked("Ana", "ana@example.com", PaymentStatus.PENDING, dates);

        verify(sender, never()).send(any(MimeMessage.class));
    }

    @Test
    void staysQuietWithoutAMailServer() {
        PaymentCheckMailer off = mailer(null);

        assertThat(off.isOn()).isFalse();
        off.paymentChecked("Ana", "ana@example.com", PaymentStatus.VERIFIED, dates);
    }
}
