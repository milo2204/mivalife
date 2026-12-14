package com.miva.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.servlet.http.Cookie;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import com.miva.TestClock;
import com.miva.domain.AppUser;
import com.miva.domain.AppUserRepository;
import com.miva.domain.InstructorRepository;
import com.miva.domain.Role;
import com.miva.domain.RoleRepository;
import com.miva.domain.StudentRepository;
import com.miva.domain.UserType;

/** The admin page's Users page: users with a type and role, custom roles, and the lock-out guards. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestClock.class)
@Transactional
class UserAdminApiTest {

    static final String PASSWORD = "correct horse battery";

    @Autowired private MockMvc mvc;
    @Autowired private AppUserRepository users;
    @Autowired private RoleRepository roles;
    @Autowired private StudentRepository students;
    @Autowired private InstructorRepository instructors;
    @Autowired private PasswordEncoder passwordEncoder;

    private long bossId;
    private long adminRoleId;
    private long instructorRoleId;
    private long studentRoleId;

    @BeforeEach
    void createUsers() {
        adminRoleId = roles.findByName(Role.ADMIN).orElseThrow().getId();
        instructorRoleId = roles.findByName(Role.INSTRUCTOR).orElseThrow().getId();
        studentRoleId = roles.findByName(Role.STUDENT).orElseThrow().getId();
        bossId = users.save(new AppUser("boss@example.com", passwordEncoder.encode(PASSWORD), "Bea", "Boss",
                roles.findById(adminRoleId).orElseThrow())).getId();
        users.save(new AppUser("stu@example.com", passwordEncoder.encode(PASSWORD), "Sam", "Student",
                roles.findById(studentRoleId).orElseThrow()));
    }

    @Test
    void onlyUsersManagersSeeTheUsersPage() throws Exception {
        mvc.perform(get("/api/admin/users")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin/users").session(signIn("stu@example.com"))).andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/roles").session(signIn("boss@example.com")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.name == 'ADMIN')].builtIn").value(hasItem(true)))
                .andExpect(jsonPath("$[?(@.name == 'ADMIN')].allPermissions[*]").value(hasItem("classes.view")));
    }

    @Test
    void adminAddsEditsAndDeletesAStaffUser() throws Exception {
        MockHttpSession boss = signIn("boss@example.com");
        mvc.perform(post("/api/admin/users").session(boss).with(browserCsrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(userJson("Front@Example.com", "Fay", "Front", "STAFF", studentRoleId, null, PASSWORD, true)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$[?(@.email == 'front@example.com')].type").value(hasItem("STAFF")));
        AppUser front = users.findByEmailIgnoreCase("front@example.com").orElseThrow();
        assertThat(passwordEncoder.matches(PASSWORD, front.getPasswordHash())).isTrue();

        // The new user can sign in
        signIn("front@example.com");

        // Edit: new role, empty password keeps the old one
        mvc.perform(put("/api/admin/users/" + front.getId()).session(boss).with(browserCsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(userJson("front@example.com", "Fay", "Desk", "STAFF", adminRoleId, null, "", true)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.email == 'front@example.com')].roleName").value(hasItem("ADMIN")));
        assertThat(passwordEncoder.matches(PASSWORD, front.getPasswordHash())).isTrue();

        mvc.perform(delete("/api/admin/users/" + front.getId()).session(boss).with(browserCsrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].email").value(not(hasItem("front@example.com"))));
        assertThat(users.findByEmailIgnoreCase("front@example.com")).isEmpty();
    }

    @Test
    void typesLinkTheInstructorAndStudentRecords() throws Exception {
        MockHttpSession boss = signIn("boss@example.com");
        mvc.perform(post("/api/admin/users").session(boss).with(browserCsrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(userJson("ivy@example.com", "Ivy", "Teach", "INSTRUCTOR", instructorRoleId, null, PASSWORD, true)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$[?(@.email == 'ivy@example.com')].instructorName").value(hasItem("Ivy Teach")));
        AppUser ivy = users.findByEmailIgnoreCase("ivy@example.com").orElseThrow();
        assertThat(ivy.getType()).isEqualTo(UserType.INSTRUCTOR);
        assertThat(instructors.findByEmailIgnoreCase("ivy@example.com")).isPresent();

        // Becomes a student: linked to a student record with her email; the instructor record stays
        mvc.perform(put("/api/admin/users/" + ivy.getId()).session(boss).with(browserCsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(userJson("ivy@example.com", "Ivy", "Teach", "STUDENT", studentRoleId, null, "", true)))
                .andExpect(status().isOk());
        assertThat(ivy.getInstructor()).isNull();
        assertThat(ivy.getStudent()).isNotNull();
        assertThat(students.findByEmailIgnoreCase("ivy@example.com")).isPresent();
        assertThat(instructors.findByEmailIgnoreCase("ivy@example.com")).isPresent();
    }

    @Test
    void emailsAndPasswordsAreChecked() throws Exception {
        MockHttpSession boss = signIn("boss@example.com");
        mvc.perform(post("/api/admin/users").session(boss).with(browserCsrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(userJson("STU@example.com", "Sam", "Two", "STAFF", studentRoleId, null, PASSWORD, true)))
                .andExpect(status().isConflict());
        mvc.perform(post("/api/admin/users").session(boss).with(browserCsrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(userJson("new@example.com", "New", "User", "STAFF", studentRoleId, null, "short", true)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void adminCannotLockThemselvesOut() throws Exception {
        MockHttpSession boss = signIn("boss@example.com");
        mvc.perform(delete("/api/admin/users/" + bossId).session(boss).with(browserCsrf()))
                .andExpect(status().isConflict());
        mvc.perform(put("/api/admin/users/" + bossId).session(boss).with(browserCsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(userJson("boss@example.com", "Bea", "Boss", "STAFF", adminRoleId, null, "", false)))
                .andExpect(status().isConflict());
        mvc.perform(put("/api/admin/users/" + bossId).session(boss).with(browserCsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(userJson("boss@example.com", "Bea", "Boss", "STAFF", studentRoleId, null, "", true)))
                .andExpect(status().isConflict());
        // Nothing changed
        AppUser me = users.findById(bossId).orElseThrow();
        assertThat(me.getRole().getName()).isEqualTo(Role.ADMIN);
        assertThat(me.isEnabled()).isTrue();
    }

    @Test
    void adminCreatesAndDeletesACustomRole() throws Exception {
        MockHttpSession boss = signIn("boss@example.com");
        mvc.perform(post("/api/admin/roles").session(boss).with(browserCsrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(roleJson("Front desk", studentRoleId, "registrations.view")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$[?(@.name == 'Front desk')].allPermissions[*]").value(hasItem("registrations.view")))
                .andExpect(jsonPath("$[?(@.name == 'Front desk')].allPermissions[*]").value(hasItem("classes.view")));
        long deskId = roles.findByNameIgnoreCase("front desk").orElseThrow().getId();

        // A user with it sees registered students but can't edit classes
        users.save(new AppUser("desk@example.com", passwordEncoder.encode(PASSWORD), "Dee", "Desk",
                roles.findById(deskId).orElseThrow()));
        MockHttpSession desk = signIn("desk@example.com");
        mvc.perform(get("/api/admin/students").session(desk)).andExpect(status().isOk());
        mvc.perform(get("/api/admin/classes").session(desk)).andExpect(status().isForbidden());

        // In use: can't be deleted
        mvc.perform(delete("/api/admin/roles/" + deskId).session(boss).with(browserCsrf()))
                .andExpect(status().isConflict());
        users.delete(users.findByEmailIgnoreCase("desk@example.com").orElseThrow());
        mvc.perform(delete("/api/admin/roles/" + deskId).session(boss).with(browserCsrf()))
                .andExpect(status().isOk());
        assertThat(roles.findById(deskId)).isEmpty();
    }

    @Test
    void builtInRolesCannotChange() throws Exception {
        MockHttpSession boss = signIn("boss@example.com");
        mvc.perform(put("/api/admin/roles/" + studentRoleId).session(boss).with(browserCsrf())
                        .contentType(MediaType.APPLICATION_JSON).content(roleJson("STUDENT", null)))
                .andExpect(status().isConflict());
        mvc.perform(delete("/api/admin/roles/" + instructorRoleId).session(boss).with(browserCsrf()))
                .andExpect(status().isConflict());
    }

    @Test
    void roleChangesApplyToSignedInUsersAtOnce() throws Exception {
        MockHttpSession boss = signIn("boss@example.com");
        MockHttpSession sam = signIn("stu@example.com");
        mvc.perform(get("/api/admin/students").session(sam)).andExpect(status().isForbidden());

        long samId = users.findByEmailIgnoreCase("stu@example.com").orElseThrow().getId();
        mvc.perform(put("/api/admin/users/" + samId).session(boss).with(browserCsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(userJson("stu@example.com", "Sam", "Student", "STAFF", adminRoleId, null, "", true)))
                .andExpect(status().isOk());
        mvc.perform(get("/api/admin/students").session(sam)).andExpect(status().isOk());

        // Disabled: signed out on the next request
        mvc.perform(put("/api/admin/users/" + samId).session(boss).with(browserCsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(userJson("stu@example.com", "Sam", "Student", "STAFF", adminRoleId, null, "", false)))
                .andExpect(status().isOk());
        mvc.perform(get("/api/admin/students").session(sam)).andExpect(status().isUnauthorized());
    }

    private static String userJson(String email, String first, String last, String type, long roleId,
                                   Long instructorId, String password, boolean enabled) {
        return """
                {"email": "%s", "firstName": "%s", "lastName": "%s", "type": "%s", "roleId": %d,
                 "instructorId": %s, "password": "%s", "enabled": %b}
                """.formatted(email, first, last, type, roleId, instructorId, password, enabled);
    }

    private static String roleJson(String name, Long parentId, String... permissions) {
        String codes = String.join(",", java.util.Arrays.stream(permissions).map(p -> "\"" + p + "\"").toList());
        return """
                {"name": "%s", "description": "", "parentId": %s, "permissions": [%s]}
                """.formatted(name, parentId, codes);
    }

    private MockHttpSession signIn(String email) throws Exception {
        return (MockHttpSession) mvc.perform(post("/api/auth/login").with(browserCsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\": \"%s\", \"password\": \"%s\"}".formatted(email, PASSWORD)))
                .andExpect(status().isOk())
                .andReturn().getRequest().getSession(false);
    }

    private RequestPostProcessor browserCsrf() throws Exception {
        Cookie token = mvc.perform(get("/api/auth/session")).andReturn().getResponse().getCookie("XSRF-TOKEN");
        assertThat(token).isNotNull();
        return request -> {
            request.setCookies(token);
            request.addHeader("X-XSRF-TOKEN", token.getValue());
            return request;
        };
    }
}
