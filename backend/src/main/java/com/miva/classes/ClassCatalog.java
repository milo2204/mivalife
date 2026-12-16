package com.miva.classes;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import java.util.Optional;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.miva.domain.ClassImage;
import com.miva.domain.ClassImageRepository;
import com.miva.domain.ClassSchedule;
import com.miva.domain.DanceClassEntity;
import com.miva.domain.DanceClassRepository;
import com.miva.i18n.Lang;
import com.miva.registrations.ClassDate;
import com.miva.registrations.Registrations;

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
    private final Registrations registrations;
    private final ClassImageRepository images;
    private final Clock clock;

    /** clock: the system clock unless a Clock bean exists (tests pin "today" with one). */
    public ClassCatalog(DanceClassRepository classes, Registrations registrations, ClassImageRepository images,
                        ObjectProvider<Clock> clock) {
        this.classes = classes;
        this.registrations = registrations;
        this.images = images;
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

    /** The photo on a class's card, hidden classes included (the admin page shows theirs too). */
    public Optional<ClassImage> image(String slug) {
        return classes.findBySlug(slug)
                .filter(c -> c.getImageUpdatedAt() != null)
                .flatMap(c -> images.findById(c.getId()));
    }

    private LocalDate today() {
        return LocalDate.now(clock.withZone(STUDIO_ZONE));
    }

    private DanceClass toApi(DanceClassEntity c, LocalDate today) {
        // Weekly times running now or starting later (e.g. from next month), so the cards show them early
        List<ClassSchedule> current = c.getSchedules().stream()
                .filter(s -> s.isCurrentOrUpcoming(today))
                .toList();
        Map<Long, ClassDate> next = registrations.nextDatePerSlot(c);
        List<ClassSlot> slots = current.stream()
                .map(s -> slotOf(s, next.get(s.getId())))
                .toList();
        // Lang: the Spanish text from the admin page when the website is in Spanish
        return new DanceClass(
                c.getSlug(),
                Lang.name(c),
                Lang.name(c.getCategory()),
                Lang.description(c),
                Lang.level(c),
                c.getDurationMin(),
                current.stream().map(ClassCatalog::formatSlot).toList(),
                slots,
                c.getImageUrl(),
                c.isRegisterMixed());
    }

    /** A weekly time with its next date's spots; without a next date, only its capacity. */
    private static ClassSlot slotOf(ClassSchedule s, ClassDate next) {
        var end = s.getStartTime().plusMinutes(s.effectiveDurationMin());
        return next == null
                ? new ClassSlot(formatSlot(s), s.getDay(), s.getStartTime(), end, null, null, s.effectiveCapacity())
                : new ClassSlot(formatSlot(s), s.getDay(), s.getStartTime(), end, next.date(), next.spotsLeft(),
                        next.capacity());
    }

    /** e.g. "Tue 7:30 PM" */
    static String formatSlot(ClassSchedule s) {
        return s.getDay().getDisplayName(TextStyle.SHORT, Locale.US) + " " + s.getStartTime().format(TIME);
    }
}
