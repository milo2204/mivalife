package com.miva.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.mail.internet.MimeMessage;
import jakarta.servlet.http.Cookie;

import java.time.Duration;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import com.miva.TestClock;
import com.miva.domain.AppUser;
import com.miva.domain.AppUserRepository;
import com.miva.domain.PasswordResetToken;
import com.miva.domain.PasswordResetTokenRepository;
import com.miva.domain.Role;
import com.miva.domain.RoleRepository;
import com.miva.mail.MailParts;
import com.miva.security.PasswordLinks.PasswordLinkCreated;

/** "Set your password" links: emailed to new users, valid 15 minutes, once. "Now" is pinned (TestClock). */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestClock.class)
@RecordApplicationEvents
@Transactional
class PasswordLinkTest {

    static final String PASSWORD = "correct horse battery";
    static final String NEW_PASSWORD = "a brand new password";

    @Autowired private MockMvc mvc;
    @Autowired private AppUserRepository users;
    @Autowired private RoleRepository roles;
    @Autowired private PasswordResetTokenRepository tokens;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private ApplicationEvents events;

    private long studentRoleId;

    @BeforeEach
    void createAdmin() {
        studentRoleId = roles.findByName(Role.STUDENT).orElseThrow().getId();
        users.save(new AppUser("boss@example.com", passwordEncoder.encode(PASSWORD), "Bea", "Boss",
                roles.findByName(Role.ADMIN).orElseThrow()));
    }

    @Test
    void newUserGetsALinkAndSetsTheirOwnPasswordOnce() throws Exception {
        addUserWithoutPassword("new@example.com");
        PasswordLinkCreated link = lastLink();
        assertThat(link.email()).isEqualTo("new@example.com");
        assertThat(link.newUser()).isTrue();
        // Only the fingerprint is stored
        AppUser user = users.findByEmailIgnoreCase("new@example.com").orElseThrow();
        assertThat(tokens.findAll()).singleElement()
                .satisfies(t -> assertThat(t.getTokenHash()).isNotEqualTo(link.token()).hasSize(64));

        mvc.perform(post("/api/auth/password-link/check").contentType(MediaType.APPLICATION_JSON)
                        .content(tokenJson(link.token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("new@example.com"));

        // No sign-in or CSRF token needed: the link is the proof
        mvc.perform(post("/api/auth/password-link").contentType(MediaType.APPLICATION_JSON)
                        .content(setJson(link.token(), NEW_PASSWORD)))
                .andExpect(status().isNoContent());
        assertThat(passwordEncoder.matches(NEW_PASSWORD, user.getPasswordHash())).isTrue();
        signIn("new@example.com", NEW_PASSWORD);

        // Used: doesn't work again
        mvc.perform(post("/api/auth/password-link").contentType(MediaType.APPLICATION_JSON)
                        .content(setJson(link.token(), "yet another password")))
                .andExpect(status().isGone());
    }

    @Test
    void linkExpiresAfter15Minutes() throws Exception {
        AppUser user = users.save(new AppUser("late@example.com", passwordEncoder.encode(PASSWORD), "Lee", "Late",
                roles.findById(studentRoleId).orElseThrow()));
        String token = "an-old-token-from-an-email";
        // Made 16 minutes ago, so it expired a minute ago
        tokens.save(new PasswordResetToken(user, PasswordLinks.fingerprint(token),
                TestClock.CLOCK.instant().minus(Duration.ofMinutes(16)),
                TestClock.CLOCK.instant().minus(Duration.ofMinutes(16)).plus(PasswordLinks.VALID_FOR)));

        mvc.perform(post("/api/auth/password-link").contentType(MediaType.APPLICATION_JSON)
                        .content(setJson(token, NEW_PASSWORD)))
                .andExpect(status().isGone())
                .andExpect(jsonPath("$.detail").value(
                        "This link has expired or was already used. Ask the studio to send you a new one."));
        assertThat(passwordEncoder.matches(PASSWORD, user.getPasswordHash())).isTrue();
        assertThat(PasswordLinks.VALID_FOR).isEqualTo(Duration.ofMinutes(15));
    }

    @Test
    void aNewLinkReplacesTheOldOne() throws Exception {
        addUserWithoutPassword("twice@example.com");
        String first = lastLink().token();
        long id = users.findByEmailIgnoreCase("twice@example.com").orElseThrow().getId();

        mvc.perform(post("/api/admin/users/" + id + "/password-link").session(signIn("boss@example.com", PASSWORD))
                        .with(browserCsrf()))
                .andExpect(status().isNoContent());
        String second = lastLink().token();
        assertThat(lastLink().newUser()).isFalse();

        mvc.perform(post("/api/auth/password-link/check").contentType(MediaType.APPLICATION_JSON)
                        .content(tokenJson(first)))
                .andExpect(status().isGone());
        mvc.perform(post("/api/auth/password-link/check").contentType(MediaType.APPLICATION_JSON)
                        .content(tokenJson(second)))
                .andExpect(status().isOk());
    }

    @Test
    void shortPasswordsAndUnknownLinksAreRefused() throws Exception {
        addUserWithoutPassword("short@example.com");
        mvc.perform(post("/api/auth/password-link").contentType(MediaType.APPLICATION_JSON)
                        .content(setJson(lastLink().token(), "short")))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/auth/password-link").contentType(MediaType.APPLICATION_JSON)
                        .content(setJson("made-up", NEW_PASSWORD)))
                .andExpect(status().isGone());
    }

    @Test
    void emailHasTheLinkTheExpiryAndTheMivaLook() throws Exception {
        PasswordLinkMailer mailer = new PasswordLinkMailer(null, "https://studio.example.com/", "", "info@example.com");
        MimeMessage mail = mailer.message(new JavaMailSenderImpl(),
                new PasswordLinkCreated("ana@example.com", "Ana", "tok_EN-123", true));

        assertThat(mail.getSubject()).isEqualTo("MIVA LIFE: set your password");
        String plain = MailParts.plain(mail);
        assertThat(plain).contains("https://studio.example.com/reset-password.html?token=tok_EN-123")
                .contains("expires in 15 minutes");
        String html = MailParts.html(mail);
        assertThat(html).contains("Set my password").contains("MIVA LIFE")
                .contains("https://studio.example.com/reset-password.html?token=tok_EN-123")
                .doesNotContain("Cancellation");
    }

    @Test
    void resetEmailSaysReset() throws Exception {
        PasswordLinkMailer mailer = new PasswordLinkMailer(null, "https://studio.example.com", "", "info@example.com");
        MimeMessage mail = mailer.message(new JavaMailSenderImpl(),
                new PasswordLinkCreated("ana@example.com", "Ana", "tok123", false));

        assertThat(mail.getSubject()).isEqualTo("MIVA LIFE: reset your password");
        assertThat(MailParts.plain(mail))
                .contains("Reset my password: https://studio.example.com/reset-password.html?token=tok123")
                .contains("your current password keeps working").contains("expires in 15 minutes");
        assertThat(MailParts.html(mail)).contains("Reset your password").contains("Reset my password");
    }

    private void addUserWithoutPassword(String email) throws Exception {
        String json = """
                {"email": "%s", "firstName": "New", "lastName": "Person", "type": "STAFF", "roleId": %d,
                 "instructorId": null, "password": "", "enabled": true}
                """.formatted(email, studentRoleId);
        mvc.perform(post("/api/admin/users").session(signIn("boss@example.com", PASSWORD)).with(browserCsrf())
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated());
    }

    private PasswordLinkCreated lastLink() {
        List<PasswordLinkCreated> links = events.stream(PasswordLinkCreated.class).toList();
        assertThat(links).isNotEmpty();
        return links.getLast();
    }

    private static String tokenJson(String token) {
        return "{\"token\": \"%s\"}".formatted(token);
    }

    private static String setJson(String token, String password) {
        return "{\"token\": \"%s\", \"password\": \"%s\"}".formatted(token, password);
    }

    private MockHttpSession signIn(String email, String password) throws Exception {
        return (MockHttpSession) mvc.perform(post("/api/auth/login").with(browserCsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\": \"%s\", \"password\": \"%s\"}".formatted(email, password)))
                .andExpect(status().isOk())
                .andReturn().getRequest().getSession(false);
    }

    private RequestPostProcessor browserCsrf() throws Exception {
        Cookie token = mvc.perform(get("/api/auth/session")).andReturn().getResponse().getCookie("XSRF-TOKEN");
        assertThat(token).isNotNull();
        return request -> {
            request.setCookies(token);
            request.addHeader("X-XSRF-TOKEN", token.getValue());
            return request;
        };
    }
}
