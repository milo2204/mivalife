package com.miva.inquiries;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import com.miva.domain.InquiryEntity;

/** Plain unit tests: no database and no real SMTP server needed. */
class InquiryNotifierTest {

    private final JavaMailSender sender = mock(JavaMailSender.class);
    private final InquiryEntity inquiry =
            new InquiryEntity("Ana\r\nBcc: spam@example.com", "ana@example.com", null, "Bachata", "Is bachata OK for beginners?");

    private static ObjectProvider<JavaMailSender> provider(JavaMailSender sender) {
        StaticListableBeanFactory beans = new StaticListableBeanFactory();
        if (sender != null) {
            beans.addBean("mailSender", sender);
        }
        return beans.getBeanProvider(JavaMailSender.class);
    }

    @Test
    void buildsAnEmailTheOwnerCanReplyTo() {
        InquiryNotifier notifier = new InquiryNotifier(provider(sender), "owner@example.com, helper@example.com",
                "studio@example.com", "America/New_York");

        SimpleMailMessage mail = notifier.message(inquiry);

        assertThat(mail.getTo()).containsExactly("owner@example.com", "helper@example.com");
        assertThat(mail.getFrom()).isEqualTo("studio@example.com");
        assertThat(mail.getReplyTo()).isEqualTo("ana@example.com");
        // A line break typed into the name can't add a header line
        assertThat(mail.getSubject()).isEqualTo("New MIVA inquiry from Ana Bcc: spam@example.com (Bachata)");
        assertThat(mail.getText()).contains("Is bachata OK for beginners?", "Phone:       -", "Interested:  Bachata")
                .endsWith(com.miva.mail.CancellationPolicy.TEXT);
    }

    @Test
    void sendsWhenARecipientIsSet() {
        new InquiryNotifier(provider(sender), "owner@example.com", "", "America/New_York").newInquiry(inquiry);

        verify(sender).send(any(SimpleMailMessage.class));
    }

    @Test
    void staysQuietWithoutARecipient() {
        new InquiryNotifier(provider(sender), "", "", "America/New_York").newInquiry(inquiry);

        verify(sender, never()).send(any(SimpleMailMessage.class));
    }

    @Test
    void staysQuietWithoutAnSmtpServer() {
        assertThatNoException().isThrownBy(() ->
                new InquiryNotifier(provider(null), "owner@example.com", "", "America/New_York").newInquiry(inquiry));
    }

    @Test
    void aMailFailureIsOnlyLogged() {
        doThrow(new MailSendException("SMTP down")).when(sender).send(any(SimpleMailMessage.class));

        assertThatNoException().isThrownBy(() ->
                new InquiryNotifier(provider(sender), "owner@example.com", "", "America/New_York").newInquiry(inquiry));
    }
}
