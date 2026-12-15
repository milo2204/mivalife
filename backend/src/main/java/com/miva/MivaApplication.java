package com.miva;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * @EnableAsync lets the inquiry email go out in the background, so the contact form never waits on SMTP.
 * @EnableScheduling runs the nightly privacy cleanup (com.miva.privacy.PrivacyCleanup).
 */
@SpringBootApplication
@EnableAsync
@EnableScheduling
public class MivaApplication {

    public static void main(String[] args) {
        SpringApplication.run(MivaApplication.class, args);
    }
}
