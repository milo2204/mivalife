package com.miva.privacy;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Locale;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.miva.admin.UserAdmin;
import com.miva.domain.AppUser;
import com.miva.domain.AppUserRepository;
import com.miva.domain.Booking;
import com.miva.domain.BookingRepository;
import com.miva.domain.BookingStatus;
import com.miva.domain.InquiryEntity;
import com.miva.domain.InquiryRepository;
import com.miva.domain.Student;
import com.miva.domain.StudentRepository;

/**
 * GDPR requests, answered from the admin page's Privacy page by someone with privacy.manage:
 *   - lookup: everything stored about a person, found by their email (right of access; the page
 *     downloads it as a JSON file to send them);
 *   - erase: forget them (right to erasure). Their contact-form messages and sign-in account are
 *     deleted. Their student record keeps only an id: the bookings stay with their amounts and payment
 *     status, because the studio must keep its accounts, but no longer say whose they were. Classes
 *     still to come are cancelled, freeing the spots. Nothing is emailed.
 * Staff details in instructor records are not part of this: they're about employment, not students.
 */
@Service
@Transactional
public class PrivacyRequests {

    private static final Logger log = LoggerFactory.getLogger(PrivacyRequests.class);

    private final StudentRepository students;
    private final BookingRepository bookings;
    private final InquiryRepository inquiries;
    private final AppUserRepository users;
    private final UserAdmin userAdmin;
    private final Clock clock;

    public PrivacyRequests(StudentRepository students, BookingRepository bookings, InquiryRepository inquiries,
                           AppUserRepository users, UserAdmin userAdmin, ObjectProvider<Clock> clock) {
        this.students = students;
        this.bookings = bookings;
        this.inquiries = inquiries;
        this.users = users;
        this.userAdmin = userAdmin;
        this.clock = clock.getIfAvailable(Clock::systemUTC);
    }

    /** What is stored about the person with this email. 404 when nothing is. */
    @Transactional(readOnly = true)
    public PersonData lookup(String email) {
        Found found = find(email);
        Student s = found.student();
        return new PersonData(found.email(), clock.instant(),
                s == null ? null : new PersonData.StudentData(s.getId(), s.getFirstName(), s.getLastName(), s.getEmail(),
                        s.getPhone(), s.getDateOfBirth(), s.getEmergencyContactName(), s.getEmergencyContactPhone(),
                        s.getWaiverSignedAt(), s.isMarketingOptIn(), s.getNotes(), s.getCreatedAt(),
                        s.getPrivacyAcceptedAt(), s.getPrivacyVersion()),
                found.bookings().stream().map(b -> new PersonData.BookingData(b.getId(),
                        b.getSession().getDanceClass().getName(), b.getSession().getStartsAt(), b.getStatus().name(),
                        b.getBookedAt(), b.getCancelledAt(), b.getPrice(),
                        b.getPaymentMethod() == null ? null : b.getPaymentMethod().name(),
                        b.getPaymentStatus() == null ? null : b.getPaymentStatus().name())).toList(),
                found.messages().stream().map(i -> new PersonData.MessageData(i.getId(), i.getCreatedAt(), i.getName(),
                        i.getEmail(), i.getPhone(), i.getInterestedIn(), i.getMessage(), i.getStatus().name(),
                        i.getPrivacyAcceptedAt(), i.getPrivacyVersion())).toList(),
                found.account() == null ? null : account(found.account()));
    }

    /** Forgets the person with this email (see the class comment). 404 when nothing is stored. */
    public Erased erase(String email, long actorId, String actorEmail) {
        Found found = find(email);
        AppUser account = found.account();
        if (account != null && account.getId() == actorId) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "That's your own account. Ask another admin to erase it.");
        }

        inquiries.deleteAll(found.messages());
        if (account != null) {
            // Same checks as the Users page's Delete (e.g. at least one user must still manage users)
            userAdmin.deleteUser(account.getId(), actorId, actorEmail);
        }

        Student student = found.student();
        int cancelled = 0;
        if (student != null) {
            Instant now = clock.instant();
            for (Booking b : found.bookings()) {
                boolean upcoming = b.getSession().getStartsAt().isAfter(now);
                if (upcoming && (b.getStatus() == BookingStatus.BOOKED || b.getStatus() == BookingStatus.WAITLISTED)) {
                    b.cancel();
                    cancelled++;
                }
            }
            student.erase(now);
        }
        Erased result = new Erased(student != null, found.bookings().size(), cancelled, found.messages().size(),
                account != null);
        log.info("PRIVACY <{}> erased a person: student {}, {} booking(s) kept without personal data "
                        + "({} upcoming cancelled), {} message(s) deleted, account deleted: {}", actorEmail,
                student == null ? "none" : "#" + student.getId(), result.bookingsKept(), cancelled,
                result.messagesDeleted(), result.accountDeleted());
        return result;
    }

    private record Found(String email, Student student, List<Booking> bookings, List<InquiryEntity> messages,
                         AppUser account) {
    }

    private Found find(String rawEmail) {
        String email = rawEmail == null ? "" : rawEmail.strip().toLowerCase(Locale.ROOT);
        if (email.isEmpty() || !email.contains("@")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Enter the person's email address.");
        }
        AppUser account = users.findByEmailIgnoreCase(email).orElse(null);
        // An account of type Student may be linked to a student record with another email
        Student student = students.findByEmailIgnoreCase(email)
                .or(() -> account == null ? java.util.Optional.empty() : java.util.Optional.ofNullable(account.getStudent()))
                .filter(s -> !s.isErased())
                .orElse(null);
        List<Booking> booked = student == null ? List.of() : bookings.findByStudentIdOrderByBookedAtDesc(student.getId());
        List<InquiryEntity> messages = inquiries.findOfPerson(email, student == null ? null : student.getId());
        if (student == null && account == null && messages.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Nothing is stored for " + rawEmail.strip() + ".");
        }
        return new Found(email, student, booked, messages, account);
    }

    private static PersonData.AccountData account(AppUser u) {
        return new PersonData.AccountData(u.getId(), u.getEmail(), u.getFirstName(), u.getLastName(), u.getType().name(),
                u.getRole().getName(), u.isEnabled(), u.getCreatedAt(), u.getLastLoginAt());
    }
}
