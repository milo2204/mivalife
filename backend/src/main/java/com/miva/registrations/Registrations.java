package com.miva.registrations;

import static com.miva.classes.ClassCatalog.STUDIO_ZONE;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.miva.domain.Booking;
import com.miva.domain.BookingRepository;
import com.miva.domain.BookingStatus;
import com.miva.domain.ClassSchedule;
import com.miva.domain.ClassSession;
import com.miva.domain.ClassSessionRepository;
import com.miva.domain.DanceClassEntity;
import com.miva.domain.DanceClassRepository;
import com.miva.domain.SessionStatus;
import com.miva.domain.RegistrationMonth;
import com.miva.domain.RegistrationMonthRepository;
import com.miva.domain.Student;
import com.miva.domain.StudentRepository;

/**
 * Turns each class's weekly slots (class_schedule) into bookable dates and books students into them.
 *
 * A class_session row is created the first time someone registers for a date, so the table only
 * holds dates that have bookings (or that the studio added or cancelled by hand). A session with
 * status CANCELLED is not offered. Students are matched by email, so a returning student
 * keeps one student row. Only dates in months an admin has opened (table registration_month)
 * can be booked, and never past ones.
 */
@Service
@Transactional
public class Registrations {

    /** "code" of the 409 problem detail sent when the student's free first class of a class is used. */
    public static final String FREE_CLASS_USED = "FREE_CLASS_USED";

    /** Bookings that take a spot. */
    static final List<BookingStatus> TAKES_A_SPOT = List.of(BookingStatus.BOOKED, BookingStatus.ATTENDED);

    private static final Logger log = LoggerFactory.getLogger(Registrations.class);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("h:mm a", Locale.US);
    private static final DateTimeFormatter SHORT_DATE = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.US);
    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.US);

    private final DanceClassRepository classes;
    private final ClassSessionRepository sessions;
    private final StudentRepository students;
    private final BookingRepository bookings;
    private final RegistrationMonthRepository openMonths;
    private final Clock clock;

    /** clock: the system clock unless a Clock bean exists (tests pin "today" with one). */
    public Registrations(DanceClassRepository classes, ClassSessionRepository sessions,
                         StudentRepository students, BookingRepository bookings,
                         RegistrationMonthRepository openMonths, ObjectProvider<Clock> clock) {
        this.classes = classes;
        this.sessions = sessions;
        this.students = students;
        this.bookings = bookings;
        this.openMonths = openMonths;
        this.clock = clock.getIfAvailable(Clock::systemUTC);
    }

    /**
     * Bookable dates of a class in one month. With no month: the first open month from now on
     * (or this month if none is open). Months that aren't open have no dates.
     */
    @Transactional(readOnly = true)
    public ClassMonth datesIn(String classSlug, YearMonth month) {
        DanceClassEntity danceClass = findClass(classSlug);
        LocalDate today = today();
        YearMonth current = YearMonth.from(today);
        List<YearMonth> open = openMonthsFrom(current);
        YearMonth shown = month != null ? month : open.stream().findFirst().orElse(current);
        YearMonth last = open.isEmpty() ? current : open.getLast();

        boolean isOpen = open.contains(shown);
        LocalDate from = max(shown.atDay(1), today);
        LocalDate to = shown.atEndOfMonth();
        List<ClassDate> dates = !isOpen || from.isAfter(to) ? List.of() : datesBetween(danceClass, from, to);

        return new ClassMonth(danceClass.getSlug(), shown.toString(), current.toString(), last.toString(),
                isOpen, dates);
    }

    /** Months open for registration, from the given one on, soonest first. */
    private List<YearMonth> openMonthsFrom(YearMonth from) {
        return openMonths.findByMonthGreaterThanEqualOrderByMonthAsc(from.atDay(1)).stream()
                .map(RegistrationMonth::getYearMonth)
                .toList();
    }

    /**
     * Books every picked date, or none: each date is checked (and its session locked) before anything
     * is written, so one full, cancelled or already-booked date leaves the others untouched.
     * Error messages start with the date at fault, e.g. "Tue, Dec 8: Sorry, this class is full…".
     * A student who already used their free first class of this class must confirm (paidOk) first.
     */
    public RegistrationResponse register(String classSlug, Registration request) {
        DanceClassEntity danceClass = findClass(classSlug);

        // Duplicates dropped; soonest first, so concurrent requests lock sessions in the same order
        List<Pick> picks = request.picks().stream()
                .distinct()
                .map(p -> resolve(danceClass, p))
                .sorted(Comparator.comparing(Pick::startsAt))
                .toList();

        Student student = findOrCreateStudent(request);
        List<Spot> spots = new ArrayList<>();
        for (Pick pick : picks) {
            spots.add(lockSpot(danceClass, pick, student));
        }
        boolean freeClassUsed = freeClassUsed(student, danceClass);
        if (freeClassUsed && !request.paidOk()) {
            throw freeClassUsedError(danceClass);
        }

        List<BookedDate> booked = new ArrayList<>();
        for (Spot spot : spots) {
            Booking booking = spot.previous();
            if (booking == null) {
                booking = bookings.save(new Booking(spot.session(), student));
            } else {
                booking.rebook();   // was cancelled (or waitlisted / no-show) before
            }
            String time = spot.pick().slot().getStartTime().format(TIME);
            log.info("REGISTRATION #{}: '{}' <{}> for {} on {} at {}{}", booking.getId(), student.getFullName(),
                    student.getEmail(), danceClass.getName(), spot.pick().date(), time,
                    freeClassUsed ? " (free first class already used)" : "");
            booked.add(new BookedDate(spot.pick().date(), time, spot.pick().startsAt()));
        }
        return new RegistrationResponse("registered", danceClass.getName(), booked);
    }

    /** A picked date matched to its weekly slot. */
    private record Pick(ClassSchedule slot, LocalDate date, Instant startsAt) {
    }

    /** A pick whose session is locked and has room; previous = the student's earlier, non-active booking. */
    private record Spot(Pick pick, ClassSession session, Booking previous) {
    }

    /** Checks a pick against the class's schedule; writes nothing. */
    private Pick resolve(DanceClassEntity danceClass, ClassPick pick) {
        LocalDate date = pick.date();
        ClassSchedule slot = danceClass.getSchedules().stream()
                .filter(s -> s.getId().equals(pick.scheduleId()))
                .findFirst()
                .orElseThrow(() -> refuse(HttpStatus.NOT_FOUND, date, "That class time no longer exists."));

        Instant startsAt = startOf(slot, date);
        YearMonth month = YearMonth.from(date);
        if (!openMonths.existsById(month.atDay(1))) {
            throw refuse(HttpStatus.BAD_REQUEST, date, "Registration for "
                    + month.format(MONTH) + " isn't open yet.");
        }
        if (!runsOn(slot, date)) {
            throw refuse(HttpStatus.BAD_REQUEST, date, "This class isn't offered on that date.");
        }
        if (!startsAt.isAfter(clock.instant())) {
            throw refuse(HttpStatus.BAD_REQUEST, date, "That class has already started. Please pick a later date.");
        }
        return new Pick(slot, date, startsAt);
    }

    /** Creates (if needed) and locks the pick's session, and checks the student can take a spot in it. */
    private Spot lockSpot(DanceClassEntity danceClass, Pick pick, Student student) {
        ClassSchedule slot = pick.slot();
        sessions.insertIfAbsent(slot.getId(), danceClass.getId(),
                slot.getInstructor() == null ? null : slot.getInstructor().getId(),
                pick.startsAt(), pick.startsAt().plus(Duration.ofMinutes(slot.effectiveDurationMin())), slot.effectiveCapacity());
        ClassSession session = sessions.lockByScheduleAndStart(slot.getId(), pick.startsAt()).orElseThrow();
        if (session.getStatus() != SessionStatus.SCHEDULED) {
            throw refuse(HttpStatus.CONFLICT, pick.date(), "This class was cancelled on that date. Please pick another one.");
        }

        Booking booking = bookings.findBySessionIdAndStudentId(session.getId(), student.getId()).orElse(null);
        if (booking != null && TAKES_A_SPOT.contains(booking.getStatus())) {
            throw refuse(HttpStatus.CONFLICT, pick.date(), "You're already registered for this class on that date.");
        }
        long taken = bookings.countBySessionIdAndStatusIn(session.getId(), TAKES_A_SPOT);
        if (taken >= session.getCapacity()) {
            throw refuse(HttpStatus.CONFLICT, pick.date(), "Sorry, this class is full on that date. Please pick another one.");
        }
        return new Spot(pick, session, booking);
    }

    /**
     * The first class of each class is free. It counts as used once the student has any booking of
     * this class that isn't cancelled (booked, attended, no-show or waitlisted).
     */
    private boolean freeClassUsed(Student student, DanceClassEntity danceClass) {
        return bookings.existsByStudentIdAndSessionDanceClassIdAndStatusNot(
                student.getId(), danceClass.getId(), BookingStatus.CANCELLED);
    }

    /** 409 with code FREE_CLASS_USED, so the website can ask the student to confirm a paid class. */
    private static ResponseStatusException freeClassUsedError(DanceClassEntity danceClass) {
        ResponseStatusException error = new ResponseStatusException(HttpStatus.CONFLICT,
                "This email has already been registered for " + danceClass.getName()
                        + ", so the free first class benefit for " + danceClass.getName() + " can no longer be used.");
        error.getBody().setProperty("code", FREE_CLASS_USED);
        return error;
    }

    /** "Tue, Dec 8: " + message */
    private static ResponseStatusException refuse(HttpStatus status, LocalDate date, String message) {
        return new ResponseStatusException(status, date.format(SHORT_DATE) + ": " + message);
    }

    private List<ClassDate> datesBetween(DanceClassEntity danceClass, LocalDate from, LocalDate to) {
        Instant now = clock.instant();
        Map<String, ClassSession> existing = sessions
                .findByDanceClassIdAndStartsAtBetweenOrderByStartsAtAsc(danceClass.getId(),
                        from.atStartOfDay(STUDIO_ZONE).toInstant(), to.plusDays(1).atStartOfDay(STUDIO_ZONE).toInstant())
                .stream()
                .filter(s -> s.getSchedule() != null)
                .collect(Collectors.toMap(s -> key(s.getSchedule().getId(), s.getStartsAt()), Function.identity(), (a, b) -> a));

        List<ClassDate> dates = new ArrayList<>();
        for (LocalDate day = from; !day.isAfter(to); day = day.plusDays(1)) {
            for (ClassSchedule slot : danceClass.getSchedules()) {
                if (!runsOn(slot, day)) {
                    continue;
                }
                Instant startsAt = startOf(slot, day);
                if (!startsAt.isAfter(now)) {
                    continue;
                }
                ClassSession session = existing.get(key(slot.getId(), startsAt));
                int spotsLeft;
                if (session == null) {
                    spotsLeft = slot.effectiveCapacity();
                } else if (session.getStatus() != SessionStatus.SCHEDULED) {
                    continue;
                } else {
                    long taken = bookings.countBySessionIdAndStatusIn(session.getId(), TAKES_A_SPOT);
                    spotsLeft = (int) Math.max(0, session.getCapacity() - taken);
                }
                dates.add(new ClassDate(slot.getId(), day, slot.getStartTime().format(TIME), startsAt, spotsLeft));
            }
        }
        dates.sort(Comparator.comparing(ClassDate::startsAt));
        return dates;
    }

    private Student findOrCreateStudent(Registration request) {
        String email = request.email().trim();
        Student student = students.findByEmailIgnoreCase(email).orElseGet(() ->
                students.save(new Student(request.firstName().trim(), request.lastName().trim(), email.toLowerCase(Locale.ROOT))));
        if (student.getPhone() == null && request.phone() != null && !request.phone().isBlank()) {
            student.setPhone(request.phone().trim());
        }
        return student;
    }

    private DanceClassEntity findClass(String slug) {
        return classes.findBySlugAndActiveTrue(slug)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Unknown class: " + slug));
    }

    private LocalDate today() {
        return LocalDate.now(clock.withZone(STUDIO_ZONE));
    }

    private static boolean runsOn(ClassSchedule slot, LocalDate date) {
        return slot.getDay() == date.getDayOfWeek() && slot.isCurrent(date);
    }

    private static Instant startOf(ClassSchedule slot, LocalDate date) {
        return date.atTime(slot.getStartTime()).atZone(STUDIO_ZONE).toInstant();
    }

    private static String key(Long scheduleId, Instant startsAt) {
        return scheduleId + "@" + startsAt;
    }

    private static LocalDate max(LocalDate a, LocalDate b) { return a.isAfter(b) ? a : b; }
}
