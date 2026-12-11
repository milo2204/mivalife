package com.miva.security;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

import com.miva.domain.AppUserRepository;
import com.miva.domain.Role;
import com.miva.domain.RoleRepository;

/** Roles from migration V3, their inheritance, and the first-admin bootstrap. Each test is rolled back. */
@SpringBootTest
@Transactional
class RolesTest {

    @Autowired private RoleRepository roles;
    @Autowired private AppUserRepository users;
    @Autowired private PasswordEncoder passwordEncoder;

    @Test
    void rolesInheritThroughTheParentChain() {
        Role student = roles.findByName(Role.STUDENT).orElseThrow();
        Role instructor = roles.findByName(Role.INSTRUCTOR).orElseThrow();
        Role admin = roles.findByName(Role.ADMIN).orElseThrow();

        assertThat(student.getParent()).isNull();
        assertThat(instructor.getParent().getName()).isEqualTo(Role.STUDENT);
        assertThat(admin.getParent().getName()).isEqualTo(Role.INSTRUCTOR);

        assertThat(student.allPermissionCodes()).containsExactlyInAnyOrder("classes.view", "registrations.create");
        assertThat(instructor.allPermissionCodes()).contains("sessions.check_in", "classes.view")
                .doesNotContain("classes.manage");
        assertThat(admin.allPermissionCodes()).contains("classes.manage", "users.manage",
                "sessions.view_roster", "registrations.create");
    }

    @Test
    void aLoopInTheChainDoesNotHang() {
        Role student = roles.findByName(Role.STUDENT).orElseThrow();
        student.setParent(roles.findByName(Role.ADMIN).orElseThrow());   // STUDENT -> ADMIN -> INSTRUCTOR -> STUDENT
        roles.flush();

        assertThat(roles.findByName(Role.ADMIN).orElseThrow().lineage()).extracting(Role::getName)
                .containsExactly(Role.ADMIN, Role.INSTRUCTOR, Role.STUDENT);
    }

    @Test
    void firstAdminIsCreatedOnceFromSettings() {
        AdminBootstrap bootstrap = new AdminBootstrap(users, roles, passwordEncoder,
                " Owner@Example.com ", "a long enough password", "Olga", "Owner");

        assertThat(bootstrap.createAdminIfMissing()).isTrue();
        assertThat(bootstrap.createAdminIfMissing()).isFalse();   // already there: left alone

        var owner = users.findByEmailIgnoreCase("owner@example.com").orElseThrow();
        assertThat(owner.getRole().getName()).isEqualTo(Role.ADMIN);
        assertThat(owner.getPasswordHash()).startsWith("{bcrypt}");
        assertThat(passwordEncoder.matches("a long enough password", owner.getPasswordHash())).isTrue();
    }

    @Test
    void shortOrMissingPasswordCreatesNoAdmin() {
        assertThat(new AdminBootstrap(users, roles, passwordEncoder, "a@example.com", "short", "A", "B")
                .createAdminIfMissing()).isFalse();
        assertThat(new AdminBootstrap(users, roles, passwordEncoder, "", "", "A", "B")
                .createAdminIfMissing()).isFalse();
        assertThat(users.findByEmailIgnoreCase("a@example.com")).isEmpty();
    }
}
