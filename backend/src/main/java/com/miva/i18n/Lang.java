package com.miva.i18n;

import java.time.format.DateTimeFormatter;
import java.util.Locale;

import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import com.miva.domain.ClassCategory;
import com.miva.domain.DanceClassEntity;

/**
 * The website's language for the current request: Spanish when the main page sends {@code X-Miva-Lang: es}
 * (its EN | ES switch), English otherwise. A header of our own rather than the browser's Accept-Language,
 * so pages that aren't translated yet (and the admin page) always get English.
 *
 * Messages keep both languages side by side: {@code Lang.t("English", "Español")}. Emails stay English
 * (they're built in the background, outside the request).
 */
public final class Lang {

    public static final String HEADER = "X-Miva-Lang";

    private static final Locale SPANISH = Locale.forLanguageTag("es-US");

    private Lang() {
    }

    /** Whether the current request asked for Spanish. */
    public static boolean spanish() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes) {
            String lang = attributes.getRequest().getHeader(HEADER);
            return lang != null && lang.trim().toLowerCase(Locale.ROOT).startsWith("es");
        }
        return false;
    }

    /** The message in the request's language. */
    public static String t(String english, String spanish) {
        return spanish() ? spanish : english;
    }

    /** "Thu, Mar 4" or "jue, 4 mar" */
    public static String shortDate(java.time.LocalDate date) {
        return spanish()
                ? date.format(DateTimeFormatter.ofPattern("EEE, d MMM", SPANISH)).replace(".", "")
                : date.format(DateTimeFormatter.ofPattern("EEE, MMM d", Locale.US));
    }

    // Text typed in the admin page: the Spanish version when the page is in Spanish and one was entered.

    public static String name(DanceClassEntity c) {
        return pick(c.getName(), c.getNameEs());
    }

    public static String description(DanceClassEntity c) {
        return pick(c.getDescription(), c.getDescriptionEs());
    }

    public static String level(DanceClassEntity c) {
        return pick(c.getLevel(), c.getLevelEs());
    }

    public static String name(ClassCategory c) {
        return pick(c.getName(), c.getNameEs());
    }

    /** Admin-typed text: the Spanish version when the page is in Spanish and one was entered, else the English. */
    public static String pick(String english, String spanish) {
        return spanish() && spanish != null && !spanish.isBlank() ? spanish : english;
    }
}
