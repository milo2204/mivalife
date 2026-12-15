package com.miva.admin;

import static com.miva.classes.ClassCatalog.STUDIO_ZONE;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.miva.privacy.Masked;
import com.miva.domain.AppUser;
import com.miva.domain.AppUserRepository;
import com.miva.domain.Booking;
import com.miva.domain.BookingRepository;
import com.miva.domain.BookingStatus;
import com.miva.domain.ClassSession;
import com.miva.domain.DanceClassEntity;
import com.miva.domain.PaymentMethod;
import com.miva.domain.PaymentStatus;
import com.miva.domain.Student;
import com.miva.domain.StudentRepository;

/** The admin page's "Registered students": everyone who booked a class, with their dates and how they pay. */
@Service
@Transactional(readOnly = true)
public class StudentRegistrations {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("h:mm a", Locale.US);

    private static final Logger log = LoggerFactory.getLogger(StudentRegistrations.class);

    private final BookingRepository bookings;
    private final AppUserRepository users;
    private final StudentRepository students;

    public StudentRegistrations(BookingRepository bookings, AppUserRepository users, StudentRepository students) {
        this.bookings = bookings;
        this.users = users;
        this.students = students;
    }

    /**
     * What marking a payment changed: the student's updated row, and who to email about which dates.
     *
     * @param student the student's row with the new payment status
     * @param name    who to email
     * @param email   their address
     * @param dates   the dates that were marked, soonest first
     */
    public record PaymentCheck(RegisteredStudent student, String name, String email,
                               List<PaymentCheckMailer.CheckedDate> dates) {
    }

    /**
     * Marks the payment of some of a student's bookings: Paid (VERIFIED), Not paid (NOT_VERIFIED), or back to
     * not checked (PENDING). Only bookings with something to pay, that aren't cancelled, can be marked.
     */
    @Transactional
    public PaymentCheck markPayment(long studentId, List<Long> bookingIds, PaymentStatus status, String adminEmail) {
        List<Booking> marked = bookings.findAllById(bookingIds);
        if (marked.size() != new HashSet<>(bookingIds).size()
                || marked.stream().anyMatch(b -> !b.getStudent().getId().equals(studentId))) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Those bookings are not this student's.");
        }
        if (marked.stream().anyMatch(b -> b.getStatus() == BookingStatus.CANCELLED || !b.hasSomethingToPay())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Only bookings with something to pay, that aren't cancelled, can be marked paid or not paid.");
        }
        List<Booking> theirs = bookings.findByStudentIdOrderByBookedAtDesc(studentId).stream()
                .sorted(Comparator.comparing(Booking::getBookedAt).reversed()
                        .thenComparing(b -> b.getSession().getStartsAt()))
                .toList();
        marked = withTheirBundles(marked, theirs);

        AppUser admin = users.findByEmailIgnoreCase(adminEmail).orElse(null);
        marked.forEach(b -> b.markPayment(status, admin));

        Student s = marked.getFirst().getStudent();
        log.info("ADMIN <{}> marked {} booking(s) of student {} as {}", adminEmail, marked.size(), s.getId(), status);

        List<PaymentCheckMailer.CheckedDate> dates = marked.stream()
                .sorted(Comparator.comparing(b -> b.getSession().getStartsAt()))
                .map(StudentRegistrations::toBooking)
                .map(b -> new PaymentCheckMailer.CheckedDate(b.className(), b.date(), b.time(), b.price()))
                .toList();
        return new PaymentCheck(toStudent(theirs), s.getFirstName(), s.getEmail(), dates);
    }

    /**
     * The bookings to mark, plus the rest of any 4-class bundle they're in (recorded, or worked out for older
     * bookings): a bundle is paid as one, so marking one of its classes marks all of them, with one email.
     * Cancelled classes of the bundle are left out.
     */
    private static List<Booking> withTheirBundles(List<Booking> marked, List<Booking> theirs) {
        Map<Long, UUID> older = olderBundles(theirs);
        Function<Booking, UUID> bundleOf =
                b -> b.getBundleId() != null ? b.getBundleId() : older.get(b.getId());
        Set<UUID> bundles = marked.stream().map(bundleOf).filter(Objects::nonNull).collect(Collectors.toSet());
        Set<Long> ids = marked.stream().map(Booking::getId).collect(Collectors.toSet());
        List<Booking> all = new ArrayList<>(marked);
        theirs.stream()
                .filter(b -> !ids.contains(b.getId()) && bundles.contains(bundleOf.apply(b)))
                .filter(b -> b.getStatus() != BookingStatus.CANCELLED && b.hasSomethingToPay())
                .forEach(all::add);
        return all;
    }

    /**
     * Deletes some of a student's bookings: one class, or a 4-class bundle. A bundle goes as one, so deleting
     * any of its classes deletes all of them (cancelled ones too). No email is sent.
     *
     * @return how many bookings were deleted, and the student's updated row (null when they have no bookings
     *         left: they drop off the list; the student record stays)
     */
    @Transactional
    public BookingsDeleted deleteBookings(long studentId, List<Long> bookingIds, String adminEmail) {
        List<Booking> chosen = bookings.findAllById(bookingIds);
        if (chosen.size() != new HashSet<>(bookingIds).size()
                || chosen.stream().anyMatch(b -> !b.getStudent().getId().equals(studentId))) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Those bookings are not this student's.");
        }
        List<Booking> theirs = bookings.findByStudentIdOrderByBookedAtDesc(studentId);
        Map<Long, UUID> older = olderBundles(theirs);
        Function<Booking, UUID> bundleOf = b -> b.getBundleId() != null ? b.getBundleId() : older.get(b.getId());
        Set<UUID> bundles = chosen.stream().map(bundleOf).filter(Objects::nonNull).collect(Collectors.toSet());
        Set<Long> ids = new HashSet<>(bookingIds);
        List<Booking> deleted = theirs.stream()
                .filter(b -> ids.contains(b.getId()) || bundles.contains(bundleOf.apply(b)))
                .toList();

        bookings.deleteAll(deleted);
        bookings.flush();
        log.info("ADMIN <{}> deleted {} booking(s) of student {}: {}", adminEmail, deleted.size(), studentId,
                deleted.stream().map(b -> b.getSession().getDanceClass().getName() + " "
                        + b.getSession().getStartsAt().atZone(STUDIO_ZONE).toLocalDate()).toList());

        List<Booking> left = theirs.stream().filter(b -> !deleted.contains(b))
                .sorted(Comparator.comparing(Booking::getBookedAt).reversed()
                        .thenComparing(b -> b.getSession().getStartsAt()))
                .toList();
        return new BookingsDeleted(deleted.size(), left.isEmpty() ? null : toStudent(left));
    }

    /**
     * Deletes a student with every registration of theirs: all their bookings and the student record (name,
     * email, phone). Contact-form messages and a sign-in account linked to them stay, unlinked. No email is sent.
     *
     * @return how many bookings were deleted (student is always null)
     */
    @Transactional
    public BookingsDeleted deleteStudent(long studentId, String adminEmail) {
        Student s = students.findById(studentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "That student doesn't exist."));
        String email = s.getEmail();
        int deleted = bookings.deleteAllOfStudent(studentId);
        students.unlinkInquiries(studentId);
        students.unlinkUser(studentId);
        students.deleteRow(studentId);
        log.info("ADMIN <{}> deleted student {} <{}> and {} booking(s)", adminEmail, studentId, Masked.email(email), deleted);
        return new BookingsDeleted(deleted, null);
    }

    /** Every student with at least one booking, most recently registered first. */
    public List<RegisteredStudent> list() {
        // Bookings come most recent first, so students do too
        Map<Long, List<Booking>> byStudent = new LinkedHashMap<>();
        for (Booking booking : bookings.findAllWithStudentAndClass()) {
            byStudent.computeIfAbsent(booking.getStudent().getId(), id -> new ArrayList<>()).add(booking);
        }
        return byStudent.values().stream().map(StudentRegistrations::toStudent).toList();
    }

    private static RegisteredStudent toStudent(List<Booking> theirs) {
        Student s = theirs.getFirst().getStudent();
        List<Booking> holding = theirs.stream().filter(b -> b.getStatus() != BookingStatus.CANCELLED).toList();
        BigDecimal total = holding.stream().anyMatch(b -> b.getPrice() == null) ? null
                : holding.stream().map(Booking::getPrice).reduce(BigDecimal.ZERO, BigDecimal::add);
        List<PaymentMethod> methods = theirs.stream().map(Booking::getPaymentMethod).filter(Objects::nonNull)
                .distinct().sorted().toList();
        Map<Long, UUID> olderBundles = olderBundles(theirs);
        return new RegisteredStudent(s.getId(), s.getFullName(), s.getEmail(), s.getPhone(), methods, holding.size(),
                total, theirs.getFirst().getBookedAt(), theirs.stream()
                        .map(b -> toBooking(b, b.getBundleId() != null ? b.getBundleId() : olderBundles.get(b.getId())))
                        .toList());
    }

    /** Bookings made in one registration are saved within this time of each other. */
    private static final Duration ONE_REGISTRATION = Duration.ofMinutes(1);

    /**
     * Bundles of bookings made before booking.bundle_id existed (migration V10), worked out from what was saved:
     * the dates of one class from one registration (booked within a minute of each other) that were priced at the
     * class's 4-class rate, in date order, in full groups of 4. Booking id → an id for its bundle.
     */
    private static Map<Long, UUID> olderBundles(List<Booking> theirs) {
        Map<String, List<Booking>> candidates = new LinkedHashMap<>();
        List<Booking> sorted = theirs.stream()
                .filter(b -> b.getBundleId() == null && atFourClassRate(b))
                .sorted(Comparator.comparing(Booking::getBookedAt))
                .toList();
        Map<Long, Instant> registrationOf = new HashMap<>();   // class id → when its current registration started
        Map<Long, Instant> lastOf = new HashMap<>();
        for (Booking b : sorted) {
            Long classId = b.getSession().getDanceClass().getId();
            Instant last = lastOf.get(classId);
            if (last == null || Duration.between(last, b.getBookedAt()).compareTo(ONE_REGISTRATION) > 0) {
                registrationOf.put(classId, b.getBookedAt());
            }
            lastOf.put(classId, b.getBookedAt());
            candidates.computeIfAbsent(classId + "@" + registrationOf.get(classId), k -> new ArrayList<>()).add(b);
        }

        Map<Long, UUID> bundleOf = new HashMap<>();
        for (List<Booking> registration : candidates.values()) {
            List<Booking> byDate = registration.stream()
                    .sorted(Comparator.comparing(b -> b.getSession().getStartsAt())).toList();
            for (int start = 0; start + 4 <= byDate.size(); start += 4) {
                List<Booking> bundle = byDate.subList(start, start + 4);
                UUID id = UUID.nameUUIDFromBytes(("older-bundle-" + bundle.getFirst().getId()).getBytes());
                bundle.forEach(b -> bundleOf.put(b.getId(), id));
            }
        }
        return bundleOf;
    }

    /** Priced at its class's 4-class rate (and that rate is below the regular price). */
    private static boolean atFourClassRate(Booking b) {
        DanceClassEntity c = b.getSession().getDanceClass();
        BigDecimal four = c.getPrice4Classes();
        return b.getPrice() != null && four != null && b.getPrice().compareTo(four) == 0
                && (c.getPrice() == null || four.compareTo(c.getPrice()) < 0);
    }

    private static RegisteredStudent.Booking toBooking(Booking b) {
        return toBooking(b, b.getBundleId());
    }

    private static RegisteredStudent.Booking toBooking(Booking b, UUID bundleId) {
        ClassSession session = b.getSession();
        ZonedDateTime start = session.getStartsAt().atZone(STUDIO_ZONE);
        return new RegisteredStudent.Booking(b.getId(), session.getDanceClass().getName(), start.toLocalDate(),
                start.format(TIME), session.getStartsAt(), b.getPrice(), b.getPaymentMethod(), b.getStatus(),
                b.getBookedAt(), b.getPaymentStatus(), b.getStatus() != BookingStatus.CANCELLED && b.hasSomethingToPay(), bundleId);
    }
}
