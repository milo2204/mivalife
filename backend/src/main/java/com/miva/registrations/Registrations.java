package com.miva.registrations;

import static com.miva.classes.ClassCatalog.STUDIO_ZONE;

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
import com.miva.domain.Student;
import com.miva.domain.StudentRepository;

/**
 * Turns each class's weekly slots (class_schedule) into bookable dates and books students into them.
 *
 * A class_session row is created the first time someone registers for a date, so the table only
 * holds dates that have bookings (or that the studio added or cancelled by hand). A session with
 * status CANCELLED is not offered. Students are matched by email, so a returning student
 * keeps one student row.
 */
@Service
@Transactional
public class Registrations {

    /** How far ahead students can book. */
    static final int BOOKING_WINDOW_DAYS = 60;

    /** Bookings that take a spot. */
    static final List<BookingStatus> TAKES_A_SPOT = List.of(BookingStatus.BOOKED, BookingStatus.ATTENDED);

    private static final Logger log = LoggerFactory.getLogger(Registrations.class);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("h:mm a", Locale.US);

    private final DanceClassRepository classes;
    private final ClassSessionRepository sessions;
    private final StudentRepository students;
    private final BookingRepository bookings;

    public Registrations(DanceClassRepository classes, ClassSessionRepository sessions,
                         StudentRepository students, BookingRepository bookings) {
        this.classes = classes;
        this.sessions = sessions;
        this.students = students;
        this.bookings = bookings;
    }

    /** Bookable dates of a class in one month (null = this month). */
    @Transactional(readOnly = true)
    public ClassMonth datesIn(String classSlug, YearMonth month) {
        DanceClassEntity danceClass = findClass(classSlug);
        LocalDate today = LocalDate.now(STUDIO_ZONE);
        LocalDate lastDay = today.plusDays(BOOKING_WINDOW_DAYS);
        YearMonth shown = month != null ? month : YearMonth.from(today);

        LocalDate from = max(shown.atDay(1), today);
        LocalDate to = min(shown.atEndOfMonth(), lastDay);
        List<ClassDate> dates = from.isAfter(to) ? List.of() : datesBetween(danceClass, from, to);

        return new ClassMonth(danceClass.getSlug(), shown.toString(),
                YearMonth.from(today).toString(), YearMonth.from(lastDay).toString(), dates);
    }

    public RegistrationResponse register(String classSlug, Registration request) {
        DanceClassEntity danceClass = findClass(classSlug);
        ClassSchedule slot = danceClass.getSchedules().stream()
                .filter(s -> s.getId().equals(request.scheduleId()))
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "That class time no longer exists."));

        LocalDate date = request.date();
        LocalDate today = LocalDate.now(STUDIO_ZONE);
        Instant startsAt = startOf(slot, date);
        if (!runsOn(slot, date) || date.isAfter(today.plusDays(BOOKING_WINDOW_DAYS))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "This class isn't offered on that date.");
        }
        if (!startsAt.isAfter(Instant.now())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "That class has already started. Please pick a later date.");
        }

        sessions.insertIfAbsent(slot.getId(), danceClass.getId(),
                slot.getInstructor() == null ? null : slot.getInstructor().getId(),
                startsAt, startsAt.plus(Duration.ofMinutes(slot.effectiveDurationMin())), slot.effectiveCapacity());
        ClassSession session = sessions.lockByScheduleAndStart(slot.getId(), startsAt).orElseThrow();
        if (session.getStatus() != SessionStatus.SCHEDULED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This class was cancelled on that date. Please pick another one.");
        }

        Student student = findOrCreateStudent(request);
        Booking booking = bookings.findBySessionIdAndStudentId(session.getId(), student.getId()).orElse(null);
        if (booking != null && TAKES_A_SPOT.contains(booking.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "You're already registered for this class on that date.");
        }
        long taken = bookings.countBySessionIdAndStatusIn(session.getId(), TAKES_A_SPOT);
        if (taken >= session.getCapacity()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Sorry, this class is full on that date. Please pick another one.");
        }

        if (booking == null) {
            booking = bookings.save(new Booking(session, student));
        } else {
            booking.rebook();   // was cancelled (or waitlisted / no-show) before
        }
        log.info("REGISTRATION #{}: '{}' <{}> for {} on {} at {}", booking.getId(), student.getFullName(),
                student.getEmail(), danceClass.getName(), date, slot.getStartTime().format(TIME));
        return new RegistrationResponse("registered", danceClass.getName(), date, slot.getStartTime().format(TIME), startsAt);
    }

    private List<ClassDate> datesBetween(DanceClassEntity danceClass, LocalDate from, LocalDate to) {
        Instant now = Instant.now();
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
    private static LocalDate min(LocalDate a, LocalDate b) { return a.isBefore(b) ? a : b; }
}
