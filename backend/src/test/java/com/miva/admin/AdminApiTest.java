package com.miva.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasItems;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.servlet.http.Cookie;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import com.jayway.jsonpath.JsonPath;
import com.miva.TestClock;
import com.miva.domain.AppUser;
import com.miva.domain.AppUserRepository;
import com.miva.domain.Booking;
import com.miva.domain.BookingRepository;
import com.miva.domain.ClassCategoryRepository;
import com.miva.domain.ClassImageRepository;
import com.miva.domain.DanceClassEntity;
import com.miva.domain.DanceClassRepository;
import com.miva.domain.PaymentMethod;
import com.miva.domain.PaymentStatus;
import com.miva.domain.RegistrationMonth;
import com.miva.domain.RegistrationMonthRepository;
import com.miva.domain.Role;
import com.miva.domain.RoleRepository;
import com.miva.domain.StudentRepository;
import com.miva.registrations.ClassDate;
import com.miva.registrations.ClassPick;
import com.miva.registrations.Registration;
import com.miva.registrations.RegistrationController;

/**
 * The admin page's API over real HTTP (MockMvc): sign-in, CSRF, permissions inherited through roles,
 * classes, weekly times and registration months. "Now" is 2027-03-01 (TestClock); each test is rolled back.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestClock.class)
@Transactional
class AdminApiTest {

    static final String PASSWORD = "correct horse battery";

    @Autowired private MockMvc mvc;
    @Autowired private AppUserRepository users;
    @Autowired private RoleRepository roles;
    @Autowired private ClassCategoryRepository categories;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private RegistrationMonthRepository openMonths;
    @Autowired private RegistrationController registrations;
    @Autowired private StudentRepository studentRepository;
    @Autowired private BookingRepository bookingRepository;
    @Autowired private DanceClassRepository danceClasses;
    @Autowired private StudentRegistrations studentRegistrations;
    @Autowired private ClassImageRepository classImages;

    @BeforeEach
    void createUsers() {
        users.save(new AppUser("boss@example.com", passwordEncoder.encode(PASSWORD), "Bea", "Boss",
                roles.findByName(Role.ADMIN).orElseThrow()));
        users.save(new AppUser("stu@example.com", passwordEncoder.encode(PASSWORD), "Sam", "Student",
                roles.findByName(Role.STUDENT).orElseThrow()));
    }

    @Test
    void adminApiNeedsSignIn() throws Exception {
        mvc.perform(get("/api/admin/classes")).andExpect(status().isUnauthorized());
    }

    @Test
    void publicFormsStillWorkWithoutSignInOrCsrfToken() throws Exception {
        // Reaches validation (400), so security let it through
        mvc.perform(post("/api/classes/bachata/registrations").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/inquiries").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/registrations").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/registrations/quote").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        // The payment page sends the Zelle receipt as multipart
        mvc.perform(multipart("/api/registrations")
                        .file(new MockMultipartFile("registration", "", "application/json", "{}".getBytes())))
                .andExpect(status().isBadRequest());
        mvc.perform(multipart("/api/classes/bachata/registrations")
                        .file(new MockMultipartFile("registration", "", "application/json", "{}".getBytes())))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/calendar")).andExpect(status().isOk());
        mvc.perform(get("/api/classes")).andExpect(status().isOk());
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }

    @Test
    void sessionEndpointSetsTheCsrfCookie() throws Exception {
        mvc.perform(get("/api/auth/session"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user").doesNotExist())
                .andExpect(cookie().exists("XSRF-TOKEN"));
    }

    @Test
    void signInWithoutCsrfTokenIsRefused() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(login("boss@example.com", PASSWORD)))
                .andExpect(status().isForbidden());
    }

    @Test
    void wrongPasswordIsRefused() throws Exception {
        mvc.perform(post("/api/auth/login").with(browserCsrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(login("boss@example.com", "not the password")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Wrong email or password."));
    }

    @Test
    void adminInheritsInstructorAndStudentPermissions() throws Exception {
        mvc.perform(post("/api/auth/login").with(browserCsrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(login("BOSS@example.com", PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.role").value("ADMIN"))
                .andExpect(jsonPath("$.user.roles[0]").value("ADMIN"))
                .andExpect(jsonPath("$.user.roles[1]").value("INSTRUCTOR"))
                .andExpect(jsonPath("$.user.roles[2]").value("STUDENT"))
                .andExpect(jsonPath("$.user.permissions", hasItems(
                        "classes.manage", "registration_months.manage", "registrations.view",   // ADMIN's own
                        "sessions.check_in",                              // from INSTRUCTOR
                        "classes.view", "registrations.create")));        // from STUDENT
    }

    @Test
    void studentCannotUseTheAdminApi() throws Exception {
        MockHttpSession session = signIn("stu@example.com");

        mvc.perform(get("/api/admin/classes").session(session)).andExpect(status().isForbidden());
        mvc.perform(post("/api/admin/registration-months/2027-04").session(session).with(browserCsrf()))
                .andExpect(status().isForbidden());
    }

    /** Ana books 2 Bachata dates in March, paying in person: the first is her free class. Returns her bookings. */
    private List<Booking> anaBooksTwoDates() {
        openMonths.save(new RegistrationMonth(YearMonth.of(2027, 3), null));
        List<ClassDate> dates = registrations.dates("bachata", "2027-03").dates();
        registrations.register("bachata", new Registration(
                List.of(new ClassPick(dates.get(0).scheduleId(), dates.get(0).date()),
                        new ClassPick(dates.get(1).scheduleId(), dates.get(1).date())),
                "Ana", "Lopez", "ana.pay@example.com", null, false, PaymentMethod.IN_PERSON, true));
        Long anaId = studentRepository.findByEmailIgnoreCase("ana.pay@example.com").orElseThrow().getId();
        return bookingRepository.findByStudentIdOrderByBookedAtDesc(anaId).stream()
                .sorted(Comparator.comparing(b -> b.getSession().getStartsAt()))
                .toList();
    }

    private static String paymentBody(String status, Long... bookingIds) {
        return "{\"status\":\"" + status + "\",\"bookingIds\":" + Arrays.toString(bookingIds) + "}";
    }

    @Test
    void adminMarksAPaymentPaidThenNotPaid() throws Exception {
        List<Booking> ana = anaBooksTwoDates();
        Booking paid = ana.get(1);   // ana.get(0) is her free first class
        Long anaId = paid.getStudent().getId();
        MockHttpSession session = signIn("boss@example.com");

        mvc.perform(post("/api/admin/students/" + anaId + "/payment").session(session).with(browserCsrf())
                        .contentType(MediaType.APPLICATION_JSON).content(paymentBody("VERIFIED", paid.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.student.email").value("ana.pay@example.com"))
                .andExpect(jsonPath("$.student.bookings[?(@.id == " + paid.getId() + ")].paymentStatus").value("VERIFIED"))
                .andExpect(jsonPath("$.emailed").value(false));   // tests have no mail server
        assertThat(bookingRepository.findById(paid.getId()).orElseThrow().getPaymentStatus())
                .isEqualTo(PaymentStatus.VERIFIED);

        mvc.perform(post("/api/admin/students/" + anaId + "/payment").session(session).with(browserCsrf())
                        .contentType(MediaType.APPLICATION_JSON).content(paymentBody("NOT_VERIFIED", paid.getId())))
                .andExpect(status().isOk());
        assertThat(bookingRepository.findById(paid.getId()).orElseThrow().getPaymentStatus())
                .isEqualTo(PaymentStatus.NOT_VERIFIED);
    }

    @Test
    void freeClassesAndOtherStudentsBookingsCannotBeMarked() throws Exception {
        List<Booking> ana = anaBooksTwoDates();
        Long anaId = ana.getFirst().getStudent().getId();
        MockHttpSession session = signIn("boss@example.com");

        // Her free first class has nothing to pay
        mvc.perform(post("/api/admin/students/" + anaId + "/payment").session(session).with(browserCsrf())
                        .contentType(MediaType.APPLICATION_JSON).content(paymentBody("VERIFIED", ana.get(0).getId())))
                .andExpect(status().isBadRequest());
        // A booking under another student's id
        mvc.perform(post("/api/admin/students/" + (anaId + 1000) + "/payment").session(session).with(browserCsrf())
                        .contentType(MediaType.APPLICATION_JSON).content(paymentBody("VERIFIED", ana.get(1).getId())))
                .andExpect(status().isNotFound());
        // Nothing to mark
        mvc.perform(post("/api/admin/students/" + anaId + "/payment").session(session).with(browserCsrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"VERIFIED\",\"bookingIds\":[]}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void onlyAdminsMarkPayments() throws Exception {
        List<Booking> ana = anaBooksTwoDates();
        String url = "/api/admin/students/" + ana.get(1).getStudent().getId() + "/payment";
        String body = paymentBody("VERIFIED", ana.get(1).getId());
        users.save(new AppUser("teach.pay@example.com", passwordEncoder.encode(PASSWORD), "Tia", "Teacher",
                roles.findByName(Role.INSTRUCTOR).orElseThrow()));

        mvc.perform(post(url).with(browserCsrf()).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized());
        mvc.perform(post(url).session(signIn("teach.pay@example.com")).with(browserCsrf())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden());
        mvc.perform(post(url).session(signIn("stu@example.com")).with(browserCsrf())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden());
        // Without the CSRF token, even an admin is refused
        mvc.perform(post(url).session(signIn("boss@example.com")).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden());
        assertThat(bookingRepository.findById(ana.get(1).getId()).orElseThrow().getPaymentStatus())
                .isEqualTo(PaymentStatus.PENDING);
    }

    @Test
    void adminDeletesAClassWithItsTimesDatesAndBookings() throws Exception {
        List<Booking> ana = anaBooksTwoDates();
        ana.get(1).markPayment(PaymentStatus.VERIFIED, null);
        Long anaId = ana.getFirst().getStudent().getId();
        long bachataId = ana.getFirst().getSession().getDanceClass().getId();
        MockHttpSession session = signIn("boss@example.com");

        mvc.perform(get("/api/admin/classes/" + bachataId + "/usage").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Bachata"))
                .andExpect(jsonPath("$.registrations").value(2))
                .andExpect(jsonPath("$.paid").value(1));

        // Students can't; admins need the CSRF token
        mvc.perform(delete("/api/admin/classes/" + bachataId).session(signIn("stu@example.com")).with(browserCsrf()))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/admin/classes/" + bachataId).session(session))
                .andExpect(status().isForbidden());

        mvc.perform(delete("/api/admin/classes/" + bachataId).session(session).with(browserCsrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.registrations").value(2));

        assertThat(danceClasses.existsBySlug("bachata")).isFalse();
        assertThat(bookingRepository.findByStudentIdOrderByBookedAtDesc(anaId)).isEmpty();
        assertThat(studentRepository.findByEmailIgnoreCase("ana.pay@example.com")).isPresent();
        mvc.perform(get("/api/admin/classes/" + bachataId + "/usage").session(session))
                .andExpect(status().isNotFound());
        mvc.perform(delete("/api/admin/classes/" + bachataId).session(session).with(browserCsrf()))
                .andExpect(status().isNotFound());
    }

    @Test
    void adminSetsReplacesAndRemovesAClassPhoto() throws Exception {
        long bachataId = danceClasses.findBySlug("bachata").orElseThrow().getId();
        String url = "/api/admin/classes/" + bachataId + "/image";
        byte[] jpeg = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 0x10, 'J', 'F', 'I', 'F', 0};
        byte[] png = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0x0D};
        MockHttpSession session = signIn("boss@example.com");

        // No photo yet
        mvc.perform(get("/api/classes/bachata")).andExpect(jsonPath("$.imageUrl").doesNotExist());
        mvc.perform(get("/api/classes/bachata/image")).andExpect(status().isNotFound());

        // Students can't; admins need the CSRF token
        mvc.perform(multipart(url).file(photo("photo.jpg", jpeg)).session(signIn("stu@example.com")).with(browserCsrf()))
                .andExpect(status().isForbidden());
        mvc.perform(multipart(url).file(photo("photo.jpg", jpeg)).session(session))
                .andExpect(status().isForbidden());

        // Judged by its bytes, not its name: text and HEIC (most browsers can't show it) are refused
        mvc.perform(multipart(url).file(photo("photo.jpg", "<svg onload=alert(1)>".getBytes()))
                        .session(session).with(browserCsrf()))
                .andExpect(status().isBadRequest());
        byte[] heic = {0, 0, 0, 0x18, 'f', 't', 'y', 'p', 'h', 'e', 'i', 'c', 0, 0, 0, 0};
        mvc.perform(multipart(url).file(photo("photo.heic", heic)).session(session).with(browserCsrf()))
                .andExpect(status().isBadRequest());
        mvc.perform(multipart("/api/admin/classes/999999/image").file(photo("photo.jpg", jpeg))
                        .session(session).with(browserCsrf()))
                .andExpect(status().isNotFound());

        String jpegUrl = JsonPath.read(mvc.perform(multipart(url).file(photo("photo.jpg", jpeg))
                                .session(session).with(browserCsrf()))
                        .andExpect(status().isOk())
                        .andReturn().getResponse().getContentAsString(), "$.imageUrl");
        assertThat(jpegUrl).startsWith("/api/classes/bachata/image?v=");
        mvc.perform(get("/api/classes/bachata")).andExpect(jsonPath("$.imageUrl").value(jpegUrl));
        mvc.perform(get("/api/classes")).andExpect(jsonPath("$[?(@.id == 'bachata')].imageUrl").value(hasItem(jpegUrl)));
        var served = mvc.perform(get(jpegUrl))
                .andExpect(status().isOk())
                .andReturn().getResponse();
        assertThat(served.getContentType()).isEqualTo("image/jpeg");
        assertThat(served.getContentAsByteArray()).isEqualTo(jpeg);
        assertThat(served.getHeader("Cache-Control")).contains("max-age=31536000", "immutable");

        // Replacing it serves the new one, with the type of the new bytes
        mvc.perform(multipart(url).file(photo("photo.jpg", png)).session(session).with(browserCsrf()))
                .andExpect(status().isOk());
        var replaced = mvc.perform(get("/api/classes/bachata/image")).andReturn().getResponse();
        assertThat(replaced.getContentType()).isEqualTo("image/png");
        assertThat(replaced.getContentAsByteArray()).isEqualTo(png);

        mvc.perform(delete(url).session(session).with(browserCsrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.imageUrl").doesNotExist());
        mvc.perform(get("/api/classes/bachata/image")).andExpect(status().isNotFound());
        assertThat(classImages.findById(bachataId)).isEmpty();

        // Deleting a class deletes its photo
        mvc.perform(multipart(url).file(photo("photo.jpg", jpeg)).session(session).with(browserCsrf()))
                .andExpect(status().isOk());
        mvc.perform(delete("/api/admin/classes/" + bachataId).session(session).with(browserCsrf()))
                .andExpect(status().isOk());
        assertThat(classImages.findById(bachataId)).isEmpty();
    }

    private static MockMultipartFile photo(String name, byte[] data) {
        return new MockMultipartFile("image", name, "image/jpeg", data);
    }

    @Test
    void adminAddsRenamesAndDeletesACategory() throws Exception {
        MockHttpSession session = signIn("boss@example.com");

        mvc.perform(get("/api/admin/categories").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].slug").value("barre-ballet"))
                .andExpect(jsonPath("$[0].classes", hasItem("Barre")));

        mvc.perform(post("/api/admin/categories").session(session).with(browserCsrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Kids & Teens\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$[?(@.slug == 'kids-teens')].name").value("Kids & Teens"));
        Long id = categories.findBySlug("kids-teens").orElseThrow().getId();

        // Same id twice
        mvc.perform(post("/api/admin/categories").session(session).with(browserCsrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Kids Teens\"}"))
                .andExpect(status().isConflict());

        mvc.perform(put("/api/admin/categories/" + id).session(session).with(browserCsrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Kids\",\"sortOrder\":0}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Kids"))
                .andExpect(jsonPath("$[0].slug").value("kids-teens"));

        mvc.perform(delete("/api/admin/categories/" + id).session(session).with(browserCsrf()))
                .andExpect(status().isOk());
        assertThat(categories.findBySlug("kids-teens")).isEmpty();
        mvc.perform(delete("/api/admin/categories/" + id).session(session).with(browserCsrf()))
                .andExpect(status().isNotFound());
    }

    @Test
    void categoryWithClassesCannotBeDeleted() throws Exception {
        Long barreBallet = categories.findBySlug("barre-ballet").orElseThrow().getId();
        MockHttpSession session = signIn("boss@example.com");

        mvc.perform(delete("/api/admin/categories/" + barreBallet).session(session).with(browserCsrf()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("Barre")));
        assertThat(categories.findById(barreBallet)).isPresent();
        // Students can't touch categories
        mvc.perform(get("/api/admin/categories").session(signIn("stu@example.com")))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminSeesEveryRegisteredStudentWithTheirClasses() throws Exception {
        openMonths.save(new RegistrationMonth(YearMonth.of(2027, 3), null));
        List<ClassDate> dates = registrations.dates("bachata", "2027-03").dates();
        registrations.register("bachata", new Registration(
                List.of(new ClassPick(dates.get(0).scheduleId(), dates.get(0).date()),
                        new ClassPick(dates.get(1).scheduleId(), dates.get(1).date())),
                "Ana", "Lopez", "ana.admin@example.com", "407-555-0100", false, PaymentMethod.IN_PERSON, true));
        MockHttpSession session = signIn("boss@example.com");

        mvc.perform(get("/api/admin/students").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Ana Lopez"))
                .andExpect(jsonPath("$[0].email").value("ana.admin@example.com"))
                .andExpect(jsonPath("$[0].phone").value("407-555-0100"))
                .andExpect(jsonPath("$[0].paymentMethods[0]").value("IN_PERSON"))
                .andExpect(jsonPath("$[0].classes").value(2))
                .andExpect(jsonPath("$[0].bookings[0].className").value("Bachata"))
                .andExpect(jsonPath("$[0].bookings[0].status").value("BOOKED"));
    }

    @Test
    void bundlesAreGroupedEvenWhenBookedBeforeBundleIdsExisted() {
        DanceClassEntity bachata = danceClasses.findBySlugAndActiveTrue("bachata").orElseThrow();
        bachata.setPrice(new BigDecimal("20.00"));
        bachata.setPrice4Classes(new BigDecimal("16.00"));
        danceClasses.flush();
        openMonths.save(new RegistrationMonth(YearMonth.of(2027, 3), null));
        List<ClassDate> dates = registrations.dates("bachata", "2027-03").dates();
        // Free first class + a bundle of 4
        registrations.register("bachata", new Registration(
                dates.subList(0, 5).stream().map(d -> new ClassPick(d.scheduleId(), d.date())).toList(),
                "Ana", "Lopez", "ana.bundle@example.com", null, false, PaymentMethod.IN_PERSON, true));
        Long anaId = studentRepository.findByEmailIgnoreCase("ana.bundle@example.com").orElseThrow().getId();
        List<Booking> saved = bookingRepository.findByStudentIdOrderByBookedAtDesc(anaId);
        UUID recorded = saved.stream().map(Booking::getBundleId).filter(Objects::nonNull).findFirst().orElseThrow();

        RegisteredStudent.Booking[] now = bookingsOf(anaId);
        assertThat(now).filteredOn(b -> recorded.equals(b.bundleId())).hasSize(4);

        // As if booked before migration V10: worked out from the prices and the registration
        saved.forEach(b -> b.setBundleId(null));
        bookingRepository.flush();
        RegisteredStudent.Booking[] older = bookingsOf(anaId);
        assertThat(Arrays.stream(older).map(RegisteredStudent.Booking::bundleId).filter(Objects::nonNull)
                .distinct()).hasSize(1);
        assertThat(older).filteredOn(b -> b.bundleId() != null).hasSize(4)
                .allSatisfy(b -> assertThat(b.price()).isEqualByComparingTo("16.00"));
        assertThat(older).filteredOn(b -> b.bundleId() == null).singleElement()
                .satisfies(b -> assertThat(b.price()).isEqualByComparingTo("0.00"));
    }

    @Test
    void markingOneClassOfABundleMarksTheWholeBundleWithOneEmail() {
        DanceClassEntity bachata = danceClasses.findBySlugAndActiveTrue("bachata").orElseThrow();
        bachata.setPrice(new BigDecimal("20.00"));
        bachata.setPrice4Classes(new BigDecimal("16.00"));
        danceClasses.flush();
        openMonths.save(new RegistrationMonth(YearMonth.of(2027, 3), null));
        List<ClassDate> dates = registrations.dates("bachata", "2027-03").dates();
        // Free first class + a bundle of 4 + 1 at the regular price
        registrations.register("bachata", new Registration(
                dates.subList(0, 6).stream().map(d -> new ClassPick(d.scheduleId(), d.date())).toList(),
                "Ana", "Lopez", "ana.whole@example.com", null, false, PaymentMethod.IN_PERSON, true));
        Long anaId = studentRepository.findByEmailIgnoreCase("ana.whole@example.com").orElseThrow().getId();
        List<Booking> ana = bookingRepository.findByStudentIdOrderByBookedAtDesc(anaId).stream()
                .sorted(Comparator.comparing(b -> b.getSession().getStartsAt())).toList();

        // The second class of the bundle only
        StudentRegistrations.PaymentCheck check = studentRegistrations.markPayment(anaId,
                List.of(ana.get(2).getId()), PaymentStatus.VERIFIED, "boss@example.com");

        // One email, listing the bundle's 4 dates
        assertThat(check.dates()).hasSize(4).allSatisfy(d -> assertThat(d.price()).isEqualByComparingTo("16.00"));
        assertThat(ana.subList(1, 5)).extracting(Booking::getPaymentStatus).containsOnly(PaymentStatus.VERIFIED);
        // The free class and the regular-price class aren't part of it
        assertThat(ana.get(0).getPaymentStatus()).isEqualTo(PaymentStatus.PENDING);
        assertThat(ana.get(5).getPaymentStatus()).isEqualTo(PaymentStatus.PENDING);
    }

    @Test
    void deletingOneClassOfABundleDeletesTheWholeBundle() {
        DanceClassEntity bachata = danceClasses.findBySlugAndActiveTrue("bachata").orElseThrow();
        bachata.setPrice(new BigDecimal("20.00"));
        bachata.setPrice4Classes(new BigDecimal("16.00"));
        danceClasses.flush();
        openMonths.save(new RegistrationMonth(YearMonth.of(2027, 3), null));
        List<ClassDate> dates = registrations.dates("bachata", "2027-03").dates();
        // Free first class + a bundle of 4 + 1 at the regular price
        registrations.register("bachata", new Registration(
                dates.subList(0, 6).stream().map(d -> new ClassPick(d.scheduleId(), d.date())).toList(),
                "Ana", "Lopez", "ana.delete@example.com", null, false, PaymentMethod.IN_PERSON, true));
        Long anaId = studentRepository.findByEmailIgnoreCase("ana.delete@example.com").orElseThrow().getId();
        List<Booking> ana = bookingRepository.findByStudentIdOrderByBookedAtDesc(anaId).stream()
                .sorted(Comparator.comparing(b -> b.getSession().getStartsAt())).toList();

        BookingsDeleted result = studentRegistrations.deleteBookings(anaId, List.of(ana.get(2).getId()),
                "boss@example.com");

        assertThat(result.bookings()).isEqualTo(4);
        assertThat(result.student().bookings()).extracting(RegisteredStudent.Booking::id)
                .containsExactlyInAnyOrder(ana.get(0).getId(), ana.get(5).getId());

        // The last two lines: the student drops off the list, but the student record stays
        BookingsDeleted rest = studentRegistrations.deleteBookings(anaId,
                List.of(ana.get(0).getId(), ana.get(5).getId()), "boss@example.com");
        assertThat(rest.student()).isNull();
        assertThat(studentRegistrations.list()).noneMatch(s -> s.id() == anaId);
        assertThat(studentRepository.findById(anaId)).isPresent();
    }

    @Test
    void adminDeletesAStudentWithAllTheirRegistrations() throws Exception {
        List<Booking> ana = anaBooksTwoDates();
        Long anaId = ana.getFirst().getStudent().getId();
        Long bookingId = ana.get(1).getId();

        // Instructors and students can't; neither can another student's booking id
        users.save(new AppUser("teach.del@example.com", passwordEncoder.encode(PASSWORD), "Tia", "Teacher",
                roles.findByName(Role.INSTRUCTOR).orElseThrow()));
        mvc.perform(delete("/api/admin/students/" + anaId).session(signIn("teach.del@example.com")).with(browserCsrf()))
                .andExpect(status().isForbidden());
        MockHttpSession session = signIn("boss@example.com");
        mvc.perform(post("/api/admin/students/" + (anaId + 1000) + "/bookings/delete").session(session)
                        .with(browserCsrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bookingIds\":[" + bookingId + "]}"))
                .andExpect(status().isNotFound());

        // One class line
        mvc.perform(post("/api/admin/students/" + anaId + "/bookings/delete").session(session).with(browserCsrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"bookingIds\":[" + bookingId + "]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bookings").value(1))
                .andExpect(jsonPath("$.student.bookings.length()").value(1));

        // The whole student
        mvc.perform(delete("/api/admin/students/" + anaId).session(session).with(browserCsrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bookings").value(1));
        assertThat(studentRepository.findByEmailIgnoreCase("ana.pay@example.com")).isEmpty();
        assertThat(bookingRepository.findByStudentIdOrderByBookedAtDesc(anaId)).isEmpty();
        mvc.perform(delete("/api/admin/students/" + anaId).session(session).with(browserCsrf()))
                .andExpect(status().isNotFound());
    }

    private RegisteredStudent.Booking[] bookingsOf(Long studentId) {
        return studentRegistrations.list().stream().filter(s -> s.id() == studentId).findFirst().orElseThrow()
                .bookings().toArray(RegisteredStudent.Booking[]::new);
    }

    @Test
    void onlyAdminsSeeRegisteredStudents() throws Exception {
        users.save(new AppUser("teach@example.com", passwordEncoder.encode(PASSWORD), "Tia", "Teacher",
                roles.findByName(Role.INSTRUCTOR).orElseThrow()));

        mvc.perform(get("/api/admin/students")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin/students").session(signIn("teach@example.com"))).andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/students").session(signIn("stu@example.com"))).andExpect(status().isForbidden());
    }

    @Test
    void adminChangesNeedTheCsrfToken() throws Exception {
        MockHttpSession session = signIn("boss@example.com");

        mvc.perform(post("/api/admin/registration-months/2027-04").session(session))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminAddsAClassWithAWeeklyTimeAndOpensAMonth() throws Exception {
        MockHttpSession session = signIn("boss@example.com");
        long latin = categories.findBySlug("latin-urban").orElseThrow().getId();

        String added = mvc.perform(post("/api/admin/classes").session(session).with(browserCsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Salsa Cubana", "categoryId": %d, "description": "Rueda and partner work.",
                                 "level": "Beginner", "durationMin": 60, "defaultCapacity": 16, "price": 18.5, "price4Classes": 16, "active": true}
                                """.formatted(latin)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.slug").value("salsa-cubana"))
                .andExpect(jsonPath("$.price").value(18.5))
                .andExpect(jsonPath("$.price4Classes").value(16))
                .andReturn().getResponse().getContentAsString();
        long classId = Long.parseLong(added.replaceAll("(?s)^\\{\"id\":(\\d+).*", "$1"));

        // Wednesdays 8 PM
        mvc.perform(post("/api/admin/classes/{id}/schedules", classId).session(session).with(browserCsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dayOfWeek\": 3, \"startTime\": \"20:00\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.schedules[0].dayOfWeek").value(3))
                .andExpect(jsonPath("$.schedules[0].startTime").value("20:00"));

        // On the public website right away
        mvc.perform(get("/api/classes/salsa-cubana"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.schedule[0]").value("Wed 8:00 PM"));

        // April isn't bookable until the admin opens it
        mvc.perform(get("/api/classes/salsa-cubana/dates").param("month", "2027-04"))
                .andExpect(jsonPath("$.open").value(false));
        mvc.perform(post("/api/admin/registration-months/2027-04").session(session).with(browserCsrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.month == '2027-04')].open", hasItem(true)))
                .andExpect(jsonPath("$[?(@.month == '2027-04')].openedBy", hasItem("boss@example.com")));
        mvc.perform(get("/api/classes/salsa-cubana/dates").param("month", "2027-04"))
                .andExpect(jsonPath("$.open").value(true))
                .andExpect(jsonPath("$.dates.length()").value(4))   // April 7, 14, 21, 28
                .andExpect(jsonPath("$.dates[0].spotsLeft").value(16));

        // ...and closing it stops registration again
        mvc.perform(delete("/api/admin/registration-months/2027-04").session(session).with(browserCsrf()))
                .andExpect(status().isOk());
        mvc.perform(get("/api/classes/salsa-cubana/dates").param("month", "2027-04"))
                .andExpect(jsonPath("$.open").value(false));
    }

    @Test
    void adminPicksTheClassCardsRegisterButton() throws Exception {
        MockHttpSession session = signIn("boss@example.com");
        long latin = categories.findBySlug("latin-urban").orElseThrow().getId();
        String form = """
                {"name": "Salsa Cubana", "categoryId": %d, "description": "Rueda and partner work.",
                 "level": "Beginner", "durationMin": 60, "defaultCapacity": 16, "price": 18, "price4Classes": 16,
                 "active": true %s}
                """;

        // Added without choosing: the card shows "Register"
        String added = mvc.perform(post("/api/admin/classes").session(session).with(browserCsrf())
                        .contentType(MediaType.APPLICATION_JSON).content(form.formatted(latin, "")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.registerMixed").value(false))
                .andReturn().getResponse().getContentAsString();
        long classId = Long.parseLong(added.replaceAll("(?s)^\\{\"id\":(\\d+).*", "$1"));
        mvc.perform(get("/api/classes/salsa-cubana")).andExpect(jsonPath("$.registerMixed").value(false));

        // Switched to "Register mixed classes"
        mvc.perform(put("/api/admin/classes/{id}", classId).session(session).with(browserCsrf())
                        .contentType(MediaType.APPLICATION_JSON).content(form.formatted(latin, ", \"registerMixed\": true")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.registerMixed").value(true));
        mvc.perform(get("/api/classes/salsa-cubana")).andExpect(jsonPath("$.registerMixed").value(true));

        // An edit that doesn't send it keeps the choice
        mvc.perform(put("/api/admin/classes/{id}", classId).session(session).with(browserCsrf())
                        .contentType(MediaType.APPLICATION_JSON).content(form.formatted(latin, "")))
                .andExpect(jsonPath("$.registerMixed").value(true));
    }

    @Test
    void sameClassIdTwiceIsRefused() throws Exception {
        MockHttpSession session = signIn("boss@example.com");
        long latin = categories.findBySlug("latin-urban").orElseThrow().getId();

        mvc.perform(post("/api/admin/classes").session(session).with(browserCsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Bachata", "categoryId": %d, "description": "Again.",
                                 "level": "Beginner", "durationMin": 60, "defaultCapacity": 20, "price": 18, "price4Classes": 16, "active": true}
                                """.formatted(latin)))
                .andExpect(status().isConflict());
    }

    @Test
    void newClassNeedsAValidPrice() throws Exception {
        MockHttpSession session = signIn("boss@example.com");
        long latin = categories.findBySlug("latin-urban").orElseThrow().getId();
        String body = """
                {"name": "Kizomba", "categoryId": %d, "description": "Slow and smooth.",
                 "level": "Beginner", "durationMin": 60, "defaultCapacity": 20, "price4Classes": 16, %s "active": true}
                """;

        mvc.perform(post("/api/admin/classes").session(session).with(browserCsrf())
                        .contentType(MediaType.APPLICATION_JSON).content(body.formatted(latin, "")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Set the price of one class."));
        mvc.perform(post("/api/admin/classes").session(session).with(browserCsrf())
                        .contentType(MediaType.APPLICATION_JSON).content(body.formatted(latin, "\"price\": -1,")))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/admin/classes").session(session).with(browserCsrf())
                        .contentType(MediaType.APPLICATION_JSON).content(body.formatted(latin, "\"price\": 18.999,")))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/admin/classes").session(session).with(browserCsrf())
                        .contentType(MediaType.APPLICATION_JSON).content(body.formatted(latin, "\"price\": 0,")))
                .andExpect(status().isCreated())   // a free class is allowed
                .andExpect(jsonPath("$.price").value(0));
    }

    @Test
    void newClassNeedsAValidCostFor4Classes() throws Exception {
        MockHttpSession session = signIn("boss@example.com");
        long latin = categories.findBySlug("latin-urban").orElseThrow().getId();
        String body = """
                {"name": "West Coast Swing", "categoryId": %d, "description": "Smooth partner dance.",
                 "level": "Beginner", "durationMin": 60, "defaultCapacity": 20, "price": 18, %s "active": true}
                """;

        mvc.perform(post("/api/admin/classes").session(session).with(browserCsrf())
                        .contentType(MediaType.APPLICATION_JSON).content(body.formatted(latin, "")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Set the cost per class when 4 classes are taken."));
        mvc.perform(post("/api/admin/classes").session(session).with(browserCsrf())
                        .contentType(MediaType.APPLICATION_JSON).content(body.formatted(latin, "\"price4Classes\": -5,")))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/admin/classes").session(session).with(browserCsrf())
                        .contentType(MediaType.APPLICATION_JSON).content(body.formatted(latin, "\"price4Classes\": 16.001,")))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/admin/classes").session(session).with(browserCsrf())
                        .contentType(MediaType.APPLICATION_JSON).content(body.formatted(latin, "\"price4Classes\": 16.5,")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.price4Classes").value(16.5));
    }

    @Test
    void editingWithoutAPriceKeepsIt() throws Exception {
        MockHttpSession session = signIn("boss@example.com");
        long latin = categories.findBySlug("latin-urban").orElseThrow().getId();
        String added = mvc.perform(post("/api/admin/classes").session(session).with(browserCsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Zouk", "categoryId": %d, "description": "Flowing partner dance.",
                                 "level": "Beginner", "durationMin": 60, "defaultCapacity": 20, "price": 22, "price4Classes": 20, "active": true}
                                """.formatted(latin)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long id = Long.parseLong(added.replaceAll("(?s)^\\{\"id\":(\\d+).*", "$1"));

        // e.g. the Hide button on a class whose price was never set sends price null
        mvc.perform(put("/api/admin/classes/{id}", id).session(session).with(browserCsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Zouk", "categoryId": %d, "description": "Flowing partner dance.",
                                 "level": "Beginner", "durationMin": 60, "defaultCapacity": 20, "price": null, "price4Classes": null, "active": false}
                                """.formatted(latin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false))
                .andExpect(jsonPath("$.price").value(22))
                .andExpect(jsonPath("$.price4Classes").value(20));
    }

    @Test
    void pastMonthCannotBeOpened() throws Exception {
        MockHttpSession session = signIn("boss@example.com");

        mvc.perform(post("/api/admin/registration-months/2027-02").session(session).with(browserCsrf()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void signOutEndsTheSession() throws Exception {
        MockHttpSession session = signIn("boss@example.com");

        mvc.perform(post("/api/auth/logout").session(session).with(browserCsrf())).andExpect(status().isNoContent());
        mvc.perform(get("/api/admin/classes").session(session)).andExpect(status().isUnauthorized());
    }

    @Test
    void signInRecordsTheTime() throws Exception {
        signIn("boss@example.com");

        assertThat(users.findByEmailIgnoreCase("boss@example.com").orElseThrow().getLastLoginAt()).isNotNull();
    }

    private MockHttpSession signIn(String email) throws Exception {
        return (MockHttpSession) mvc.perform(post("/api/auth/login").with(browserCsrf())
                        .contentType(MediaType.APPLICATION_JSON).content(login(email, PASSWORD)))
                .andExpect(status().isOk())
                .andReturn().getRequest().getSession(false);
    }

    /**
     * What the admin page does: read the XSRF-TOKEN cookie set by /api/auth/session and send it back
     * as a cookie and in the X-XSRF-TOKEN header.
     */
    private RequestPostProcessor browserCsrf() throws Exception {
        Cookie token = mvc.perform(get("/api/auth/session")).andReturn().getResponse().getCookie("XSRF-TOKEN");
        assertThat(token).isNotNull();
        return request -> {
            request.setCookies(token);
            request.addHeader("X-XSRF-TOKEN", token.getValue());
            return request;
        };
    }

    private static String login(String email, String password) {
        return "{\"email\": \"%s\", \"password\": \"%s\"}".formatted(email, password);
    }
}
