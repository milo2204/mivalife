package com.miva.admin;

import static com.miva.classes.ClassCatalog.STUDIO_ZONE;

import java.text.Normalizer;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.miva.domain.AppUserRepository;
import com.miva.domain.BookingRepository;
import com.miva.domain.BookingStatus;
import com.miva.domain.ClassCategory;
import com.miva.domain.ClassCategoryRepository;
import com.miva.domain.ClassImage;
import com.miva.domain.ClassImageRepository;
import com.miva.domain.ClassSchedule;
import com.miva.domain.ClassScheduleRepository;
import com.miva.domain.ClassSessionRepository;
import com.miva.domain.DanceClassEntity;
import com.miva.domain.DanceClassRepository;
import com.miva.domain.Instructor;
import com.miva.domain.InstructorRepository;
import com.miva.domain.PaymentStatus;
import com.miva.domain.RegistrationMonth;
import com.miva.domain.RegistrationMonthRepository;

/** What the admin page can do: classes, their weekly times, and which months are open for registration. */
@Service
@Transactional
public class StudioAdmin {

    /** How many months, from the current one, the admin page lists for opening and closing. */
    static final int MONTHS_LISTED = 12;

    private static final Logger log = LoggerFactory.getLogger(StudioAdmin.class);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    private final DanceClassRepository classes;
    private final ClassCategoryRepository categories;
    private final ClassScheduleRepository schedules;
    private final ClassSessionRepository sessions;
    private final InstructorRepository instructors;
    private final RegistrationMonthRepository openMonths;
    private final AppUserRepository users;
    private final BookingRepository bookings;
    private final ClassImageRepository images;
    private final Clock clock;

    public StudioAdmin(DanceClassRepository classes, ClassCategoryRepository categories,
                       ClassScheduleRepository schedules, ClassSessionRepository sessions,
                       InstructorRepository instructors, RegistrationMonthRepository openMonths,
                       AppUserRepository users, BookingRepository bookings, ClassImageRepository images,
                       ObjectProvider<Clock> clock) {
        this.bookings = bookings;
        this.images = images;
        this.classes = classes;
        this.categories = categories;
        this.schedules = schedules;
        this.sessions = sessions;
        this.instructors = instructors;
        this.openMonths = openMonths;
        this.users = users;
        this.clock = clock.getIfAvailable(Clock::systemUTC);
    }

    // ---------------------------------------------------------------- classes

    @Transactional(readOnly = true)
    public List<AdminClass> listClasses() {
        return classes.findAllByOrderBySortOrderAscIdAsc().stream().map(StudioAdmin::toAdmin).toList();
    }

    @Transactional(readOnly = true)
    public AdminOptions options() {
        return new AdminOptions(
                categories.findAllByOrderBySortOrderAsc().stream()
                        .map(c -> new AdminOptions.Option(c.getId(), c.getName())).toList(),
                instructors.findByActiveTrueOrderByFirstNameAsc().stream()
                        .map(i -> new AdminOptions.Option(i.getId(), i.getFullName())).toList());
    }

    public AdminClass addClass(ClassForm form, String adminEmail) {
        if (form.price() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Set the price of one class.");
        }
        if (form.price4Classes() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Set the cost per class when 4 classes are taken.");
        }
        String slug = form.slug() == null || form.slug().isBlank() ? slugOf(form.name()) : form.slug();
        if (slug.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Give the class a name with letters or digits.");
        }
        if (classes.existsBySlug(slug)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "A class with the id \"" + slug + "\" already exists. Pick another name or id.");
        }
        DanceClassEntity c = new DanceClassEntity(slug, form.name().trim(), category(form.categoryId()),
                form.description().trim(), form.level().trim(), form.durationMin());
        c.setDefaultCapacity(form.defaultCapacity());
        c.setPrice(form.price());
        c.setPrice4Classes(form.price4Classes());
        c.setActive(form.active());
        c.setRegisterMixed(Boolean.TRUE.equals(form.registerMixed()));
        setSpanish(c, form);
        c.setSortOrder(classes.maxSortOrder() + 1);
        classes.save(c);
        log.info("ADMIN <{}> added class '{}' ({})", adminEmail, c.getName(), slug);
        return toAdmin(c);
    }

    public AdminClass updateClass(long id, ClassForm form, String adminEmail) {
        DanceClassEntity c = danceClass(id);
        c.setName(form.name().trim());
        c.setCategory(category(form.categoryId()));
        c.setDescription(form.description().trim());
        c.setLevel(form.level().trim());
        c.setDurationMin(form.durationMin());
        c.setDefaultCapacity(form.defaultCapacity());
        if (form.price() != null) {
            c.setPrice(form.price());
        }
        if (form.price4Classes() != null) {
            c.setPrice4Classes(form.price4Classes());
        }
        c.setActive(form.active());
        if (form.registerMixed() != null) {
            c.setRegisterMixed(form.registerMixed());
        }
        setSpanish(c, form);
        log.info("ADMIN <{}> updated class '{}' ({})", adminEmail, c.getName(), c.getSlug());
        return toAdmin(c);
    }

    /** The Spanish text for the website's Spanish page; empty = show the English text. */
    private static void setSpanish(DanceClassEntity c, ClassForm form) {
        c.setNameEs(form.nameEs());
        c.setDescriptionEs(form.descriptionEs());
        c.setLevelEs(form.levelEs());
    }

    /** How many students registered for a class, and how many of them paid: shown before deleting it. */
    @Transactional(readOnly = true)
    public ClassUsage usage(long id) {
        DanceClassEntity c = danceClass(id);
        return new ClassUsage(c.getId(), c.getName(),
                bookings.countBySessionDanceClassIdAndStatusNot(id, BookingStatus.CANCELLED),
                bookings.countBySessionDanceClassIdAndPaymentStatus(id, PaymentStatus.VERIFIED));
    }

    /**
     * Deletes a class for good, with everything that hangs off it: every booking of every date (paid ones
     * included), its dated sessions and its weekly times. Students stay. Hide keeps the history instead.
     */
    public ClassUsage deleteClass(long id, String adminEmail) {
        ClassUsage usage = usage(id);
        String slug = danceClass(id).getSlug();
        // Plain SQL, children first; the last call clears the persistence context of the deleted entities
        int deletedBookings = bookings.deleteAllOfClass(id);
        sessions.deleteAllOfClass(id);
        schedules.deleteAllOfClass(id);
        classes.deleteRow(id);
        log.info("ADMIN <{}> deleted class '{}' ({}) and its {} bookings", adminEmail, usage.name(), slug,
                deletedBookings);
        return usage;
    }

    /** Sets or replaces the photo on the class's card; the website shows it right away. */
    public AdminClass setPhoto(long id, ClassPhoto photo, String adminEmail) {
        DanceClassEntity c = danceClass(id);
        images.findById(id).ifPresentOrElse(
                image -> image.replace(photo.contentType(), photo.data()),
                () -> images.save(new ClassImage(id, photo.contentType(), photo.data())));
        c.setImageUpdatedAt(clock.instant());
        log.info("ADMIN <{}> set the photo of '{}' ({}, {} KB)", adminEmail, c.getName(), photo.contentType(),
                photo.data().length / 1024);
        return toAdmin(c);
    }

    /** Takes the photo off the class's card. */
    public AdminClass removePhoto(long id, String adminEmail) {
        DanceClassEntity c = danceClass(id);
        images.findById(id).ifPresent(images::delete);
        if (c.getImageUpdatedAt() != null) {
            c.setImageUpdatedAt(null);
            log.info("ADMIN <{}> removed the photo of '{}'", adminEmail, c.getName());
        }
        return toAdmin(c);
    }

    // ---------------------------------------------------------------- categories

    /** Every category in the order the website shows them, with the classes in each. */
    @Transactional(readOnly = true)
    public List<AdminCategory> listCategories() {
        Map<Long, List<String>> classNames = new TreeMap<>();
        for (DanceClassEntity c : classes.findAllByOrderBySortOrderAscIdAsc()) {
            classNames.computeIfAbsent(c.getCategory().getId(), id -> new ArrayList<>()).add(c.getName());
        }
        return categories.findAllByOrderBySortOrderAscIdAsc().stream()
                .map(cat -> new AdminCategory(cat.getId(), cat.getSlug(), cat.getName(), cat.getSortOrder(),
                        classNames.getOrDefault(cat.getId(), List.of()), cat.getNameEs()))
                .toList();
    }

    public List<AdminCategory> addCategory(CategoryForm form, String adminEmail) {
        String slug = form.slug() == null || form.slug().isBlank() ? slugOf(form.name()) : form.slug();
        if (slug.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Give the category a name with letters or digits.");
        }
        if (categories.existsBySlug(slug)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "A category with the id \"" + slug + "\" already exists. Pick another name or id.");
        }
        int sortOrder = form.sortOrder() != null ? form.sortOrder() : categories.maxSortOrder() + 1;
        ClassCategory added = new ClassCategory(slug, form.name().trim(), sortOrder);
        added.setNameEs(form.nameEs());
        categories.save(added);
        log.info("ADMIN <{}> added category '{}' ({})", adminEmail, form.name().trim(), slug);
        return listCategories();
    }

    /** Renames a category or moves it in the order; its id (slug) stays. */
    public List<AdminCategory> updateCategory(long id, CategoryForm form, String adminEmail) {
        ClassCategory cat = categoryById(id);
        cat.setName(form.name().trim());
        cat.setNameEs(form.nameEs());
        if (form.sortOrder() != null) {
            cat.setSortOrder(form.sortOrder());
        }
        categories.flush();
        log.info("ADMIN <{}> updated category '{}' ({})", adminEmail, cat.getName(), cat.getSlug());
        return listCategories();
    }

    /** Deletes an empty category. One with classes is refused: move or delete its classes first. */
    public List<AdminCategory> deleteCategory(long id, String adminEmail) {
        ClassCategory cat = categoryById(id);
        List<String> inIt = classes.findByCategoryIdOrderBySortOrderAscIdAsc(id).stream()
                .map(DanceClassEntity::getName).toList();
        if (!inIt.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "\"" + cat.getName() + "\" still has " + (inIt.size() == 1 ? "a class" : inIt.size() + " classes")
                            + ": " + String.join(", ", inIt)
                            + ". Move them to another category (Edit on the class) or delete them first.");
        }
        categories.delete(cat);
        categories.flush();
        log.info("ADMIN <{}> deleted category '{}' ({})", adminEmail, cat.getName(), cat.getSlug());
        return listCategories();
    }

    // ---------------------------------------------------------------- weekly times

    public AdminClass addSlot(long classId, SlotForm form, String adminEmail) {
        DanceClassEntity c = danceClass(classId);
        LocalDate validFrom = form.validFrom() != null ? form.validFrom() : today();
        if (form.validUntil() != null && form.validUntil().isBefore(validFrom)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The end date must be on or after the start date.");
        }
        ClassSchedule slot = new ClassSchedule(c, DayOfWeek.of(form.dayOfWeek()), form.startTime());
        slot.setDurationMin(form.durationMin());
        slot.setCapacity(form.capacity());
        slot.setInstructor(form.instructorId() == null ? null : instructor(form.instructorId()));
        slot.setValidFrom(validFrom);
        slot.setValidUntil(form.validUntil());
        schedules.save(slot);
        c.getSchedules().add(slot);
        log.info("ADMIN <{}> added {} {} to '{}'", adminEmail, slot.getDay(), form.startTime(), c.getName());
        return toAdmin(c);
    }

    /**
     * Removes a weekly time. If dated sessions already came from it (bookings, cancellations), it is
     * only switched off, so their history stays: no new dates are offered, existing bookings remain.
     */
    public AdminClass removeSlot(long slotId, String adminEmail) {
        ClassSchedule slot = schedules.findById(slotId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "That class time doesn't exist."));
        DanceClassEntity c = slot.getDanceClass();
        if (sessions.existsByScheduleId(slotId)) {
            slot.setActive(false);
        } else {
            c.getSchedules().remove(slot);
            schedules.delete(slot);
        }
        log.info("ADMIN <{}> removed {} {} from '{}'", adminEmail, slot.getDay(), slot.getStartTime(), c.getName());
        return toAdmin(c);
    }

    // ---------------------------------------------------------------- registration months

    /** The current month and the next ones (MONTHS_LISTED in all), plus any open month further ahead. */
    @Transactional(readOnly = true)
    public List<MonthStatus> months() {
        YearMonth current = YearMonth.from(today());
        Map<YearMonth, MonthStatus> byMonth = new TreeMap<>();
        for (int i = 0; i < MONTHS_LISTED; i++) {
            YearMonth m = current.plusMonths(i);
            byMonth.put(m, new MonthStatus(m.toString(), false, null, null));
        }
        for (RegistrationMonth open : openMonths.findByMonthGreaterThanEqualOrderByMonthAsc(current.atDay(1))) {
            byMonth.put(open.getYearMonth(), new MonthStatus(open.getYearMonth().toString(), true, open.getOpenedAt(),
                    open.getOpenedBy() == null ? null : open.getOpenedBy().getEmail()));
        }
        return new ArrayList<>(byMonth.values());
    }

    public List<MonthStatus> openMonth(YearMonth month, long adminUserId, String adminEmail) {
        if (month.isBefore(YearMonth.from(today()))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "That month is over. Pick this month or a later one.");
        }
        if (!openMonths.existsById(month.atDay(1))) {
            openMonths.save(new RegistrationMonth(month, users.getReferenceById(adminUserId)));
            log.info("ADMIN <{}> opened {} for registration", adminEmail, month);
        }
        return months();
    }

    /** Stops new registrations for the month; bookings already made stay. */
    public List<MonthStatus> closeMonth(YearMonth month, String adminEmail) {
        if (openMonths.existsById(month.atDay(1))) {
            openMonths.deleteById(month.atDay(1));
            log.info("ADMIN <{}> closed {} for registration", adminEmail, month);
        }
        return months();
    }

    // ---------------------------------------------------------------- helpers

    /** "Hip Hop" -> "hip-hop", "Salsa Cubana!" -> "salsa-cubana", "Ñandú" -> "nandu" */
    static String slugOf(String name) {
        String ascii = Normalizer.normalize(name, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        String slug = ascii.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("(^-+|-+$)", "");
        return slug.length() > 60 ? slug.substring(0, 60).replaceAll("-+$", "") : slug;
    }

    private LocalDate today() {
        return LocalDate.now(clock.withZone(STUDIO_ZONE));
    }

    private DanceClassEntity danceClass(long id) {
        return classes.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "That class doesn't exist."));
    }

    private ClassCategory category(long id) {
        return categories.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Pick a category from the list."));
    }

    private ClassCategory categoryById(long id) {
        return categories.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "That category doesn't exist."));
    }

    private Instructor instructor(long id) {
        return instructors.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Pick an instructor from the list."));
    }

    private static AdminClass toAdmin(DanceClassEntity c) {
        List<AdminClass.Slot> slots = c.getSchedules().stream()
                .sorted((a, b) -> a.getDayOfWeek() != b.getDayOfWeek()
                        ? Integer.compare(a.getDayOfWeek(), b.getDayOfWeek())
                        : a.getStartTime().compareTo(b.getStartTime()))
                .map(s -> new AdminClass.Slot(s.getId(), s.getDayOfWeek(), s.getStartTime().format(TIME),
                        s.getDurationMin(), s.getCapacity(),
                        s.getInstructor() == null ? null : s.getInstructor().getId(),
                        s.getInstructor() == null ? null : s.getInstructor().getFullName(),
                        s.getValidFrom(), s.getValidUntil(), s.isActive()))
                .toList();
        return new AdminClass(c.getId(), c.getSlug(), c.getName(), c.getCategory().getId(), c.getCategory().getName(),
                c.getDescription(), c.getLevel(), c.getDurationMin(), c.getDefaultCapacity(), c.getPrice(),
                c.getPrice4Classes(), c.isActive(),
                c.getSortOrder(), slots, c.getNameEs(), c.getDescriptionEs(), c.getLevelEs(), c.getImageUrl(),
                c.isRegisterMixed());
    }
}
