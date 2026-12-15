package com.miva.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.logout.HttpStatusReturningLogoutSuccessHandler;
import org.springframework.security.web.context.SecurityContextHolderFilter;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;

/**
 * Who may call what:
 *   /api/admin/**  signed-in users only; each endpoint also needs a permission (see AdminClassController)
 *   /api/auth/**   sign in, sign out, "who am I"
 *   everything else (the public website's API, /actuator/health) is open, as before.
 *
 * Sign-in keeps a session cookie (HTTP-only). Changes made with it (/api/admin, /api/auth) need the
 * CSRF token: the server sets it in the XSRF-TOKEN cookie and the admin page sends it back in the
 * X-XSRF-TOKEN header. The public forms don't use the session, so they don't need it.
 */
@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, SecurityContextRepository contexts, StudioUsers users)
            throws Exception {
        http
                .authorizeHttpRequests(a -> a
                        .requestMatchers("/api/admin/**").authenticated()
                        .anyRequest().permitAll())
                .csrf(c -> c
                        .spa()
                        .ignoringRequestMatchers("/api/classes/**", "/api/registrations", "/api/registrations/quote", "/api/inquiries",
                                "/api/reschedule", "/api/reschedule/lookup",
                                // The emailed link's token is the proof here, not the session cookie
                                "/api/auth/password-link", "/api/auth/password-link/check",
                                "/actuator/**"))
                .securityContext(c -> c.securityContextRepository(contexts))
                // Role changes, disabling and deleting on the Users page apply to signed-in sessions at once
                .addFilterAfter(new SessionUserRefresh(users), SecurityContextHolderFilter.class)
                // An API, not pages: answer 401 instead of redirecting to a login page
                .exceptionHandling(e -> e.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(l -> l
                        .logoutUrl("/api/auth/logout")
                        .logoutSuccessHandler(new HttpStatusReturningLogoutSuccessHandler(HttpStatus.NO_CONTENT)));
        return http.build();
    }

    /** Where a signed-in user is remembered between requests: the HTTP session. */
    @Bean
    SecurityContextRepository securityContextRepository() {
        return new HttpSessionSecurityContextRepository();
    }

    /** Stored hashes look like "{bcrypt}$2a$10$..."; the prefix lets the algorithm change later. */
    @Bean
    PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    @Bean
    AuthenticationManager authenticationManager(StudioUsers users, PasswordEncoder passwordEncoder) {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider(users);
        provider.setPasswordEncoder(passwordEncoder);
        return new ProviderManager(provider);
    }
}
