package com.miva.registrations;

import static com.miva.classes.ClassCatalog.STUDIO_ZONE;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.miva.i18n.Lang;

import com.miva.domain.Booking;
import com.miva.domain.BookingRepository;
import com.miva.domain.BookingStatus;
import com.miva.domain.ClassSchedule;
import com.miva.domain.ClassScheduleRepository;
import com.miva.domain.ClassSession;
import com.miva.domain.ClassSessionRepository;
import com.miva.domain.DanceClassEntity;
import com.miva.domain.DanceClassRepository;
import com.miva.domain.PaymentMethod;
import com.miva.domain.SessionStatus;
import com.miva.domain.RegistrationMonth;
import com.miva.domain.RegistrationMonthRepository;
import com.miva.domain.Student;
import com.miva.privacy.Masked;
import com.miva.privacy.PrivacyPolicy;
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

    /** Size of a bundle: each full group of this many same-priced dates costs price_4_classes per date. */
    static final int FOUR_CLASSES = 4;

    /** Bookings that take a spot. */
    static final List<BookingStatus> TAKES_A_SPOT = List.of(BookingStatus.BOOKED, BookingStatus.ATTENDED);

    private static final Logger log = LoggerFactory.getLogger(Registrations.class);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("h:mm a", Locale.US);
    private static final DateTimeFormatter SHORT_DATE = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.US);
    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.US);
    private static final DateTimeFormatter MONTH_ES =
            DateTimeFormatter.ofPattern("MMMM 'de' yyyy", Locale.forLanguageTag("es-US"));

    private final DanceClassRepository classes;
    private final ClassScheduleRepository schedules;
    private final ClassSessionRepository sessions;
    private final StudentRepository students;
    private final BookingRepository bookings;
    private final RegistrationMonthRepository openMonths;
    private final Clock clock;

    /**
     * clock: the system clock unless a Clock bean exists (tests pin "today" with one).
     */
    public Registrations(DanceClassRepository classes, ClassScheduleRepository schedules,
                         ClassSessionRepository sessions, StudentRepository students, BookingRepository bookings,
                         RegistrationMonthRepository openMonths, ObjectProvider<Clock> clock) {
        this.classes = classes;
        this.schedules = schedules;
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
        return monthOf(danceClass.getSlug(), List.of(danceClass), month);
    }

    /** Like datesIn, but every class on the website together ("Register mixed classes"); classId is null. */
    @Transactional(readOnly = true)
    public ClassMonth calendarIn(YearMonth month) {
        return monthOf(null, classes.findByActiveTrueOrderBySortOrderAsc(), month);
    }

    private ClassMonth monthOf(String classId, List<DanceClassEntity> shownClasses, YearMonth month) {
        LocalDate today = today();
        YearMonth current = YearMonth.from(today);
        List<YearMonth> open = openMonthsFrom(current);
        YearMonth shown = month != null ? month : open.stream().findFirst().orElse(current);
        YearMonth last = open.isEmpty() ? current : open.getLast();

        boolean isOpen = open.contains(shown);
        LocalDate from = max(shown.atDay(1), today);
        LocalDate to = shown.atEndOfMonth();
        List<ClassDate> dates = new ArrayList<>();
        if (isOpen && !from.isAfter(to)) {
            shownClasses.forEach(c -> dates.addAll(datesBetween(c, from, to)));
            dates.sort(Comparator.comparing(ClassDate::startsAt).thenComparing(ClassDate::className));
        }
        return new ClassMonth(classId, shown.toString(), current.toString(), last.toString(), isOpen, dates);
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
     * A student who already used their free first class of a picked class must confirm (paidOk) first.
     */
    public RegistrationResponse register(String classSlug, Registration request, ReceiptFile receipt) {
        return book(findClass(classSlug), request, receipt);
    }

    /** Like register, but the picks may be dates of different classes ("Register mixed classes"). */
    public RegistrationResponse registerMixed(Registration request, ReceiptFile receipt) {
        return book(null, request, receipt);
    }

    /**
     * onlyClass: every pick must be a time of this class; null = any class on the website.
     * receipt: the Zelle receipt image, required when paying through Zelle; only checked here (the
     * controller emails it), never saved.
     */
    private RegistrationResponse book(DanceClassEntity onlyClass, Registration request, ReceiptFile receipt) {
        if (!request.privacyAccepted()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, Lang.t(
                    "Please confirm you have read the privacy policy.",
                    "Por favor confirma que leíste la política de privacidad."));
        }
        // Duplicates dropped; soonest first, so concurrent requests lock sessions in the same order
        List<Pick> picks = request.picks().stream()
                .distinct()
                .map(p -> resolve(onlyClass, p))
                .sorted(Comparator.comparing(Pick::startsAt))
                .toList();

        boolean newStudent = students.findByEmailIgnoreCase(request.email().trim()).isEmpty();
        Student student = findOrCreateStudent(request);
        List<Spot> spots = new ArrayList<>();
        for (Pick pick : picks) {
            spots.add(lockSpot(pick, student));
        }

        // The picked classes, in date order, and those whose free first class this student already used
        Map<Long, DanceClassEntity> picked = new LinkedHashMap<>();
        picks.forEach(p -> picked.putIfAbsent(p.danceClass().getId(), p.danceClass()));
        List<DanceClassEntity> freeClassUsed = picked.values().stream().filter(c -> freeClassUsed(student, c)).toList();
        if (!freeClassUsed.isEmpty() && !request.paidOk()) {
            throw freeClassUsedError(freeClassUsed);
        }

        // Priced before anything is written, so this registration's own bookings don't use up the free class
        List<BookedDate> priced = priceOf(picks, freeClassUsed.stream().map(DanceClassEntity::getId).toList());
        BigDecimal total = totalOf(priced);
        boolean nothingToPay = total != null && total.signum() == 0;
        PaymentMethod payment = nothingToPay ? null : request.paymentMethod();
        if (payment == null && !nothingToPay) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, Lang.t("Choose how you'll pay: in person or through Zelle.",
                    "Elige cómo vas a pagar: en persona o por Zelle."));
        }
        if (payment == PaymentMethod.ZELLE && receipt == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    Lang.t("Upload the image of your Zelle receipt once you've paid.",
                    "Sube la imagen de tu recibo de Zelle cuando hayas pagado."));
        }
        // One id per bundle number, shared by its 4 bookings (which may be of different classes)
        Map<Integer, UUID> bundleIds = new LinkedHashMap<>();
        for (int i = 0; i < spots.size(); i++) {
            Spot spot = spots.get(i);
            BookedDate line = priced.get(i);
            UUID bundleId = line.bundle() == null ? null : bundleIds.computeIfAbsent(
                    line.bundle(), k -> UUID.randomUUID());
            Booking booking = spot.previous();
            if (booking == null) {
                booking = new Booking(spot.session(), student, clock.instant());
            } else {
                booking.rebook();   // was cancelled (or waitlisted / no-show) before
            }
            booking.setPrice(line.price());
            booking.setPaymentMethod(payment);
            booking.setBundleId(bundleId);
            booking = bookings.save(booking);
            log.info("REGISTRATION #{}: student #{} <{}> for {} on {} at {}, {} {}, paying {}", booking.getId(),
                    student.getId(), Masked.email(student.getEmail()), line.className(), line.date(), line.time(), line.rate(),
                    line.price() == null ? "(no price set)" : "$" + line.price(), payment == null ? "nothing" : payment);
        }
        return new RegistrationResponse("registered",
                names(picked.values().stream().map(DanceClassEntity::getName).toList()), priced, total, payment,
                payment == PaymentMethod.ZELLE, newStudent);
    }

    /**
     * What the picks would cost, without booking anything. Checks each pick like a registration does
     * (open month, offered that day, not started) but not spots left, which can change before booking.
     */
    @Transactional(readOnly = true)
    public Quote quote(QuoteRequest request) {
        List<Pick> picks = request.picks().stream()
                .distinct()
                .map(p -> resolve(null, p))
                .sorted(Comparator.comparing(Pick::startsAt))
                .toList();
        String email = request.email() == null ? "" : request.email().trim();
        Student student = email.isEmpty() ? null : students.findByEmailIgnoreCase(email).orElse(null);
        List<Long> freeClassUsed = student == null ? List.of() : picks.stream()
                .map(Pick::danceClass)
                .distinct()
                .filter(c -> freeClassUsed(student, c))
                .map(DanceClassEntity::getId)
                .toList();
        List<BookedDate> priced = priceOf(picks, freeClassUsed);
        return new Quote(priced, totalOf(priced));
    }

    /**
     * Prices picks (soonest first) in bundles of 4:
     *  - dates of classes with the same price AND the same price_4_classes can be bundled together, in any
     *    combination (e.g. 2 Bachata + 2 Salsa when both are $20 / $16 for 4). Within each such price
     *    group, every full group of 4 dates (in date order) is a bundle: its dates cost price_4_classes
     *    each. 5 dates = a bundle of 4 + 1 at the regular price; 8 dates = 2 bundles;
     *  - leftover dates (fewer than 4 in their price group) cost dance_class.price;
     *  - first registration in a class (its free first class isn't used yet): that class's earliest date
     *    is free and does NOT count towards a bundle. So 4 dates = free + 3 at the regular price, and
     *    5 dates = free + a bundle of 4.
     * Bundles are numbered 1, 2, ... across the whole registration, in order of their first date.
     * A class without a 4-class rate has no bundles; a missing price gives null ("to be confirmed").
     */
    private static List<BookedDate> priceOf(List<Pick> picks, List<Long> freeClassUsedIds) {
        // The free dates: each first-time class's earliest pick
        List<Pick> free = new ArrayList<>();
        Map<Long, Boolean> seenClass = new LinkedHashMap<>();
        for (Pick pick : picks) {
            Long classId = pick.danceClass().getId();
            if (seenClass.putIfAbsent(classId, true) == null && !freeClassUsedIds.contains(classId)) {
                free.add(pick);
            }
        }

        // The paid dates that can be bundled, by price group (regular price + 4-class rate), soonest first
        Map<String, List<Pick>> byPriceGroup = new LinkedHashMap<>();
        for (Pick pick : picks) {
            DanceClassEntity c = pick.danceClass();
            if (!free.contains(pick) && c.getPrice4Classes() != null) {
                byPriceGroup.computeIfAbsent(priceGroup(c), k -> new ArrayList<>()).add(pick);
            }
        }
        // Each full group of 4 is a bundle; numbered by its first date
        List<List<Pick>> bundles = new ArrayList<>();
        for (List<Pick> group : byPriceGroup.values()) {
            for (int start = 0; start + FOUR_CLASSES <= group.size(); start += FOUR_CLASSES) {
                bundles.add(group.subList(start, start + FOUR_CLASSES));
            }
        }
        bundles.sort(Comparator.comparing(b -> b.getFirst().startsAt()));
        Map<Pick, Integer> bundleOf = new LinkedHashMap<>();
        for (int i = 0; i < bundles.size(); i++) {
            int number = i + 1;
            bundles.get(i).forEach(p -> bundleOf.put(p, number));
        }

        List<BookedDate> priced = new ArrayList<>();
        for (Pick pick : picks) {
            DanceClassEntity c = pick.danceClass();
            Integer bundle = bundleOf.get(pick);
            Rate rate;
            BigDecimal price;
            if (free.contains(pick)) {
                rate = Rate.FREE_FIRST_CLASS;
                price = BigDecimal.ZERO.setScale(2);
            } else if (bundle != null) {
                rate = Rate.FOUR_CLASS_RATE;
                price = c.getPrice4Classes();
            } else {
                rate = Rate.REGULAR;
                price = c.getPrice();
            }
            priced.add(new BookedDate(pick.date(), pick.slot().getStartTime().format(TIME), pick.startsAt(),
                    Lang.name(c), price, rate, bundle));
        }
        return priced;
    }

    /** Classes with the same key can share a bundle: same regular price and same 4-class rate ("20|16"). */
    private static String priceGroup(DanceClassEntity c) {
        return amount(c.getPrice()) + "|" + amount(c.getPrice4Classes());
    }

    /** 20.00 and 20 give the same text; null = "?" (no price set). */
    private static String amount(BigDecimal value) {
        return value == null ? "?" : value.stripTrailingZeros().toPlainString();
    }

    /** Sum of the prices; null when any is unknown. */
    private static BigDecimal totalOf(List<BookedDate> dates) {
        if (dates.stream().anyMatch(d -> d.price() == null)) {
            return null;
        }
        return dates.stream().map(BookedDate::price).reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add);
    }

    /** A picked date matched to its weekly slot. */
    private record Pick(ClassSchedule slot, LocalDate date, Instant startsAt) {
        DanceClassEntity danceClass() { return slot.getDanceClass(); }
    }

    /** A pick whose session is locked and has room; previous = the student's earlier, non-active booking. */
    private record Spot(Pick pick, ClassSession session, Booking previous) {
    }

    /** Checks a pick against the schedule (and onlyClass, if given); writes nothing. */
    private Pick resolve(DanceClassEntity onlyClass, ClassPick pick) {
        LocalDate date = pick.date();
        ClassSchedule slot = schedules.findById(pick.scheduleId())
                .filter(s -> s.getDanceClass().isActive())
                .filter(s -> onlyClass == null || s.getDanceClass().getId().equals(onlyClass.getId()))
                .orElseThrow(() -> refuse(HttpStatus.NOT_FOUND, date, Lang.t("That class time no longer exists.",
                        "Ese horario de clase ya no existe.")));

        Instant startsAt = startOf(slot, date);
        YearMonth month = YearMonth.from(date);
        if (!openMonths.existsById(month.atDay(1))) {
            throw refuse(HttpStatus.BAD_REQUEST, date, Lang.t(
                    "Registration for " + month.format(MONTH) + " isn't open yet.",
                    "La inscripción para " + month.format(MONTH_ES) + " aún no está abierta."));
        }
        if (!runsOn(slot, date)) {
            throw refuse(HttpStatus.BAD_REQUEST, date, Lang.t("This class isn't offered on that date.",
                    "Esta clase no se ofrece en esa fecha."));
        }
        if (!startsAt.isAfter(clock.instant())) {
            throw refuse(HttpStatus.BAD_REQUEST, date, Lang.t(
                    "That class has already started. Please pick a later date.",
                    "Esa clase ya comenzó. Por favor elige una fecha posterior."));
        }
        return new Pick(slot, date, startsAt);
    }

    /** Creates (if needed) and locks the pick's session, and checks the student can take a spot in it. */
    private Spot lockSpot(Pick pick, Student student) {
        ClassSchedule slot = pick.slot();
        sessions.insertIfAbsent(slot.getId(), pick.danceClass().getId(),
                slot.getInstructor() == null ? null : slot.getInstructor().getId(),
                pick.startsAt(), pick.startsAt().plus(Duration.ofMinutes(slot.effectiveDurationMin())), slot.effectiveCapacity());
        ClassSession session = sessions.lockByScheduleAndStart(slot.getId(), pick.startsAt()).orElseThrow();
        if (session.getStatus() != SessionStatus.SCHEDULED) {
            throw refuse(HttpStatus.CONFLICT, pick.date(), Lang.t(
                    "This class was cancelled on that date. Please pick another one.",
                    "Esta clase se canceló en esa fecha. Por favor elige otra."));
        }

        Booking booking = bookings.findBySessionIdAndStudentId(session.getId(), student.getId()).orElse(null);
        String name = Lang.name(pick.danceClass());
        if (booking != null && TAKES_A_SPOT.contains(booking.getStatus())) {
            throw refuse(HttpStatus.CONFLICT, pick.date(), Lang.t(
                    "You're already registered for " + name + " on that date.",
                    "Ya estás inscrito en " + name + " en esa fecha."));
        }
        long taken = bookings.countBySessionIdAndStatusIn(session.getId(), TAKES_A_SPOT);
        if (taken >= session.getCapacity()) {
            throw refuse(HttpStatus.CONFLICT, pick.date(), Lang.t(
                    "Sorry, " + name + " is full on that date. Please pick another one.",
                    "Lo sentimos, " + name + " está llena en esa fecha. Por favor elige otra."));
        }
        return new Spot(pick, session, booking);
    }

    // ------------------------------------------------------------------ Rescheduling

    /** A class can be moved to a date up to this many days after the student registered for it. */
    static final int RESCHEDULE_DAYS = 30;
    /** ...and only until this long before it starts. */
    static final Duration RESCHEDULE_NOTICE = Duration.ofHours(1);

    /**
     * "Reschedule Classes": the student registered with this email, or with this first and last name, and
     * their upcoming classes. 404 when no one matches; 409 when several students share the name.
     */
    @Transactional(readOnly = true)
    public StudentClasses findClasses(String query) {
        return classesOf(findStudent(query));
    }

    /**
     * Moves one of the student's upcoming classes to another date and time of the same class, keeping its
     * price, payment and bundle. Refused less than 1 hour before the class starts, after the 30 days from
     * registering, to a date after those 30 days, or to a date that is full, closed or not offered.
     */
    public Moved reschedule(RescheduleRequest request) {
        Student student = findStudent(request.query());
        Booking booking = bookings.findById(request.bookingId())
                .filter(b -> b.getStudent().getId().equals(student.getId()))
                .filter(b -> b.getStatus() == BookingStatus.BOOKED)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, Lang.t(
                        "We couldn't find that class in your registrations.",
                        "No encontramos esa clase en tus inscripciones.")));
        String cannotChange = cannotChange(booking);
        if (cannotChange != null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, cannotChange);
        }
        LocalDate lastDate = lastDateOf(booking);
        if (request.date().isAfter(lastDate)) {
            throw refuse(HttpStatus.BAD_REQUEST, request.date(), Lang.t(
                    "You can only move this class to a date up to " + lastDate.format(SHORT_DATE)
                            + ", 30 days after you registered.",
                    "Solo puedes mover esta clase hasta el " + Lang.shortDate(lastDate)
                            + ", 30 días después de inscribirte."));
        }

        ClassSession from = booking.getSession();
        Pick pick = resolve(from.getDanceClass(), new ClassPick(request.scheduleId(), request.date()));
        if (pick.startsAt().equals(from.getStartsAt())) {
            throw refuse(HttpStatus.BAD_REQUEST, request.date(), Lang.t(
                    "That's already the date and time of your class.",
                    "Esa ya es la fecha y hora de tu clase."));
        }
        Spot spot = lockSpot(pick, student);
        if (spot.previous() != null) {
            // An old, cancelled booking of that date: replaced by the one being moved there
            bookings.delete(spot.previous());
            bookings.flush();
        }
        ZonedDateTime oldStart = from.getStartsAt().atZone(STUDIO_ZONE);
        booking.moveTo(spot.session());
        bookings.flush();

        String className = from.getDanceClass().getName();
        String fromTime = oldStart.format(TIME);
        String toTime = pick.slot().getStartTime().format(TIME);
        log.info("RESCHEDULED booking #{}: student #{} <{}> moved {} from {} {} to {} {}", booking.getId(),
                student.getId(), Masked.email(student.getEmail()), className, oldStart.toLocalDate(), fromTime,
                pick.date(), toTime);
        return new Moved(new RescheduleResult(className, oldStart.toLocalDate(), fromTime, pick.date(), toTime,
                classesOf(student)), student.getFullName(), student.getEmail());
    }

    /** A class was moved: the reply for the website, and who to email (kept on the server). */
    public record Moved(RescheduleResult result, String fullName, String email) {
    }

    private StudentClasses classesOf(Student student) {
        Instant now = clock.instant();
        List<ScheduledClass> upcoming = bookings.findByStudentIdOrderByBookedAtDesc(student.getId()).stream()
                .filter(b -> b.getStatus() == BookingStatus.BOOKED && b.getSession().getStartsAt().isAfter(now))
                .sorted(Comparator.comparing(b -> b.getSession().getStartsAt()))
                .map(this::scheduled)
                .toList();
        return new StudentClasses(student.getFirstName(), upcoming);
    }

    private ScheduledClass scheduled(Booking b) {
        ClassSession session = b.getSession();
        ZonedDateTime start = session.getStartsAt().atZone(STUDIO_ZONE);
        DanceClassEntity c = session.getDanceClass();
        long scheduleId = session.getSchedule() == null ? 0 : session.getSchedule().getId();
        return new ScheduledClass(b.getId(), c.getSlug(), Lang.name(c), scheduleId, start.toLocalDate(),
                start.format(TIME), session.getStartsAt(), lastDateOf(b), cannotChange(b));
    }

    /** The latest date a booking can be moved to: 30 days after the student registered for it. */
    private static LocalDate lastDateOf(Booking b) {
        return b.getBookedAt().atZone(STUDIO_ZONE).toLocalDate().plusDays(RESCHEDULE_DAYS);
    }

    /** Why this booking can't be moved now; null = it can. */
    private String cannotChange(Booking b) {
        Instant startsAt = b.getSession().getStartsAt();
        if (!clock.instant().isBefore(startsAt.minus(RESCHEDULE_NOTICE))) {
            return Lang.t("This class starts in less than 1 hour, so it can no longer be changed. Classes can be "
                            + "changed up to 1 hour before they start.",
                    "Esta clase empieza en menos de 1 hora, así que ya no se puede cambiar. Las clases se pueden "
                            + "cambiar hasta 1 hora antes de que empiecen.");
        }
        LocalDate lastDate = lastDateOf(b);
        if (today().isAfter(lastDate)) {
            return Lang.t("Classes can be changed within 30 days of registering. Your 30 days for this class ended on "
                            + lastDate.format(SHORT_DATE) + ".",
                    "Las clases se pueden cambiar dentro de los 30 días después de inscribirte. Tus 30 días para "
                            + "esta clase terminaron el " + Lang.shortDate(lastDate) + ".");
        }
        return null;
    }

    /**
     * The student with this email (when it has an "@"), or with exactly this first and last name, ignoring
     * case and extra spaces.
     */
    private Student findStudent(String query) {
        String wanted = query == null ? "" : query.trim().replaceAll("\\s+", " ");
        if (wanted.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, Lang.t(
                    "Enter your email address or your name.", "Escribe tu correo electrónico o tu nombre."));
        }
        ResponseStatusException notFound = new ResponseStatusException(HttpStatus.NOT_FOUND, Lang.t(
                "We couldn't find a registration for \"" + wanted + "\". Please check it, or try the email "
                        + "address you registered with.",
                "No encontramos una inscripción para \"" + wanted + "\". Por favor revísalo, o intenta con el "
                        + "correo electrónico con el que te inscribiste."));
        if (wanted.contains("@")) {
            return students.findByEmailIgnoreCase(wanted).filter(s -> !s.isErased()).orElseThrow(() -> notFound);
        }
        // Erased students (privacy requests) are named "Erased student #12": never found here
        List<Student> named = students.findByFullName(wanted).stream().filter(s -> !s.isErased()).toList();
        if (named.isEmpty()) {
            throw notFound;
        }
        if (named.size() > 1) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, Lang.t(
                    "More than one student has that name. Please enter the email address you registered with.",
                    "Hay más de un estudiante con ese nombre. Por favor escribe el correo electrónico con el que "
                            + "te inscribiste."));
        }
        return named.getFirst();
    }

    /**
     * The first class of each class is free. It counts as used once the student has any booking of
     * this class that isn't cancelled (booked, attended, no-show or waitlisted).
     */
    private boolean freeClassUsed(Student student, DanceClassEntity danceClass) {
        return bookings.existsByStudentIdAndSessionDanceClassIdAndStatusNot(
                student.getId(), danceClass.getId(), BookingStatus.CANCELLED);
    }

    /** 409 with code FREE_CLASS_USED, so the website can ask the student to confirm paid classes. */
    private static ResponseStatusException freeClassUsedError(List<DanceClassEntity> used) {
        String names = names(used.stream().map(Lang::name).toList());
        ResponseStatusException error = new ResponseStatusException(HttpStatus.CONFLICT, Lang.t(
                "This email has already been registered for " + names
                        + ", so the free first class benefit for " + names + " can no longer be used.",
                "Este correo electrónico ya se inscribió en " + names
                        + ", así que el beneficio de la primera clase gratis de " + names + " ya no se puede usar."));
        error.getBody().setProperty("code", FREE_CLASS_USED);
        return error;
    }

    /** ["Bachata"] -> "Bachata"; ["Bachata", "Ballet", "Barre"] -> "Bachata, Ballet and Barre" */
    static String names(List<String> names) {
        if (names.size() <= 1) {
            return String.join("", names);
        }
        return String.join(", ", names.subList(0, names.size() - 1)) + Lang.t(" and ", " y ") + names.getLast();
    }

    /** "Tue, Dec 8: " + message ("mar, 8 dic: " in Spanish) */
    private static ResponseStatusException refuse(HttpStatus status, LocalDate date, String message) {
        return new ResponseStatusException(status, Lang.shortDate(date) + ": " + message);
    }

    /**
     * For the class cards: each weekly time's next date (from now, within 8 weeks) with its spots
     * left and capacity, keyed by class_schedule id. Not limited to open months; cancelled dates are
     * skipped. A time with no date in that window is missing from the map.
     */
    @Transactional(readOnly = true)
    public Map<Long, ClassDate> nextDatePerSlot(DanceClassEntity danceClass) {
        LocalDate today = today();
        Map<Long, ClassDate> next = new LinkedHashMap<>();
        for (ClassDate date : datesBetween(danceClass, today, today.plusWeeks(8))) {
            next.putIfAbsent(date.scheduleId(), date);   // dates are soonest first
        }
        return next;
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
                int capacity;
                if (session == null) {
                    capacity = slot.effectiveCapacity();
                    spotsLeft = capacity;
                } else if (session.getStatus() != SessionStatus.SCHEDULED) {
                    continue;
                } else {
                    long taken = bookings.countBySessionIdAndStatusIn(session.getId(), TAKES_A_SPOT);
                    capacity = session.getCapacity();
                    spotsLeft = (int) Math.max(0, capacity - taken);
                }
                dates.add(new ClassDate(slot.getId(), day, slot.getStartTime().format(TIME), startsAt, spotsLeft,
                        capacity, danceClass.getSlug(), Lang.name(danceClass)));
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
        // GDPR: the latest "I have read the privacy policy", with the version they read
        student.acceptPrivacyPolicy(clock.instant(), PrivacyPolicy.VERSION);
        return student;
    }

    private DanceClassEntity findClass(String slug) {
        return classes.findBySlugAndActiveTrue(slug)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, Lang.t(
                        "That class is no longer offered. Please refresh the page.",
                        "Esa clase ya no se ofrece. Por favor actualiza la página.")));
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
