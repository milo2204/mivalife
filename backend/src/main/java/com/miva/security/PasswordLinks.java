package com.miva.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.miva.domain.AppUser;
import com.miva.domain.PasswordResetToken;
import com.miva.domain.PasswordResetTokenRepository;

/**
 * "Set your password" links. A link carries a random 256-bit token; only its SHA-256 fingerprint is
 * stored, so the database alone can't be used to reset anyone's password. A link works once, for
 * {@link #VALID_FOR}; a newer link replaces older ones, and setting the password ends them all.
 *
 * Creating a link publishes {@link PasswordLinkCreated}; PasswordLinkMailer emails it once the
 * transaction commits (so no email goes out for a user that wasn't saved).
 */
@Service
@Transactional
public class PasswordLinks {

    public static final Duration VALID_FOR = Duration.ofMinutes(15);

    private static final Logger log = LoggerFactory.getLogger(PasswordLinks.class);
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String EXPIRED =
            "This link has expired or was already used. Ask the studio to send you a new one.";

    /** The link was made: email it to the user (after commit). token: only ever in this event and the email. */
    public record PasswordLinkCreated(String email, String firstName, String token, boolean newUser) {
    }

    /** What the reset page shows before the user picks a password. */
    public record LinkInfo(String email, String firstName, Instant expiresAt) {
    }

    private final PasswordResetTokenRepository tokens;
    private final PasswordEncoder passwordEncoder;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public PasswordLinks(PasswordResetTokenRepository tokens, PasswordEncoder passwordEncoder,
                         ApplicationEventPublisher events, ObjectProvider<Clock> clock) {
        this.tokens = tokens;
        this.passwordEncoder = passwordEncoder;
        this.events = events;
        this.clock = clock.getIfAvailable(Clock::systemUTC);
    }

    /**
     * Makes a new link for the user (their older links stop working) and has it emailed.
     * @param newUser true: the "welcome, set your password" email; false: "here's a new link"
     * @return the token (for tests; callers don't need it)
     */
    public String send(AppUser user, boolean newUser) {
        tokens.deleteAllOfUser(user.getId());
        String token = newToken();
        Instant now = clock.instant();
        tokens.save(new PasswordResetToken(user, fingerprint(token), now, now.plus(VALID_FOR)));
        events.publishEvent(new PasswordLinkCreated(user.getEmail(), user.getFirstName(), token, newUser));
        log.info("PASSWORD link made for <{}>, valid {} minutes", user.getEmail(), VALID_FOR.toMinutes());
        return token;
    }

    /** Who the link is for, or 410 Gone when it doesn't work (any more). */
    @Transactional(readOnly = true)
    public LinkInfo check(String token) {
        PasswordResetToken link = usable(token);
        return new LinkInfo(link.getUser().getEmail(), link.getUser().getFirstName(), link.getExpiresAt());
    }

    /** Sets the user's password with the link; then the link (and any other of theirs) stops working. */
    public void setPassword(String token, String password) {
        String problem = AdminBootstrap.passwordProblem(password);
        if (problem != null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, problem);
        }
        PasswordResetToken link = usable(token);
        AppUser user = link.getUser();
        user.setPasswordHash(passwordEncoder.encode(password));
        link.setUsedAt(clock.instant());
        tokens.deleteAllOfUser(user.getId());
        log.info("PASSWORD set with a link by <{}>", user.getEmail());
    }

    private PasswordResetToken usable(String token) {
        if (token == null || token.isBlank() || token.length() > 100) {
            throw new ResponseStatusException(HttpStatus.GONE, EXPIRED);
        }
        return tokens.findByTokenHash(fingerprint(token.trim()))
                .filter(t -> t.isUsableAt(clock.instant()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.GONE, EXPIRED));
    }

    /** 32 random bytes, URL-safe (43 characters) */
    private static String newToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    static String fingerprint(String token) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
