package com.miva.privacy;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.miva.domain.InquiryRepository;
import com.miva.domain.PasswordResetTokenRepository;

/**
 * GDPR storage limits, run every night at 3:30 AM studio time:
 *   - contact-form messages are deleted once older than miva.privacy.message-retention-days (365 by
 *     default; the privacy policy says one year, so change both together);
 *   - "set your password" links are deleted a day after they expire, used or not.
 * Students' records are kept while they take classes; ask for erasure on the admin page's Privacy page.
 */
@Component
public class PrivacyCleanup {

    private static final Logger log = LoggerFactory.getLogger(PrivacyCleanup.class);

    private final InquiryRepository inquiries;
    private final PasswordResetTokenRepository resetTokens;
    private final Duration keepMessages;
    private final Clock clock;

    public PrivacyCleanup(InquiryRepository inquiries, PasswordResetTokenRepository resetTokens,
                          @Value("${miva.privacy.message-retention-days:365}") long messageRetentionDays,
                          ObjectProvider<Clock> clock) {
        this.inquiries = inquiries;
        this.resetTokens = resetTokens;
        this.keepMessages = Duration.ofDays(messageRetentionDays);
        this.clock = clock.getIfAvailable(Clock::systemUTC);
    }

    @Scheduled(cron = "0 30 3 * * *", zone = "America/New_York")
    @Transactional
    public void run() {
        Instant now = clock.instant();
        int messages = inquiries.deleteOlderThan(now.minus(keepMessages));
        int links = resetTokens.deleteExpiredBefore(now.minus(Duration.ofDays(1)));
        if (messages > 0 || links > 0) {
            log.info("PRIVACY cleanup: deleted {} contact message(s) older than {} days and {} expired password link(s)",
                    messages, keepMessages.toDays(), links);
        }
    }
}
