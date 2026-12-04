package com.miva.registrations;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.YearMonth;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.miva.domain.BookingRepository;
import com.miva.domain.ClassScheduleRepository;
import com.miva.domain.StudentRepository;

/** Runs against the throwaway test PostgreSQL; each test is rolled back. */
@SpringBootTest
@Transactional
class RegistrationsTest {

    @Autowired private RegistrationController controller;
    @Autowired private ClassScheduleRepository schedules;
    @Autowired private StudentRepository students;
    @Autowired private BookingRepository bookings;

    @Test
    void calendarOffersOnlyFutureDatesOnTheClassDays() {
        List<ClassDate> dates = allBookableDates("bachata");

        assertThat(dates).isNotEmpty();
        assertThat(dates).allSatisfy(d -> {
            assertThat(d.date().getDayOfWeek()).isIn(DayOfWeek.TUESDAY, DayOfWeek.FRIDAY);
            assertThat(d.time()).isEqualTo("7:30 PM");
            assertThat(d.startsAt()).isAfter(Instant.now());
            assertThat(d.spotsLeft()).isEqualTo(20);
        });
    }

    @Test
    void registeringBooksASpotAndRemembersTheStudent() {
        ClassDate first = allBookableDates("bachata").getFirst();

        RegistrationResponse response = controller.register("bachata", ana(first));

        assertThat(response.status()).isEqualTo("registered");
        assertThat(response.className()).isEqualTo("Bachata");
        assertThat(response.date()).isEqualTo(first.date());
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

        Registration ben = new Registration(first.scheduleId(), first.date(), "Ben", "Ruiz", "ben.reg@example.com", null);
        assertThatThrownBy(() -> controller.register("bachata", ben))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("full");
        assertThat(allBookableDates("bachata").getFirst().spotsLeft()).isZero();
    }

    @Test
    void dateTheClassDoesNotRunOnIsRefused() {
        ClassDate first = allBookableDates("bachata").getFirst();
        Registration wrongDay = new Registration(first.scheduleId(), first.date().plusDays(1),
                "Ana", "Lopez", "ana.reg@example.com", null);

        assertThatThrownBy(() -> controller.register("bachata", wrongDay))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("isn't offered");
    }

    @Test
    void badMonthIsRefused() {
        assertThatThrownBy(() -> controller.dates("bachata", "December"))
                .isInstanceOf(ResponseStatusException.class);
    }

    private static Registration ana(ClassDate date) {
        return new Registration(date.scheduleId(), date.date(), "Ana", "Lopez", "ana.reg@example.com", "407-555-0100");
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
