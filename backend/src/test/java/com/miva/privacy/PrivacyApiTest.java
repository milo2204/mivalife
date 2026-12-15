package com.miva.privacy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.YearMonth;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.miva.TestClock;
import com.miva.domain.AppUser;
import com.miva.domain.AppUserRepository;
import com.miva.domain.Booking;
import com.miva.domain.BookingRepository;
import com.miva.domain.BookingStatus;
import com.miva.domain.InquiryRepository;
import com.miva.domain.PaymentMethod;
import com.miva.domain.RegistrationMonth;
import com.miva.domain.RegistrationMonthRepository;
import com.miva.domain.Role;
import com.miva.domain.RoleRepository;
import com.miva.domain.Student;
import com.miva.domain.StudentRepository;
import com.miva.registrations.ClassDate;
import com.miva.registrations.ClassPick;
import com.miva.registrations.Registration;
import com.miva.registrations.RegistrationController;

import jakarta.servlet.http.Cookie;

/** GDPR: consent on the forms, the admin page's Privacy page (export and erase), and the nightly cleanup. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestClock.class)
@Transactional
class PrivacyApiTest {

    static final String PASSWORD = "correct horse battery";
    static final String ANA = "ana.privacy@example.com";

    @Autowired private MockMvc mvc;
    @Autowired private AppUserRepository users;
    @Autowired private RoleRepository roles;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private RegistrationMonthRepository openMonths;
    @Autowired private RegistrationController registrations;
    @Autowired private StudentRepository students;
    @Autowired private BookingRepository bookings;
    @Autowired private InquiryRepository inquiries;
    @Autowired private PrivacyCleanup cleanup;
    @Autowired private JdbcTemplate jdbc;

    @BeforeEach
    void createUsers() {
        users.save(new AppUser("boss@example.com", passwordEncoder.encode(PASSWORD), "Bea", "Boss",
                roles.findByName(Role.ADMIN).orElseThrow()));
        users.save(new AppUser("stu@example.com", passwordEncoder.encode(PASSWORD), "Sam", "Student",
                roles.findByName(Role.STUDENT).orElseThrow()));
    }

    @Test
    void onlyPrivacyManagersAnswerRequests() throws Exception {
        mvc.perform(post("/api/admin/privacy/lookup").with(browserCsrf()).contentType(MediaType.APPLICATION_JSON)
                .content(emailJson(ANA))).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/admin/privacy/lookup").session(signIn("stu@example.com")).with(browserCsrf())
                .contentType(MediaType.APPLICATION_JSON).content(emailJson(ANA))).andExpect(status().isForbidden());
    }

    @Test
    void formsRequireThePrivacyPolicy() throws Exception {
        mvc.perform(post("/api/inquiries").with(browserCsrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(inquiryJson(false)))
                .andExpect(status().isBadRequest());
        assertThat(inquiries.findOfPerson(ANA, null)).isEmpty();

        List<ClassDate> dates = openMarch();
        Registration noConsent = new Registration(List.of(new ClassPick(dates.get(0).scheduleId(), dates.get(0).date())),
                "Ana", "Lopez", ANA, null, false, PaymentMethod.IN_PERSON, false);
        assertThatThrownBy(() -> registrations.register("bachata", noConsent))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("privacy policy");
        assertThat(students.findByEmailIgnoreCase(ANA)).isEmpty();
    }

    @Test
    void consentIsSavedWithThePolicyVersion() throws Exception {
        anaRegistersAndWrites();

        Student ana = students.findByEmailIgnoreCase(ANA).orElseThrow();
        assertThat(ana.getPrivacyVersion()).isEqualTo(PrivacyPolicy.VERSION);
        assertThat(ana.getPrivacyAcceptedAt()).isEqualTo(TestClock.CLOCK.instant());
        assertThat(inquiries.findOfPerson(ANA, null)).singleElement()
                .satisfies(i -> assertThat(i.getPrivacyVersion()).isEqualTo(PrivacyPolicy.VERSION));
    }

    @Test
    void adminDownloadsEverythingAboutAPerson() throws Exception {
        anaRegistersAndWrites();

        mvc.perform(post("/api/admin/privacy/lookup").session(signIn("boss@example.com")).with(browserCsrf())
                        .contentType(MediaType.APPLICATION_JSON).content(emailJson("  ANA.Privacy@example.com ")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(ANA))
                .andExpect(jsonPath("$.student.firstName").value("Ana"))
                .andExpect(jsonPath("$.student.phone").value("407-555-0100"))
                .andExpect(jsonPath("$.student.privacyVersion").value(PrivacyPolicy.VERSION))
                .andExpect(jsonPath("$.bookings.length()").value(2))
                .andExpect(jsonPath("$.bookings[0].className").value("Bachata"))
                .andExpect(jsonPath("$.messages.length()").value(1))
                .andExpect(jsonPath("$.messages[0].message").value("Is bachata OK for beginners?"))
                .andExpect(jsonPath("$.account").doesNotExist());

        mvc.perform(post("/api/admin/privacy/lookup").session(signIn("boss@example.com")).with(browserCsrf())
                        .contentType(MediaType.APPLICATION_JSON).content(emailJson("nobody@example.com")))
                .andExpect(status().isNotFound());
    }

    @Test
    void eraseForgetsThePersonButKeepsTheAmounts() throws Exception {
        anaRegistersAndWrites();
        Student ana = students.findByEmailIgnoreCase(ANA).orElseThrow();
        long anaId = ana.getId();
        List<BigDecimal> pricesBefore = bookings.findByStudentIdOrderByBookedAtDesc(anaId).stream()
                .map(Booking::getPrice).toList();

        mvc.perform(post("/api/admin/privacy/erase").session(signIn("boss@example.com")).with(browserCsrf())
                        .contentType(MediaType.APPLICATION_JSON).content(emailJson(ANA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.student").value(true))
                .andExpect(jsonPath("$.bookingsKept").value(2))
                .andExpect(jsonPath("$.upcomingCancelled").value(2))
                .andExpect(jsonPath("$.messagesDeleted").value(1))
                .andExpect(jsonPath("$.accountDeleted").value(false));

        Student erased = students.findById(anaId).orElseThrow();
        assertThat(erased.isErased()).isTrue();
        assertThat(erased.getFullName()).isEqualTo("Erased student #" + anaId);
        assertThat(erased.getEmail()).isEqualTo("erased-" + anaId + "@erased.invalid");
        assertThat(erased.getPhone()).isNull();
        assertThat(erased.getPrivacyVersion()).isNull();
        // The amounts stay for the accounts; the classes to come are cancelled, freeing the spots
        List<Booking> kept = bookings.findByStudentIdOrderByBookedAtDesc(anaId);
        assertThat(kept).hasSize(2).allSatisfy(b -> assertThat(b.getStatus()).isEqualTo(BookingStatus.CANCELLED));
        assertThat(kept).extracting(Booking::getPrice).containsExactlyElementsOf(pricesBefore);
        assertThat(inquiries.findOfPerson(ANA, anaId)).isEmpty();

        // Nothing is left to find under her email
        mvc.perform(post("/api/admin/privacy/lookup").session(signIn("boss@example.com")).with(browserCsrf())
                        .contentType(MediaType.APPLICATION_JSON).content(emailJson(ANA)))
                .andExpect(status().isNotFound());
    }

    @Test
    void eraseDeletesTheSignInAccount() throws Exception {
        mvc.perform(post("/api/admin/privacy/erase").session(signIn("boss@example.com")).with(browserCsrf())
                        .contentType(MediaType.APPLICATION_JSON).content(emailJson("stu@example.com")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accountDeleted").value(true))
                .andExpect(jsonPath("$.student").value(false));
        assertThat(users.findByEmailIgnoreCase("stu@example.com")).isEmpty();
    }

    @Test
    void adminCannotEraseThemselves() throws Exception {
        mvc.perform(post("/api/admin/privacy/erase").session(signIn("boss@example.com")).with(browserCsrf())
                        .contentType(MediaType.APPLICATION_JSON).content(emailJson("boss@example.com")))
                .andExpect(status().isConflict());
        assertThat(users.findByEmailIgnoreCase("boss@example.com")).isPresent();
    }

    @Test
    void cleanupDeletesMessagesOlderThanAYear() throws Exception {
        anaRegistersAndWrites();
        Instant now = TestClock.CLOCK.instant();
        jdbc.update("UPDATE inquiry SET created_at = ? WHERE lower(email) = ?",
                java.sql.Timestamp.from(now.minusSeconds(366L * 24 * 3600)), ANA);
        mvc.perform(post("/api/inquiries").with(browserCsrf()).contentType(MediaType.APPLICATION_JSON)
                .content(inquiryJson(true).replace(ANA, "recent@example.com"))).andExpect(status().isCreated());
        jdbc.update("UPDATE inquiry SET created_at = ? WHERE lower(email) = ?",
                java.sql.Timestamp.from(now.minusSeconds(30L * 24 * 3600)), "recent@example.com");

        cleanup.run();

        assertThat(inquiries.findOfPerson(ANA, null)).isEmpty();
        assertThat(inquiries.findOfPerson("recent@example.com", null)).hasSize(1);
    }

    @Test
    void logsHideMostOfAnEmail() {
        assertThat(Masked.email("ana.lopez@example.com")).isEqualTo("a***@example.com");
        assertThat(Masked.email(" Bo@x.org ")).isEqualTo("B***@x.org");
        assertThat(Masked.email("not an email")).isEqualTo("***");
        assertThat(Masked.email(null)).isEqualTo("***");
    }

    /** Ana books 2 Bachata dates in March (the first free), then sends the contact form. */
    private void anaRegistersAndWrites() throws Exception {
        List<ClassDate> dates = openMarch();
        registrations.register("bachata", new Registration(
                List.of(new ClassPick(dates.get(0).scheduleId(), dates.get(0).date()),
                        new ClassPick(dates.get(1).scheduleId(), dates.get(1).date())),
                "Ana", "Lopez", ANA, "407-555-0100", false, PaymentMethod.IN_PERSON, true));
        mvc.perform(post("/api/inquiries").with(browserCsrf()).contentType(MediaType.APPLICATION_JSON)
                .content(inquiryJson(true))).andExpect(status().isCreated());
    }

    private List<ClassDate> openMarch() {
        openMonths.save(new RegistrationMonth(YearMonth.of(2027, 3), null));
        return registrations.dates("bachata", "2027-03").dates();
    }

    private static String inquiryJson(boolean privacyAccepted) {
        return """
                {"name": "Ana Lopez", "email": "%s", "phone": "", "interestedIn": "Bachata",
                 "message": "Is bachata OK for beginners?", "privacyAccepted": %s}""".formatted(ANA, privacyAccepted);
    }

    private static String emailJson(String email) {
        return "{\"email\": \"" + email + "\"}";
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
