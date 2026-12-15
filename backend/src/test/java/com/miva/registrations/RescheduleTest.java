package com.miva.registrations;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.miva.TestClock;
import com.miva.domain.Booking;
import com.miva.domain.BookingRepository;
import com.miva.domain.PaymentMethod;
import com.miva.domain.RegistrationMonth;
import com.miva.domain.RegistrationMonthRepository;

/**
 * "Reschedule Classes". "Now" is pinned to Monday 2027-03-01 9:00 AM studio time, so Ana registers on
 * March 1 and can move her classes to dates up to March 31.
 */
@SpringBootTest
@Import(TestClock.class)
@Transactional
class RescheduleTest {

    @Autowired private RegistrationController controller;
    @Autowired private RescheduleController reschedule;
    @Autowired private Registrations registrations;
    @Autowired private BookingRepository bookings;
    @Autowired private RegistrationMonthRepository openMonths;

    private List<ClassDate> bachata;

    @BeforeEach
    void openMarchAndApril() {
        openMonths.save(new RegistrationMonth(YearMonth.of(2027, 3), null));
        openMonths.save(new RegistrationMonth(YearMonth.of(2027, 4), null));
        bachata = Stream.of("2027-03", "2027-04")
                .flatMap(m -> controller.dates("bachata", m).dates().stream()).toList();
    }

    private void anaRegisters(ClassDate... dates) {
        controller.register("bachata", new Registration(
                Stream.of(dates).map(d -> new ClassPick(d.scheduleId(), d.date())).toList(),
                "Ana", "Lopez", "ana.move@example.com", null, false, PaymentMethod.IN_PERSON, true));
    }

    @Test
    void findsTheStudentByEmailOrNameWithTheirUpcomingClasses() {
        anaRegisters(bachata.get(0), bachata.get(1));

        StudentClasses byEmail = reschedule.lookup(new RescheduleLookup("  ANA.move@example.com "));
        StudentClasses byName = reschedule.lookup(new RescheduleLookup("ana   lopez"));

        assertThat(byEmail.firstName()).isEqualTo("Ana");
        assertThat(byEmail.classes()).extracting(ScheduledClass::date)
                .containsExactly(bachata.get(0).date(), bachata.get(1).date());
        assertThat(byEmail.classes()).allSatisfy(c -> {
            assertThat(c.lastDate()).isEqualTo(LocalDate.of(2027, 3, 31));   // registered March 1
            assertThat(c.cannotChange()).isNull();
        });
        assertThat(byName).isEqualTo(byEmail);
    }

    @Test
    void unknownEmailOrNameIsNotFound() {
        assertThatThrownBy(() -> reschedule.lookup(new RescheduleLookup("nobody@example.com")))
                .isInstanceOfSatisfying(ResponseStatusException.class, e -> {
                    assertThat(e.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
                    assertThat(e.getReason()).startsWith("We couldn't find a registration for \"nobody@example.com\"");
                });
        assertThatThrownBy(() -> reschedule.lookup(new RescheduleLookup("Nobody Here")))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));
    }

    @Test
    void twoStudentsWithTheSameNameMustUseTheirEmail() {
        anaRegisters(bachata.get(0));
        controller.register("bachata", new Registration(List.of(new ClassPick(bachata.get(1).scheduleId(),
                bachata.get(1).date())), "Ana", "Lopez", "other.ana@example.com", null, false, PaymentMethod.IN_PERSON, true));

        assertThatThrownBy(() -> reschedule.lookup(new RescheduleLookup("Ana Lopez")))
                .isInstanceOfSatisfying(ResponseStatusException.class, e -> {
                    assertThat(e.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(e.getReason()).contains("enter the email address");
                });
    }

    @Test
    void movesAClassToAnotherDateKeepingItsPrice() {
        anaRegisters(bachata.get(0));
        ScheduledClass booked = reschedule.lookup(new RescheduleLookup("ana.move@example.com")).classes().getFirst();
        Booking before = bookings.findById(booked.bookingId()).orElseThrow();
        ClassDate later = bachata.get(2);

        RescheduleResult result = reschedule.reschedule(new RescheduleRequest("ana.move@example.com",
                booked.bookingId(), later.scheduleId(), later.date()));

        assertThat(result.fromDate()).isEqualTo(bachata.get(0).date());
        assertThat(result.toDate()).isEqualTo(later.date());
        assertThat(result.student().classes()).extracting(ScheduledClass::date).containsExactly(later.date());
        Booking moved = bookings.findById(booked.bookingId()).orElseThrow();
        assertThat(moved.getSession().getStartsAt()).isEqualTo(later.startsAt());
        assertThat(moved.getPrice()).isEqualByComparingTo(before.getPrice());
        // The old date has its spot back
        assertThat(controller.dates("bachata", "2027-03").dates()).filteredOn(d -> d.startsAt().equals(bachata.get(0).startsAt()))
                .singleElement().extracting(ClassDate::spotsLeft).isEqualTo(bachata.get(0).capacity());
    }

    @Test
    void cannotMoveToADateMoreThan30DaysAfterRegistering() {
        anaRegisters(bachata.get(0));
        ScheduledClass booked = reschedule.lookup(new RescheduleLookup("ana.move@example.com")).classes().getFirst();
        ClassDate april = bachata.stream().filter(d -> d.date().isAfter(LocalDate.of(2027, 3, 31))).findFirst().orElseThrow();

        assertThatThrownBy(() -> reschedule.reschedule(new RescheduleRequest("ana.move@example.com",
                booked.bookingId(), april.scheduleId(), april.date())))
                .isInstanceOfSatisfying(ResponseStatusException.class, e -> {
                    assertThat(e.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(e.getReason()).contains("up to Wed, Mar 31, 30 days after you registered");
                });
    }

    @Test
    void cannotChangeAClassLessThanOneHourBeforeItStarts() {
        anaRegisters(bachata.get(0));
        ScheduledClass booked = reschedule.lookup(new RescheduleLookup("ana.move@example.com")).classes().getFirst();
        Registrations late = registrationsAt(Clock.fixed(booked.startsAt().minus(Duration.ofMinutes(59)),
                TestClock.CLOCK.getZone()));

        ScheduledClass seenLate = late.findClasses("ana.move@example.com").classes().getFirst();
        assertThat(seenLate.cannotChange()).contains("less than 1 hour");
        assertThatThrownBy(() -> late.reschedule(new RescheduleRequest("ana.move@example.com", booked.bookingId(),
                bachata.get(2).scheduleId(), bachata.get(2).date())))
                .isInstanceOfSatisfying(ResponseStatusException.class, e -> {
                    assertThat(e.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(e.getReason()).contains("less than 1 hour");
                });

        // 61 minutes before is still fine
        Registrations inTime = registrationsAt(Clock.fixed(booked.startsAt().minus(Duration.ofMinutes(61)),
                TestClock.CLOCK.getZone()));
        assertThat(inTime.findClasses("ana.move@example.com").classes().getFirst().cannotChange()).isNull();
    }

    @Test
    void anotherStudentsClassCannotBeMoved() {
        anaRegisters(bachata.get(0));
        ScheduledClass anas = reschedule.lookup(new RescheduleLookup("ana.move@example.com")).classes().getFirst();
        controller.register("bachata", new Registration(List.of(new ClassPick(bachata.get(1).scheduleId(),
                bachata.get(1).date())), "Ben", "Ruiz", "ben.move@example.com", null, false, PaymentMethod.IN_PERSON, true));

        assertThatThrownBy(() -> reschedule.reschedule(new RescheduleRequest("ben.move@example.com",
                anas.bookingId(), bachata.get(2).scheduleId(), bachata.get(2).date())))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));
    }

    /** The same service, with "now" at another time. */
    private Registrations registrationsAt(Clock clock) {
        return new Registrations(classes, schedules, sessions, students, bookings, openMonths,
                new org.springframework.beans.factory.support.StaticListableBeanFactory(
                        java.util.Map.of("clock", clock)).getBeanProvider(Clock.class));
    }

    @Autowired private com.miva.domain.DanceClassRepository classes;
    @Autowired private com.miva.domain.ClassScheduleRepository schedules;
    @Autowired private com.miva.domain.ClassSessionRepository sessions;
    @Autowired private com.miva.domain.StudentRepository students;
}
