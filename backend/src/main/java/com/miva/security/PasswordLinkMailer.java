package com.miva.security;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import com.miva.mail.EmailLayout;
import com.miva.security.PasswordLinks.PasswordLinkCreated;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;

/**
 * Emails a "set your password" link (PasswordLinks) once the change that made it is saved. The link
 * points to {miva.site-url}/reset-password.html: MIVA_SITE_URL must be the website's public address
 * (e.g. https://www.example.com), never taken from the request, so nobody can make the email link
 * elsewhere. Sent with the contact-form SMTP settings; without them nothing is sent (see isOn()).
 * The token is never logged.
 */
@Component
public class PasswordLinkMailer {

    private static final Logger log = LoggerFactory.getLogger(PasswordLinkMailer.class);

    private final ObjectProvider<JavaMailSender> mailSender;
    private final String siteUrl;
    private final String from;
    private final String studio;

    public PasswordLinkMailer(ObjectProvider<JavaMailSender> mailSender,
                              @Value("${miva.site-url}") String siteUrl,
                              @Value("${miva.notify.from:}") String from,
                              @Value("${miva.payment.notify-to:info@miva-life.com}") String studio) {
        this.mailSender = mailSender;
        this.siteUrl = siteUrl.trim().replaceAll("/+$", "");
        this.from = from.trim();
        this.studio = studio.trim();
    }

    /** Whether emails can be sent at all (an SMTP server is set). */
    public boolean isOn() {
        return mailSender.getIfAvailable() != null;
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void linkCreated(PasswordLinkCreated link) {
        JavaMailSender sender = mailSender.getIfAvailable();
        if (sender == null) {
            log.warn("PASSWORD link for <{}> not emailed: no SMTP server is set (SPRING_MAIL_HOST)", link.email());
            return;
        }
        try {
            sender.send(message(sender, link));
            log.info("PASSWORD link emailed to <{}>", link.email());
        } catch (MailException | MessagingException e) {
            log.error("PASSWORD link email to <{}> failed: {}", link.email(), e.getMessage());
        }
    }

    String linkFor(String token) {
        return siteUrl + "/reset-password.html?token=" + URLEncoder.encode(token, StandardCharsets.UTF_8);
    }

    MimeMessage message(JavaMailSender sender, PasswordLinkCreated link) throws MessagingException {
        MimeMessage message = sender.createMimeMessage();
        MimeMessageHelper mail = new MimeMessageHelper(message, true, "UTF-8");
        mail.setTo(link.email());
        if (!from.isEmpty()) {
            mail.setFrom(from);
        }
        if (!studio.isEmpty()) {
            mail.setReplyTo(studio.split("\\s*,\\s*")[0]);
        }
        String url = linkFor(link.token());
        long minutes = PasswordLinks.VALID_FOR.toMinutes();
        boolean welcome = link.newUser();
        String title = welcome ? "Welcome to MIVA LIFE" : "Reset your password";
        mail.setSubject(welcome ? "MIVA LIFE: set your password" : "MIVA LIFE: reset your password");

        // newUser false: "Reset Password" on the admin page's Users page
        String intro = welcome
                ? "An account was created for you on the MIVA LIFE studio page. Choose your password to sign in."
                : "The studio sent you this link to reset the password of your MIVA LIFE account. "
                        + "Choose a new password with it; until you do, your current password keeps working.";
        String action = welcome ? "Set my password" : "Reset my password";
        String expiry = "The link works once and expires in " + minutes + " minutes. If it has expired, ask the "
                + "studio to send you a new one.";
        String ignore = "If you didn't expect this email, you can ignore it: your account stays as it is.";

        String plain = "Hi " + link.firstName() + ",\n\n" + intro + "\n\n"
                + action + ": " + url + "\n\n"
                + expiry + "\n\n" + ignore + "\n\nMIVA LIFE\n";
        String html = EmailLayout.accountPage(title,
                EmailLayout.p("Hi " + EmailLayout.escape(link.firstName()) + ",")
                        + EmailLayout.p(EmailLayout.escape(intro))
                        + EmailLayout.button(url, action)
                        + EmailLayout.p(EmailLayout.escape(expiry))
                        + EmailLayout.note("Button not working? Copy this address into your browser:<br>"
                                + EmailLayout.escape(url))
                        + EmailLayout.note(EmailLayout.escape(ignore)));
        mail.setText(plain, html);
        EmailLayout.addLogo(mail);
        return message;
    }
}
