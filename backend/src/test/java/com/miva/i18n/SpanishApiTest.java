package com.miva.i18n;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import com.miva.TestClock;

/** The main page's EN | ES switch: X-Miva-Lang: es gets the Spanish class text and messages. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestClock.class)
@Transactional
class SpanishApiTest {

    @Autowired private MockMvc mvc;

    @Test
    void classListIsInSpanishWhenAsked() throws Exception {
        mvc.perform(get("/api/classes").header(Lang.HEADER, "es"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == 'bachata')].description").value(
                        "Aprende el paso básico, la conexión en pareja y el estilo sensual de este clásico dominicano."))
                .andExpect(jsonPath("$[?(@.id == 'bachata')].category").value("Latino y Urbano"))
                .andExpect(jsonPath("$[?(@.id == 'bachata')].level").value("Principiante a intermedio"))
                // No Spanish name entered: the English one
                .andExpect(jsonPath("$[?(@.id == 'bachata')].name").value("Bachata"));
    }

    @Test
    void englishByDefaultEvenForASpanishBrowser() throws Exception {
        mvc.perform(get("/api/classes").header("Accept-Language", "es-ES"))
                .andExpect(jsonPath("$[?(@.id == 'bachata')].category").value("Latin & Urban"));
    }

    @Test
    void messagesAreInSpanishWhenAsked() throws Exception {
        mvc.perform(post("/api/reschedule/lookup").header(Lang.HEADER, "es")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"query\":\"nobody@example.com\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("No encontramos una inscripción para \"nobody@example.com\". "
                        + "Por favor revísalo, o intenta con el correo electrónico con el que te inscribiste."));

        mvc.perform(post("/api/reschedule/lookup")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"query\":\"nobody@example.com\"}"))
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.startsWith("We couldn't find")));
    }
}
