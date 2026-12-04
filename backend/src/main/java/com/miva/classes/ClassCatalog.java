package com.miva.classes;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.miva.domain.ClassSchedule;
import com.miva.domain.DanceClassEntity;
import com.miva.domain.DanceClassRepository;

/**
 * The studio's class list, read from the database (tables dance_class, class_category, class_schedule)
 * and turned into the JSON shape the website expects (com.miva.classes.DanceClass).
 * Classes and weekly times are managed on the admin page (/admin.html, API in com.miva.admin).
 */
@Service
@Transactional(readOnly = true)
public class ClassCatalog {

    /** The studio's time zone: decides which date counts as "today" for schedule validity. */
    public static final ZoneId STUDIO_ZONE = ZoneId.of("America/New_York");

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("h:mm a", Locale.US);

    private final DanceClassRepository classes;
    private final Clock clock;

    /** clock: the system clock unless a Clock bean exists (tests pin "today" with one). */
    public ClassCatalog(DanceClassRepository classes, ObjectProvider<Clock> clock) {
        this.classes = classes;
        this.clock = clock.getIfAvailable(Clock::systemUTC);
    }

    public List<DanceClass> findAll() {
        LocalDate today = today();
        return classes.findByActiveTrueOrderBySortOrderAsc().stream()
                .map(c -> toApi(c, today))
                .toList();
    }

    public Optional<DanceClass> findById(String slug) {
        LocalDate today = today();
        return classes.findBySlugAndActiveTrue(slug).map(c -> toApi(c, today));
    }

    private LocalDate today() {
        return LocalDate.now(clock.withZone(STUDIO_ZONE));
    }

    private static DanceClass toApi(DanceClassEntity c, LocalDate today) {
        List<String> slots = c.getSchedules().stream()
                .filter(s -> s.isCurrent(today))
                .map(ClassCatalog::formatSlot)
                .toList();
        return new DanceClass(
                c.getSlug(),
                c.getName(),
                c.getCategory().getName(),
                c.getDescription(),
                c.getLevel(),
                c.getDurationMin(),
                slots);
    }

    /** e.g. "Tue 7:30 PM" */
    static String formatSlot(ClassSchedule s) {
        return s.getDay().getDisplayName(TextStyle.SHORT, Locale.US) + " " + s.getStartTime().format(TIME);
    }
}
