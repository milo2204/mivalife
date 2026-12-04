package com.miva.registrations;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.miva.TestClock;
import com.miva.domain.BookingRepository;
import com.miva.domain.ClassScheduleRepository;
import com.miva.domain.RegistrationMonth;
import com.miva.domain.RegistrationMonthRepository;
import com.miva.domain.StudentRepository;

/**
 * Runs against the throwaway test PostgreSQL; each test is rolled back.
 * "Now" is pinned to Monday 2027-03-01 9:00 AM studio time, so results don't depend on the real date.
 */
@SpringBootTest
@Import(TestClock.class)
@Transactional
class RegistrationsTest {

    static final Clock CLOCK = TestClock.CLOCK;

    @Autowired private RegistrationController controller;
    @Autowired private ClassScheduleRepository schedules;
    @Autowired private StudentRepository students;
    @Autowired private BookingRepository bookings;
    @Autowired private RegistrationMonthRepository openMonths;

    /** An admin opened March 2027 (the pinned "now") for registration. */
    @BeforeEach
    void openMarch() {
        openMonths.save(new RegistrationMonth(YearMonth.of(2027, 3), null));
    }

    @Test
    void calendarOffersOnlyFutureDatesOnTheClassDays() {
        List<ClassDate> dates = allBookableDates("bachata");

        // Bachata runs Tuesdays and Fridays: March 2, 5, 9, 12, 16, 19, 23, 26, 30
        assertThat(dates).hasSize(9);
        assertThat(dates).allSatisfy(d -> {
            assertThat(d.date().getDayOfWeek()).isIn(DayOfWeek.TUESDAY, DayOfWeek.FRIDAY);
            assertThat(d.time()).isEqualTo("7:30 PM");
            assertThat(d.startsAt()).isAfter(CLOCK.instant());
            assertThat(d.spotsLeft()).isEqualTo(20);
        });
    }

    @Test
    void onlyOpenMonthsCanBeBooked() {
        ClassMonth thisMonth = controller.dates("bachata", null);
        assertThat(thisMonth.month()).isEqualTo("2027-03");
        assertThat(thisMonth.open()).isTrue();
        assertThat(thisMonth.lastMonth()).isEqualTo("2027-03");
        ClassMonth april = controller.dates("bachata", "2027-04");
        assertThat(april.open()).isFalse();
        assertThat(april.dates()).isEmpty();

        ClassDate march2 = allBookableDates("bachata").getFirst();
        ClassDate april2 = new ClassDate(march2.scheduleId(), LocalDate.of(2027, 4, 2), march2.time(), march2.startsAt(), 20);
        assertThatThrownBy(() -> controller.register("bachata", ana(march2, april2)))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("April 2027 isn't open yet");
        assertThat(allBookableDates("bachata").getFirst().spotsLeft()).isEqualTo(20);
    }

    @Test
    void openingAFutureMonthMakesItBookable() {
        openMonths.save(new RegistrationMonth(YearMonth.of(2027, 6), null));

        ClassMonth calendar = controller.dates("bachata", null);
        assertThat(calendar.lastMonth()).isEqualTo("2027-06");
        assertThat(controller.dates("bachata", "2027-05").open()).isFalse();
        ClassMonth june = controller.dates("bachata", "2027-06");
        assertThat(june.open()).isTrue();
        assertThat(june.dates()).hasSize(9); // Tuesdays and Fridays in June 2027

        RegistrationResponse response = controller.register("bachata", ana(june.dates().getFirst()));
        assertThat(response.dates().getFirst().date()).isEqualTo(LocalDate.of(2027, 6, 1));
    }

    @Test
    void withNoOpenMonthNothingIsOffered() {
        openMonths.deleteAll();

        ClassMonth calendar = controller.dates("bachata", null);

        assertThat(calendar.month()).isEqualTo("2027-03");
        assertThat(calendar.open()).isFalse();
        assertThat(calendar.dates()).isEmpty();
    }

    @Test
    void registeringBooksASpotAndRemembersTheStudent() {
        ClassDate first = allBookableDates("bachata").getFirst();

        RegistrationResponse response = controller.register("bachata", ana(first));

        assertThat(response.status()).isEqualTo("registered");
        assertThat(response.className()).isEqualTo("Bachata");
        assertThat(response.dates()).extracting(BookedDate::date).containsExactly(first.date());
        assertThat(students.findByEmailIgnoreCase("ANA.REG@example.com")).isPresent();
        ClassDate after = allBookableDates("bachata").getFirst();
        assertThat(after.spotsLeft()).isEqualTo(19);
    }

    @Test
    void sameStudentCannotRegisterTwiceForTheSameDate() {
        ClassDate first = allBookableDates("bachata").getFirst();
        controller.register("bachata", ana(first));

        assertThatThrownBy(() -> controller.register("bachata", ana(first)))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("already registered");
    }

    @Test
    void fullClassRefusesMoreStudents() {
        ClassDate first = allBookableDates("bachata").getFirst();
        schedules.findById(first.scheduleId()).orElseThrow().setCapacity(1);
        schedules.flush();
        controller.register("bachata", ana(first));

        assertThatThrownBy(() -> controller.register("bachata", ben(first)))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("full");
        assertThat(allBookableDates("bachata").getFirst().spotsLeft()).isZero();
    }

    @Test
    void dateTheClassDoesNotRunOnIsRefused() {
        ClassDate first = allBookableDates("bachata").getFirst();
        Registration wrongDay = new Registration(List.of(new ClassPick(first.scheduleId(), first.date().plusDays(1))),
                "Ana", "Lopez", "ana.reg@example.com", null, false);

        assertThatThrownBy(() -> controller.register("bachata", wrongDay))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("isn't offered");
    }

    @Test
    void registeringSeveralDatesBooksEachOne() {
        List<ClassDate> dates = allBookableDates("bachata");
        ClassDate first = dates.get(0);
        ClassDate second = dates.get(1);

        RegistrationResponse response = controller.register("bachata", ana(second, first));

        assertThat(response.dates()).extracting(BookedDate::date).containsExactly(first.date(), second.date());
        List<ClassDate> after = allBookableDates("bachata");
        assertThat(after.get(0).spotsLeft()).isEqualTo(19);
        assertThat(after.get(1).spotsLeft()).isEqualTo(19);
        assertThat(after.get(2).spotsLeft()).isEqualTo(20);
    }

    @Test
    void oneFullDateBooksNothing() {
        List<ClassDate> dates = allBookableDates("bachata");
        ClassDate first = dates.get(0);
        ClassDate second = dates.get(1);
        schedules.findById(first.scheduleId()).orElseThrow().setCapacity(1);
        schedules.findById(second.scheduleId()).orElseThrow().setCapacity(1);
        schedules.flush();
        controller.register("bachata", ben(second));

        assertThatThrownBy(() -> controller.register("bachata", ana(first, second)))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("full")
                .hasMessageContaining(String.valueOf(second.date().getDayOfMonth()));
        assertThat(allBookableDates("bachata").getFirst().spotsLeft()).isEqualTo(1);
    }

    @Test
    void samePickTwiceBooksOnce() {
        ClassDate first = allBookableDates("bachata").getFirst();

        RegistrationResponse response = controller.register("bachata", ana(first, first));

        assertThat(response.dates()).hasSize(1);
        assertThat(allBookableDates("bachata").getFirst().spotsLeft()).isEqualTo(19);
    }

    @Test
    void badMonthIsRefused() {
        assertThatThrownBy(() -> controller.dates("bachata", "December"))
                .isInstanceOf(ResponseStatusException.class);
    }

    @Test
    void returningStudentMustConfirmTheFreeClassIsUsed() {
        List<ClassDate> dates = allBookableDates("bachata");
        controller.register("bachata", ana(dates.get(0)));

        assertThatThrownBy(() -> controller.register("bachata", ana(dates.get(1))))
                .isInstanceOfSatisfying(ResponseStatusException.class, e -> {
                    assertThat(e.getStatusCode().value()).isEqualTo(409);
                    assertThat(e.getBody().getProperties()).containsEntry("code", Registrations.FREE_CLASS_USED);
                    assertThat(e.getReason()).contains("free first class", "Bachata");
                });
        assertThat(allBookableDates("bachata").get(1).spotsLeft()).isEqualTo(20);

        RegistrationResponse paid = controller.register("bachata", withPaidOk(ana(dates.get(1))));
        assertThat(paid.dates()).extracting(BookedDate::date).containsExactly(dates.get(1).date());
        assertThat(allBookableDates("bachata").get(1).spotsLeft()).isEqualTo(19);
    }

    @Test
    void emailMatchIgnoresCase() {
        List<ClassDate> dates = allBookableDates("bachata");
        controller.register("bachata", ana(dates.get(0)));
        Registration shouting = new Registration(picks(dates.get(1)), "Ana", "Lopez", "ANA.REG@EXAMPLE.COM", null, false);

        assertThatThrownBy(() -> controller.register("bachata", shouting))
                .hasMessageContaining("free first class");
    }

    @Test
    void freeClassIsPerClass() {
        controller.register("bachata", ana(allBookableDates("bachata").getFirst()));

        RegistrationResponse ballet = controller.register("ballet", ana(allBookableDates("ballet").getFirst()));

        assertThat(ballet.dates()).hasSize(1);
    }

    @Test
    void cancelledBookingKeepsTheFreeClass() {
        List<ClassDate> dates = allBookableDates("bachata");
        controller.register("bachata", ana(dates.get(0)));
        Long anaId = students.findByEmailIgnoreCase("ana.reg@example.com").orElseThrow().getId();
        bookings.findByStudentIdOrderByBookedAtDesc(anaId).forEach(b -> b.cancel());
        bookings.flush();

        RegistrationResponse response = controller.register("bachata", ana(dates.get(1)));

        assertThat(response.dates()).hasSize(1);
    }

    private static Registration ana(ClassDate... dates) {
        return new Registration(picks(dates), "Ana", "Lopez", "ana.reg@example.com", "407-555-0100", false);
    }

    private static Registration ben(ClassDate... dates) {
        return new Registration(picks(dates), "Ben", "Ruiz", "ben.reg@example.com", null, false);
    }

    private static Registration withPaidOk(Registration r) {
        return new Registration(r.picks(), r.firstName(), r.lastName(), r.email(), r.phone(), true);
    }

    private static List<ClassPick> picks(ClassDate... dates) {
        return Stream.of(dates).map(d -> new ClassPick(d.scheduleId(), d.date())).toList();
    }

    /** Every bookable date in the booking window, across months. */
    private List<ClassDate> allBookableDates(String classId) {
        ClassMonth thisMonth = controller.dates(classId, null);
        YearMonth last = YearMonth.parse(thisMonth.lastMonth());
        return Stream.iterate(YearMonth.parse(thisMonth.firstMonth()), m -> !m.isAfter(last), m -> m.plusMonths(1))
                .flatMap(m -> controller.dates(classId, m.toString()).dates().stream())
                .toList();
    }
}
