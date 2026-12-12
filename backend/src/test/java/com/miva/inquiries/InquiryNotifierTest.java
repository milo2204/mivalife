package com.miva.inquiries;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;

import com.miva.domain.InquiryEntity;
import com.miva.mail.CancellationPolicy;
import com.miva.mail.EmailLayout;
import com.miva.mail.MailParts;

import jakarta.mail.Session;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;

/** Plain unit tests: no database and no real SMTP server needed. */
class InquiryNotifierTest {

    private final JavaMailSender sender = mock(JavaMailSender.class);
    private final InquiryEntity inquiry =
            new InquiryEntity("Ana\r\nBcc: spam@example.com", "ana@example.com", null, "Bachata",
                    "Is bachata OK for beginners?\n<script>alert(1)</script>");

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

    @Test
    void buildsAnEmailTheOwnerCanReplyTo() throws Exception {
        InquiryNotifier notifier = new InquiryNotifier(provider(sender), "owner@example.com, helper@example.com",
                "studio@example.com", "America/New_York");

        MimeMessage mail = notifier.message(sender, inquiry);

        assertThat(mail.getAllRecipients()).extracting(a -> ((InternetAddress) a).getAddress())
                .containsExactly("owner@example.com", "helper@example.com");
        assertThat(((InternetAddress) mail.getFrom()[0]).getAddress()).isEqualTo("studio@example.com");
        assertThat(((InternetAddress) mail.getReplyTo()[0]).getAddress()).isEqualTo("ana@example.com");
        // A line break typed into the name can't add a header line
        assertThat(mail.getSubject()).isEqualTo("New MIVA inquiry from Ana Bcc: spam@example.com (Bachata)");
        assertThat(MailParts.plain(mail)).contains("Is bachata OK for beginners?", "Phone:       -",
                        "Interested:  Bachata")
                .endsWith(CancellationPolicy.TEXT);
    }

    @Test
    void htmlVersionHasTheMivaLifeLookAndEscapesTheMessage() throws Exception {
        MimeMessage mail = new InquiryNotifier(provider(sender), "owner@example.com", "", "America/New_York")
                .message(sender, inquiry);

        assertThat(MailParts.html(mail))
                .contains("background: " + EmailLayout.OLIVE_DARK, "New message from the website",
                        "Is bachata OK for beginners?<br>&lt;script&gt;", CancellationPolicy.HTML)
                .doesNotContain("<script>");
    }

    @Test
    void sendsWhenARecipientIsSet() {
        new InquiryNotifier(provider(sender), "owner@example.com", "", "America/New_York").newInquiry(inquiry);

        verify(sender).send(any(MimeMessage.class));
    }

    @Test
    void staysQuietWithoutARecipient() {
        new InquiryNotifier(provider(sender), "", "", "America/New_York").newInquiry(inquiry);

        verify(sender, never()).send(any(MimeMessage.class));
    }

    @Test
    void staysQuietWithoutAnSmtpServer() {
        assertThatNoException().isThrownBy(() ->
                new InquiryNotifier(provider(null), "owner@example.com", "", "America/New_York").newInquiry(inquiry));
    }

    @Test
    void aMailFailureIsOnlyLogged() {
        doThrow(new MailSendException("SMTP down")).when(sender).send(any(MimeMessage.class));

        assertThatNoException().isThrownBy(() ->
                new InquiryNotifier(provider(sender), "owner@example.com", "", "America/New_York").newInquiry(inquiry));
    }
}
