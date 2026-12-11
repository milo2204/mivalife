package com.miva;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Map;

import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.MapPropertySource;
import org.springframework.test.context.ContextConfigurationAttributes;
import org.springframework.test.context.ContextCustomizer;
import org.springframework.test.context.ContextCustomizerFactory;
import org.springframework.test.context.MergedContextConfiguration;

import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;

/**
 * Gives every Spring test its own throwaway PostgreSQL, started once per test run.
 *
 * Tests therefore never use the database on your laptop or the datasource settings in
 * application.properties or SPRING_DATASOURCE_* environment variables, so ./deploy.sh
 * works on any machine with Java. Flyway creates the tables in it as usual.
 * Registered in src/test/resources/META-INF/spring.factories, so test classes need nothing extra.
 */
public class TestDatabase implements ContextCustomizerFactory {

    private static EmbeddedPostgres postgres;

    private static synchronized String jdbcUrl() {
        if (postgres == null) {
            try {
                postgres = EmbeddedPostgres.start();
            } catch (IOException e) {
                throw new UncheckedIOException("Could not start the test PostgreSQL", e);
            }
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                try {
                    postgres.close();
                } catch (IOException ignored) {
                    // the JVM is exiting anyway
                }
            }));
        }
        return postgres.getJdbcUrl("postgres", "postgres");
    }

    @Override
    public ContextCustomizer createContextCustomizer(Class<?> testClass, List<ContextConfigurationAttributes> configAttributes) {
        return new UseTestDatabase();
    }

    private static final class UseTestDatabase implements ContextCustomizer {

        @Override
        public void customizeContext(ConfigurableApplicationContext context, MergedContextConfiguration config) {
            // addFirst: wins over application.properties, backend/local.env and environment variables
            context.getEnvironment().getPropertySources().addFirst(new MapPropertySource("testDatabase", Map.of(
                    "spring.datasource.url", jdbcUrl(),
                    "spring.datasource.username", "postgres",
                    "spring.datasource.password", "postgres",
                    // never create an admin from a developer's local.env; tests make their own users
                    "miva.admin.email", "",
                    "miva.admin.password", "",
                    // never send real email from a developer's local.env: "false" turns off Spring's mail
                    // sender (an empty host would still create one)
                    "spring.mail.host", "false")));
        }

        // Same customizer for every test class, so Spring can reuse one context
        @Override
        public boolean equals(Object other) {
            return other instanceof UseTestDatabase;
        }

        @Override
        public int hashCode() {
            return UseTestDatabase.class.hashCode();
        }
    }
}
