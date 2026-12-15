package com.miva.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Configuration;

/**
 * Where links in emails point: miva-life.com in production (no profile, as the server runs app.jar),
 * localhost with the "dev" profile (./mvnw spring-boot:run on a laptop). Reads only the settings files
 * (not backend/local.env).
 */
class SiteUrlTest {

    @Configuration
    static class Empty {
    }

    @Test
    void productionLinksGoToMivaLife() {
        assertThat(siteUrl()).isEqualTo("https://miva-life.com");
    }

    @Test
    void devLinksGoToLocalhost() {
        assertThat(siteUrl("dev")).isEqualTo("http://localhost:5173");
    }

    private static String siteUrl(String... profiles) {
        SpringApplication app = new SpringApplication(Empty.class);
        app.setWebApplicationType(WebApplicationType.NONE);
        app.setAdditionalProfiles(profiles);
        try (ConfigurableApplicationContext context = app.run("--spring.config.import=")) {
            return context.getEnvironment().getProperty("miva.site-url");
        }
    }
}
