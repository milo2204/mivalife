package com.miva.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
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
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import com.jayway.jsonpath.JsonPath;
import com.miva.TestClock;
import com.miva.domain.AppUser;
import com.miva.domain.AppUserRepository;
import com.miva.domain.Role;
import com.miva.domain.RoleRepository;
import com.miva.i18n.Lang;

/**
 * The home page's announcements carousel and its admin API over real HTTP (MockMvc).
 * "Today" is Monday 2027-03-01 (TestClock); each test is rolled back.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestClock.class)
@Transactional
class AnnouncementsTest {

    static final String PASSWORD = "correct horse battery";

    @Autowired private MockMvc mvc;
    @Autowired private AppUserRepository users;
    @Autowired private RoleRepository roles;
    @Autowired private PasswordEncoder passwordEncoder;

    @BeforeEach
    void createUsers() {
        users.save(new AppUser("boss@example.com", passwordEncoder.encode(PASSWORD), "Bea", "Boss",
                roles.findByName(Role.ADMIN).orElseThrow()));
        users.save(new AppUser("teacher@example.com", passwordEncoder.encode(PASSWORD), "Tia", "Teacher",
                roles.findByName(Role.INSTRUCTOR).orElseThrow()));
    }

    @Test
    void onlyAnnouncementManagersCanUseTheAdminApi() throws Exception {
        mvc.perform(get("/api/admin/announcements")).andExpect(status().isUnauthorized());
        MockHttpSession teacher = signIn("teacher@example.com");
        mvc.perform(get("/api/admin/announcements").session(teacher)).andExpect(status().isForbidden());
        mvc.perform(post("/api/admin/announcements").session(teacher).with(browserCsrf())
                        .contentType(MediaType.APPLICATION_JSON).content(form("Hi", "")))
                .andExpect(status().isForbidden());
    }

    @Test
    void websiteShowsOnlyActiveSlidesWithinTheirDatesInOrder() throws Exception {
        MockHttpSession boss = signIn("boss@example.com");
        long open = add(boss, form("Open house", ", \"body\": \"Come and try a class.\""));
        add(boss, form("Hidden", "").replace("\"active\": true", "\"active\": false"));
        add(boss, form("Starts tomorrow", ", \"startsOn\": \"2027-03-02\""));
        add(boss, form("Ended yesterday", ", \"endsOn\": \"2027-02-28\""));
        long lastDay = add(boss, form("Last day today", ", \"startsOn\": \"2027-02-01\", \"endsOn\": \"2027-03-01\""));

        mvc.perform(get("/api/announcements"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].title").value("Open house"))
                .andExpect(jsonPath("$[0].body").value("Come and try a class."))
                .andExpect(jsonPath("$[1].title").value("Last day today"));

        // The admin list has them all, with why each one shows or not
        mvc.perform(get("/api/admin/announcements").session(boss))
                .andExpect(jsonPath("$.length()").value(5))
                .andExpect(jsonPath("$[0].status").value("SHOWING"))
                .andExpect(jsonPath("$[1].status").value("HIDDEN"))
                .andExpect(jsonPath("$[2].status").value("SCHEDULED"))
                .andExpect(jsonPath("$[3].status").value("ENDED"));

        // Reordered: the last one first
        String ids = mvc.perform(get("/api/admin/announcements").session(boss)).andReturn().getResponse()
                .getContentAsString();
        java.util.List<Integer> order = new java.util.ArrayList<>(JsonPath.read(ids, "$[*].id"));
        order.remove(Integer.valueOf((int) lastDay));
        order.addFirst((int) lastDay);
        mvc.perform(put("/api/admin/announcements/order").session(boss).with(browserCsrf())
                        .contentType(MediaType.APPLICATION_JSON).content(order.toString()))
                .andExpect(status().isOk());
        mvc.perform(get("/api/announcements"))
                .andExpect(jsonPath("$[0].title").value("Last day today"))
                .andExpect(jsonPath("$[1].title").value("Open house"));

        // Deleted: gone from the website
        mvc.perform(delete("/api/admin/announcements/{id}", open).session(boss).with(browserCsrf()))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/announcements")).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void spanishPageGetsTheSpanishTextWhenThereIsOne() throws Exception {
        MockHttpSession boss = signIn("boss@example.com");
        add(boss, form("Open house", """
                , "titleEs": "Puertas abiertas", "linkLabel": "See classes", "linkLabelEs": "Ver clases",
                "linkUrl": "/#classes\""""));
        add(boss, form("English only", ""));

        mvc.perform(get("/api/announcements").header(Lang.HEADER, "es"))
                .andExpect(jsonPath("$[0].title").value("Puertas abiertas"))
                .andExpect(jsonPath("$[0].linkLabel").value("Ver clases"))
                .andExpect(jsonPath("$[0].linkUrl").value("/#classes"))
                .andExpect(jsonPath("$[1].title").value("English only"))
                .andExpect(jsonPath("$[1].linkUrl").doesNotExist());
    }

    @Test
    void badButtonsAndDatesAreRefused() throws Exception {
        MockHttpSession boss = signIn("boss@example.com");
        for (String extra : new String[] {
                ", \"linkLabel\": \"Go\", \"linkUrl\": \"javascript:alert(1)\"",
                ", \"linkLabel\": \"Go\", \"linkUrl\": \"//other-site.example\"",
                ", \"linkLabel\": \"Go\"",
                ", \"linkUrl\": \"/#classes\"",
                ", \"startsOn\": \"2027-03-10\", \"endsOn\": \"2027-03-09\""}) {
            mvc.perform(post("/api/admin/announcements").session(boss).with(browserCsrf())
                            .contentType(MediaType.APPLICATION_JSON).content(form("Bad", extra)))
                    .andExpect(status().isBadRequest());
        }
        mvc.perform(post("/api/admin/announcements").session(boss).with(browserCsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(form("Good", ", \"linkLabel\": \"Book\", \"linkUrl\": \"https://example.com/x\"")))
                .andExpect(status().isCreated());
    }

    @Test
    void slideImageIsServedAndRemoved() throws Exception {
        MockHttpSession boss = signIn("boss@example.com");
        long id = add(boss, form("With a photo", ""));
        byte[] png = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 1, 2, 3};

        String saved = mvc.perform(multipart("/api/admin/announcements/{id}/image", id)
                        .file(new MockMultipartFile("image", "slide.png", "image/png", png))
                        .session(boss).with(browserCsrf()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String url = JsonPath.read(saved, "$.imageUrl");
        assertThat(url).startsWith("/api/announcements/" + id + "/image?v=");
        mvc.perform(get("/api/announcements")).andExpect(jsonPath("$[0].imageUrl").value(url));
        mvc.perform(get(url))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "image/png"));

        // Not an image: refused
        mvc.perform(multipart("/api/admin/announcements/{id}/image", id)
                        .file(new MockMultipartFile("image", "x.png", "image/png", "<svg/>".getBytes()))
                        .session(boss).with(browserCsrf()))
                .andExpect(status().isBadRequest());

        mvc.perform(delete("/api/admin/announcements/{id}/image", id).session(boss).with(browserCsrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.imageUrl").doesNotExist());
        mvc.perform(get("/api/announcements/{id}/image", id)).andExpect(status().isNotFound());
    }

    /** A form with this title, active, plus extra JSON fields (each starting with a comma). */
    private static String form(String title, String extra) {
        return "{\"title\": \"%s\", \"active\": true %s}".formatted(title, extra);
    }

    private long add(MockHttpSession session, String form) throws Exception {
        String body = mvc.perform(post("/api/admin/announcements").session(session).with(browserCsrf())
                        .contentType(MediaType.APPLICATION_JSON).content(form))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private MockHttpSession signIn(String email) throws Exception {
        return (MockHttpSession) mvc.perform(post("/api/auth/login").with(browserCsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\": \"%s\", \"password\": \"%s\"}".formatted(email, PASSWORD)))
                .andExpect(status().isOk())
                .andReturn().getRequest().getSession(false);
    }

    /** What the admin page does: send the XSRF-TOKEN cookie back as a cookie and in the X-XSRF-TOKEN header. */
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
