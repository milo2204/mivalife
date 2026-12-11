package com.miva;

import java.time.Clock;
import java.time.LocalDateTime;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

import com.miva.classes.ClassCatalog;

/**
 * Pins "now" to Monday 2027-03-01 9:00 AM studio time, so tests don't depend on the real date.
 * Use with @Import(TestClock.class).
 */
@TestConfiguration
public class TestClock {

    public static final Clock CLOCK = Clock.fixed(
            LocalDateTime.of(2027, 3, 1, 9, 0).atZone(ClassCatalog.STUDIO_ZONE).toInstant(), ClassCatalog.STUDIO_ZONE);

    @Bean
    Clock clock() {
        return CLOCK;
    }
}
