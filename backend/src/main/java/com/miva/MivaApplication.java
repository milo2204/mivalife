package com.miva;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

/** @EnableAsync lets the inquiry email go out in the background, so the contact form never waits on SMTP. */
@SpringBootApplication
@EnableAsync
public class MivaApplication {

    public static void main(String[] args) {
        SpringApplication.run(MivaApplication.class, args);
    }
}
