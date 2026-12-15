package com.miva.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.miva.domain.AppUser;
import com.miva.domain.AppUserRepository;
import com.miva.domain.Role;
import com.miva.domain.RoleRepository;

/**
 * Creates the first ADMIN account on startup, so someone can sign in to the admin page.
 * Set MIVA_ADMIN_EMAIL and MIVA_ADMIN_PASSWORD (in /etc/miva/miva.env on the server) and restart.
 * Does nothing when they're empty or a user with that email already exists: it never changes an
 * existing account, so it's safe to leave the variables set (or remove them after the first start).
 */
@Component
public class AdminBootstrap implements ApplicationRunner {

    /** Shortest password accepted, here and on the admin page's Users page (UserAdmin) */
    public static final int MIN_PASSWORD_LENGTH = 12;
    /** Longest password bcrypt takes, in UTF-8 bytes (72 letters; fewer with accents or emoji) */
    public static final int MAX_PASSWORD_BYTES = 72;

    /** What's wrong with a new password, or null when it's fine. Used everywhere a password is set. */
    public static String passwordProblem(String password) {
        if (password == null || password.length() < MIN_PASSWORD_LENGTH) {
            return "The password needs at least " + MIN_PASSWORD_LENGTH + " characters.";
        }
        if (password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
            return "The password can be at most " + MAX_PASSWORD_BYTES + " characters long.";
        }
        return null;
    }

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);

    private final AppUserRepository users;
    private final RoleRepository roles;
    private final PasswordEncoder passwordEncoder;
    private final String email;
    private final String password;
    private final String firstName;
    private final String lastName;

    public AdminBootstrap(AppUserRepository users, RoleRepository roles, PasswordEncoder passwordEncoder,
                          @Value("${miva.admin.email:}") String email,
                          @Value("${miva.admin.password:}") String password,
                          @Value("${miva.admin.first-name:Studio}") String firstName,
                          @Value("${miva.admin.last-name:Admin}") String lastName) {
        this.users = users;
        this.roles = roles;
        this.passwordEncoder = passwordEncoder;
        this.email = email.trim();
        this.password = password;
        this.firstName = firstName;
        this.lastName = lastName;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        createAdminIfMissing();
    }

    /** @return true if an account was created */
    @Transactional
    public boolean createAdminIfMissing() {
        if (email.isEmpty() || password.isEmpty()) {
            return false;
        }
        if (users.findByEmailIgnoreCase(email).isPresent()) {
            return false;
        }
        if (password.length() < MIN_PASSWORD_LENGTH) {
            log.error("MIVA_ADMIN_PASSWORD must be at least {} characters. No admin account was created.",
                    MIN_PASSWORD_LENGTH);
            return false;
        }
        Role admin = roles.findByName(Role.ADMIN).orElseThrow();
        users.save(new AppUser(email.toLowerCase(java.util.Locale.ROOT), passwordEncoder.encode(password),
                firstName, lastName, admin));
        log.info("Created ADMIN account <{}> from MIVA_ADMIN_EMAIL.", email);
        return true;
    }
}
