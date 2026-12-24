package com.miva.registrations;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.miva.TestClock;
import com.miva.classes.ClassCatalog;
import com.miva.classes.ClassSlot;
import com.miva.classes.DanceClass;
import com.miva.domain.Booking;
import com.miva.domain.BookingRepository;
import com.miva.domain.ClassSchedule;
import com.miva.domain.ClassScheduleRepository;
import com.miva.domain.DanceClassEntity;
import com.miva.domain.DanceClassRepository;
import com.miva.domain.PaymentMethod;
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
    @Autowired private MixedRegistrationController mixed;
    @Autowired private ClassScheduleRepository schedules;
    @Autowired private StudentRepository students;
    @Autowired private BookingRepository bookings;
    @Autowired private RegistrationMonthRepository openMonths;
    @Autowired private DanceClassRepository classes;
    @Autowired private ObjectProvider<JavaMailSender> mailSender;
    @Autowired private ClassCatalog catalog;

    /** An admin opened March 2027 (the pinned "now") for registration. */
    @BeforeEach
    void openMarch() {
        openMonths.save(new RegistrationMonth(YearMonth.of(2027, 3), null));
    }

    @Test
    void testsNeverSendRealEmail() {
        // The registrations below would email the students and the studio if a mail server were set,
        // e.g. from a developer's backend/local.env (TestDatabase turns it off)
        assertThat(mailSender.getIfAvailable()).isNull();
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
        ClassDate april2 = new ClassDate(march2.scheduleId(), LocalDate.of(2027, 4, 2), march2.time(), march2.startsAt(), 20, 20,
                "bachata", "Bachata");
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
                "Ana", "Lopez", "ana.reg@example.com", null, false, PaymentMethod.IN_PERSON, true);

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
        assertThatThrownBy(() -> mixed.calendar("December"))
                .isInstanceOf(ResponseStatusException.class);
    }

    // ---------------------------------------------------------------- "Register mixed classes"

    @Test
    void mixedCalendarHasEveryClassInDateOrder() {
        ClassMonth calendar = mixed.calendar(null);

        assertThat(calendar.classId()).isNull();
        assertThat(calendar.month()).isEqualTo("2027-03");
        assertThat(calendar.open()).isTrue();
        assertThat(calendar.dates()).extracting(ClassDate::classId)
                .contains("barre", "ballet", "hip-hop", "merengue", "bachata", "reggaeton");
        assertThat(calendar.dates()).extracting(ClassDate::startsAt).isSorted();
        // The same dates as each class's own calendar
        assertThat(calendar.dates()).filteredOn(d -> d.classId().equals("bachata"))
                .containsExactlyElementsOf(controller.dates("bachata", "2027-03").dates());
        assertThat(mixed.calendar("2027-04").dates()).isEmpty();   // April isn't open
    }

    @Test
    void mixedRegistrationBooksDatesOfSeveralClasses() {
        ClassDate ballet = first("ballet");
        ClassDate bachata = first("bachata");

        RegistrationResponse response = mixed.register(ana(bachata, ballet));

        // Ballet (Tue 6 PM) comes before Bachata (Tue 7:30 PM) on March 2
        assertThat(response.className()).isEqualTo("Ballet and Bachata");
        assertThat(response.dates()).extracting(BookedDate::className).containsExactly("Ballet", "Bachata");
        assertThat(first("ballet").spotsLeft()).isEqualTo(ballet.spotsLeft() - 1);
        assertThat(first("bachata").spotsLeft()).isEqualTo(19);
    }

    @Test
    void mixedFreeClassWarningNamesOnlyTheClassesAlreadyTaken() {
        controller.register("bachata", ana(allBookableDates("bachata").get(0)));
        ClassDate bachata = allBookableDates("bachata").get(1);
        ClassDate ballet = first("ballet");

        assertThatThrownBy(() -> mixed.register(ana(bachata, ballet)))
                .isInstanceOfSatisfying(ResponseStatusException.class, e -> {
                    assertThat(e.getBody().getProperties()).containsEntry("code", Registrations.FREE_CLASS_USED);
                    assertThat(e.getReason()).contains("Bachata").doesNotContain("Ballet");
                });
        assertThat(first("ballet").spotsLeft()).isEqualTo(ballet.spotsLeft());   // nothing booked

        RegistrationResponse paid = mixed.register(withPaidOk(ana(bachata, ballet)));
        assertThat(paid.dates()).hasSize(2);
    }

    @Test
    void oneClassEndpointRefusesAnotherClassesTime() {
        assertThatThrownBy(() -> controller.register("bachata", ana(first("ballet"))))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("no longer exists");
    }

    @Test
    void namesAreJoinedForReading() {
        assertThat(Registrations.names(List.of("Bachata"))).isEqualTo("Bachata");
        assertThat(Registrations.names(List.of("Bachata", "Ballet"))).isEqualTo("Bachata and Ballet");
        assertThat(Registrations.names(List.of("Barre", "Ballet", "Bachata"))).isEqualTo("Barre, Ballet and Bachata");
    }

    private ClassDate first(String classId) {
        return allBookableDates(classId).getFirst();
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
    void onlyTheFirstRegistrationIsANewStudentAndTheWebsiteNeverSeesIt() throws Exception {
        List<ClassDate> dates = allBookableDates("bachata");

        RegistrationResponse first = controller.register("bachata", ana(dates.get(0)));
        RegistrationResponse again = controller.register("bachata", withPaidOk(ana(dates.get(1))));

        assertThat(first.newStudent()).isTrue();
        assertThat(again.newStudent()).isFalse();
        // It would tell anyone whether an email address has registered before
        assertThat(tools.jackson.databind.json.JsonMapper.builder().build().writeValueAsString(first))
                .doesNotContain("newStudent");
    }

    @Test
    void emailMatchIgnoresCase() {
        List<ClassDate> dates = allBookableDates("bachata");
        controller.register("bachata", ana(dates.get(0)));
        Registration shouting = new Registration(picks(dates.get(1)), "Ana", "Lopez", "ANA.REG@EXAMPLE.COM", null, false,
                PaymentMethod.IN_PERSON, true);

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

    // ---------- Prices ----------

    @Test
    void newStudentsFourDatesAreFreePlusThreeRegular() {
        setPrices("bachata", "20.00", "16.00");
        List<ClassDate> dates = allBookableDates("bachata");

        RegistrationResponse response = controller.register("bachata",
                ana(dates.get(0), dates.get(1), dates.get(2), dates.get(3)));

        // First registration: the first date is free and doesn't count towards a bundle, so the
        // other 3 aren't a full bundle and pay the regular price
        assertThat(response.dates()).extracting(BookedDate::rate).containsExactly(
                Rate.FREE_FIRST_CLASS, Rate.REGULAR, Rate.REGULAR, Rate.REGULAR);
        assertThat(prices(response.dates())).containsExactly("0.00", "20.00", "20.00", "20.00");
        assertThat(response.dates()).extracting(BookedDate::bundle).containsOnlyNulls();
        assertThat(response.total()).isEqualByComparingTo("60.00");
        // Each booking keeps the price it was booked at
        Long anaId = students.findByEmailIgnoreCase("ana.reg@example.com").orElseThrow().getId();
        assertThat(bookings.findByStudentIdOrderByBookedAtDesc(anaId))
                .extracting(b -> b.getPrice().setScale(2).toPlainString())
                .containsExactlyInAnyOrder("0.00", "20.00", "20.00", "20.00");
    }

    @Test
    void newStudentsFiveDatesAreFreePlusABundle() {
        setPrices("bachata", "20.00", "16.00");
        List<ClassDate> dates = allBookableDates("bachata");

        RegistrationResponse response = controller.register("bachata",
                ana(dates.get(0), dates.get(1), dates.get(2), dates.get(3), dates.get(4)));

        assertThat(response.dates()).extracting(BookedDate::bundle).containsExactly(null, 1, 1, 1, 1);
        assertThat(prices(response.dates())).containsExactly("0.00", "16.00", "16.00", "16.00", "16.00");
        assertThat(response.total()).isEqualByComparingTo("64.00");
    }

    @Test
    void classCardShowsSpotsLeftOfEachTimesNextDate() {
        List<ClassDate> dates = allBookableDates("bachata");
        ClassDate first = dates.getFirst();
        assertThat(slotOf(first)).extracting(ClassSlot::nextDate, ClassSlot::spotsLeft, ClassSlot::capacity)
                .containsExactly(first.date(), 20, 20);

        controller.register("bachata", ana(first));

        assertThat(slotOf(first)).extracting(ClassSlot::nextDate, ClassSlot::spotsLeft, ClassSlot::capacity)
                .containsExactly(first.date(), 19, 20);
    }

    @Test
    void classCardShowsAWeeklyTimeThatStartsLater() {
        DanceClassEntity bachata = classes.findBySlugAndActiveTrue("bachata").orElseThrow();
        ClassSchedule sunday = new ClassSchedule(bachata, DayOfWeek.SUNDAY, LocalTime.of(10, 0));
        sunday.setCapacity(12);
        sunday.setValidFrom(LocalDate.of(2027, 3, 21));   // "today" is March 1st
        schedules.saveAndFlush(sunday);
        bachata.getSchedules().add(sunday);

        ClassSlot slot = catalog.findById("bachata").orElseThrow().slots().stream()
                .filter(s -> s.label().equals("Sun 10:00 AM")).findFirst().orElseThrow();

        assertThat(slot.nextDate()).isEqualTo(LocalDate.of(2027, 3, 21));
        assertThat(slot.spotsLeft()).isEqualTo(12);
        assertThat(slot.capacity()).isEqualTo(12);
    }

    /** The class card's slot for this date's weekly time. */
    private ClassSlot slotOf(ClassDate date) {
        DanceClass bachata = catalog.findById(date.classId()).orElseThrow();
        return bachata.slots().stream().filter(s -> s.nextDate() != null && s.nextDate().equals(date.date()))
                .findFirst().orElseThrow();
    }

    @Test
    void fewerThanFourDatesPayTheRegularPrice() {
        setPrices("bachata", "20.00", "16.00");
        List<ClassDate> dates = allBookableDates("bachata");

        RegistrationResponse response = controller.register("bachata", ana(dates.get(0), dates.get(1), dates.get(2)));

        assertThat(response.dates()).extracting(BookedDate::rate)
                .containsExactly(Rate.FREE_FIRST_CLASS, Rate.REGULAR, Rate.REGULAR);
        assertThat(response.dates()).extracting(BookedDate::bundle).containsOnlyNulls();
        assertThat(response.total()).isEqualByComparingTo("40.00");
    }

    @Test
    void onlyFullBundlesOfFourGetTheFourClassRate() {
        setPrices("bachata", "20.00", "16.00");
        List<ClassDate> dates = allBookableDates("bachata");
        controller.register("bachata", ana(dates.get(0)));   // Ana's free class is used

        // 5 dates = a bundle of 4 + 1 at the regular price
        RegistrationResponse five = controller.register("bachata",
                withPaidOk(ana(dates.get(1), dates.get(2), dates.get(3), dates.get(4), dates.get(5))));
        assertThat(prices(five.dates())).containsExactly("16.00", "16.00", "16.00", "16.00", "20.00");
        assertThat(five.dates()).extracting(BookedDate::bundle).containsExactly(1, 1, 1, 1, null);
        assertThat(five.total()).isEqualByComparingTo("84.00");
    }

    @Test
    void newStudentsEightDatesAreFreePlusABundlePlusThreeRegular() {
        setPrices("bachata", "20.00", "16.00");
        List<ClassDate> dates = allBookableDates("bachata").subList(0, 8);

        Quote quote = mixed.quote(new QuoteRequest(picks(dates.toArray(ClassDate[]::new)), "new.student@example.com"));

        assertThat(quote.dates()).extracting(BookedDate::bundle).containsExactly(null, 1, 1, 1, 1, null, null, null);
        assertThat(prices(quote.dates())).containsExactly("0.00", "16.00", "16.00", "16.00",
                "16.00", "20.00", "20.00", "20.00");
        assertThat(quote.total()).isEqualByComparingTo("124.00");
    }

    @Test
    void returningStudentsEightDatesAreTwoBundles() {
        setPrices("bachata", "20.00", "16.00");
        List<ClassDate> dates = allBookableDates("bachata");
        controller.register("bachata", ana(dates.get(8)));   // Ana's free class is used

        Quote quote = mixed.quote(new QuoteRequest(picks(dates.subList(0, 8).toArray(ClassDate[]::new)),
                "ana.reg@example.com"));

        assertThat(quote.dates()).extracting(BookedDate::bundle).containsExactly(1, 1, 1, 1, 2, 2, 2, 2);
        assertThat(quote.total()).isEqualByComparingTo("128.00");
    }

    @Test
    void eachBundlesBookingsShareOneBundleId() {
        setPrices("bachata", "20.00", "16.00");
        List<ClassDate> dates = allBookableDates("bachata");
        controller.register("bachata", ana(dates.get(8)));   // free class, not in a bundle

        controller.register("bachata", withPaidOk(ana(dates.subList(0, 8).toArray(ClassDate[]::new))));

        // 8 dates = 2 bundles of 4: the admin page shows each bundle on one line
        Long anaId = students.findByEmailIgnoreCase("ana.reg@example.com").orElseThrow().getId();
        Map<UUID, Long> perBundle = bookings.findByStudentIdOrderByBookedAtDesc(anaId).stream()
                .filter(b -> b.getBundleId() != null)
                .collect(Collectors.groupingBy(Booking::getBundleId, Collectors.counting()));
        assertThat(perBundle.values()).containsExactly(4L, 4L);
        assertThat(bookings.findByStudentIdOrderByBookedAtDesc(anaId))
                .filteredOn(b -> b.getBundleId() == null).hasSize(1);
    }

    @Test
    void returningStudentPaysTheFourClassRateForAllFour() {
        setPrices("bachata", "20.00", "16.00");
        List<ClassDate> dates = allBookableDates("bachata");
        controller.register("bachata", ana(dates.get(0)));

        RegistrationResponse response = controller.register("bachata",
                withPaidOk(ana(dates.get(1), dates.get(2), dates.get(3), dates.get(4))));

        assertThat(prices(response.dates())).containsExactly("16.00", "16.00", "16.00", "16.00");
        assertThat(response.total()).isEqualByComparingTo("64.00");
    }

    @Test
    void classesWithDifferentPricesAreNotBundledTogether() {
        setPrices("bachata", "20.00", "16.00");
        setPrices("ballet", "25.00", "21.00");
        List<ClassDate> bachata = allBookableDates("bachata");
        List<ClassDate> ballet = allBookableDates("ballet");

        // Ana has taken both classes before, so no free dates
        mixed.register(ana(bachata.getLast(), ballet.getLast()));

        // 4 Bachata dates, but only 2 Ballet ones (another price): 6 dates in all doesn't give Ballet the 4-class rate
        RegistrationResponse response = mixed.register(withPaidOk(ana(bachata.get(0), bachata.get(1), bachata.get(2),
                bachata.get(3), ballet.get(0), ballet.get(1))));

        assertThat(response.dates()).filteredOn(d -> d.className().equals("Ballet")).extracting(BookedDate::rate)
                .containsExactly(Rate.REGULAR, Rate.REGULAR);
        assertThat(response.dates()).filteredOn(d -> d.className().equals("Bachata")).extracting(BookedDate::rate)
                .containsOnly(Rate.FOUR_CLASS_RATE);
        assertThat(response.total()).isEqualByComparingTo("114.00");   // 4 x 16 + 2 x 25
    }

    @Test
    void anyFourDatesOfSamePricedClassesAreABundle() {
        setPrices("bachata", "20.00", "16.00");
        setPrices("ballet", "20", "16");   // same prices, written differently
        List<ClassDate> bachata = allBookableDates("bachata");
        List<ClassDate> ballet = allBookableDates("ballet");
        mixed.register(ana(bachata.getLast(), ballet.getLast()));   // no free dates left

        // 2 Bachata + 2 Ballet = one bundle of 4 at the 4-class rate
        RegistrationResponse response = mixed.register(withPaidOk(ana(bachata.get(0), bachata.get(1),
                ballet.get(0), ballet.get(1))));

        assertThat(response.dates()).extracting(BookedDate::rate).containsOnly(Rate.FOUR_CLASS_RATE);
        assertThat(response.dates()).extracting(BookedDate::bundle).containsOnly(1);
        assertThat(response.total()).isEqualByComparingTo("64.00");
        // The 4 bookings share one bundle id, so the admin page shows them on one line
        Long anaId = students.findByEmailIgnoreCase("ana.reg@example.com").orElseThrow().getId();
        Map<UUID, Long> perBundle = bookings.findByStudentIdOrderByBookedAtDesc(anaId).stream()
                .filter(b -> b.getBundleId() != null)
                .collect(Collectors.groupingBy(Booking::getBundleId, Collectors.counting()));
        assertThat(perBundle.values()).containsExactly(4L);
    }

    @Test
    void sameRegularPriceButAnotherFourClassRateIsNotBundled() {
        setPrices("bachata", "20.00", "16.00");
        setPrices("ballet", "20.00", "15.00");
        List<ClassDate> bachata = allBookableDates("bachata");
        List<ClassDate> ballet = allBookableDates("ballet");
        mixed.register(ana(bachata.getLast(), ballet.getLast()));

        Quote quote = mixed.quote(new QuoteRequest(picks(bachata.get(0), bachata.get(1), ballet.get(0), ballet.get(1)),
                "ana.reg@example.com"));

        assertThat(quote.dates()).extracting(BookedDate::rate).containsOnly(Rate.REGULAR);
        assertThat(quote.total()).isEqualByComparingTo("80.00");
    }

    @Test
    void freeFirstClassesAreLeftOutOfMixedBundles() {
        setPrices("bachata", "20.00", "16.00");
        setPrices("ballet", "20.00", "16.00");
        List<ClassDate> bachata = allBookableDates("bachata");
        List<ClassDate> ballet = allBookableDates("ballet");

        // New student: each class's first date is free; the other 4 (2 + 2) are a bundle
        Quote quote = mixed.quote(new QuoteRequest(picks(bachata.get(0), bachata.get(1), bachata.get(2),
                ballet.get(0), ballet.get(1), ballet.get(2)), "new.student@example.com"));

        assertThat(quote.dates()).filteredOn(d -> d.rate() == Rate.FREE_FIRST_CLASS).hasSize(2);
        assertThat(quote.dates()).filteredOn(d -> d.rate() == Rate.FOUR_CLASS_RATE)
                .extracting(BookedDate::bundle).containsOnly(1).hasSize(4);
        assertThat(quote.total()).isEqualByComparingTo("64.00");
    }

    @Test
    void missingFourClassRateFallsBackToThePrice() {
        setPrices("bachata", "20.00", null);
        List<ClassDate> dates = allBookableDates("bachata");
        controller.register("bachata", ana(dates.get(8)));   // Ana's free class is used

        RegistrationResponse response = controller.register("bachata",
                withPaidOk(ana(dates.get(0), dates.get(1), dates.get(2), dates.get(3))));

        assertThat(response.dates()).extracting(BookedDate::rate).containsOnly(Rate.REGULAR);
        assertThat(response.dates()).extracting(BookedDate::bundle).containsOnlyNulls();
        assertThat(response.total()).isEqualByComparingTo("80.00");
    }

    @Test
    void quoteMatchesTheRegistrationAndBooksNothing() {
        setPrices("bachata", "20.00", "16.00");
        List<ClassDate> dates = allBookableDates("bachata");
        List<ClassPick> four = picks(dates.get(0), dates.get(1), dates.get(2), dates.get(3));

        Quote quote = mixed.quote(new QuoteRequest(four, "ana.reg@example.com"));

        assertThat(prices(quote.dates())).containsExactly("0.00", "20.00", "20.00", "20.00");
        assertThat(quote.total()).isEqualByComparingTo("60.00");
        assertThat(students.findByEmailIgnoreCase("ana.reg@example.com")).isEmpty();
        assertThat(allBookableDates("bachata").getFirst().spotsLeft()).isEqualTo(20);

        // Once Ana has taken Bachata, the quote no longer has a free date
        controller.register("bachata", ana(dates.get(5)));
        Quote again = mixed.quote(new QuoteRequest(four, "ANA.REG@example.com"));
        assertThat(again.dates()).extracting(BookedDate::rate).containsOnly(Rate.FOUR_CLASS_RATE);
        assertThat(again.total()).isEqualByComparingTo("64.00");
    }

    @Test
    void classWithoutAPriceHasNoTotal() {
        setPrices("bachata", null, null);
        List<ClassDate> dates = allBookableDates("bachata");

        Quote quote = mixed.quote(new QuoteRequest(picks(dates.get(0), dates.get(1)), null));

        assertThat(prices(quote.dates())).containsExactly("0.00", null);
        assertThat(quote.total()).isNull();
    }

    // ---------- Payment method ----------

    @Test
    void paymentMethodIsRequiredWhenThereIsSomethingToPay() {
        setPrices("bachata", "20.00", "16.00");
        List<ClassDate> dates = allBookableDates("bachata");

        assertThatThrownBy(() -> controller.register("bachata", paying(null, dates.get(0), dates.get(1))))
                .isInstanceOfSatisfying(ResponseStatusException.class, e -> {
                    assertThat(e.getStatusCode().value()).isEqualTo(400);
                    assertThat(e.getReason()).contains("Choose how you'll pay");
                });
        assertThat(allBookableDates("bachata").getFirst().spotsLeft()).isEqualTo(20);   // nothing booked
    }

    @Test
    void paymentMethodIsKeptOnEachBooking() {
        setPrices("bachata", "20.00", "16.00");
        List<ClassDate> dates = allBookableDates("bachata");

        RegistrationResponse response = controller.registerWithReceipt("bachata",
                paying(PaymentMethod.ZELLE, dates.get(0), dates.get(1)), receipt(PNG));

        assertThat(response.paymentMethod()).isEqualTo(PaymentMethod.ZELLE);
        assertThat(response.receiptReceived()).isTrue();
        Long anaId = students.findByEmailIgnoreCase("ana.reg@example.com").orElseThrow().getId();
        assertThat(bookings.findByStudentIdOrderByBookedAtDesc(anaId))
                .extracting(b -> b.getPaymentMethod()).containsOnly(PaymentMethod.ZELLE);
    }

    @Test
    void zelleNeedsTheReceipt() {
        setPrices("bachata", "20.00", "16.00");
        List<ClassDate> dates = allBookableDates("bachata");
        Registration zelle = paying(PaymentMethod.ZELLE, dates.get(0), dates.get(1));

        assertThatThrownBy(() -> controller.register("bachata", zelle))
                .hasMessageContaining("Upload the image of your Zelle receipt");
        assertThatThrownBy(() -> mixed.registerWithReceipt(zelle, null))
                .hasMessageContaining("Upload the image of your Zelle receipt");
        assertThat(allBookableDates("bachata").getFirst().spotsLeft()).isEqualTo(20);   // nothing booked
    }

    @Test
    void receiptMustBeASmallImage() {
        setPrices("bachata", "20.00", "16.00");
        List<ClassDate> dates = allBookableDates("bachata");
        Registration zelle = paying(PaymentMethod.ZELLE, dates.get(0), dates.get(1));

        // A text file named like an image is still refused: the bytes decide
        assertThatThrownBy(() -> mixed.registerWithReceipt(zelle, receipt("not an image".getBytes())))
                .hasMessageContaining("must be an image");
        byte[] huge = java.util.Arrays.copyOf(PNG, ReceiptFile.MAX_BYTES + 1);
        assertThatThrownBy(() -> mixed.registerWithReceipt(zelle, receipt(huge)))
                .hasMessageContaining("at most 5 MB");
        assertThat(allBookableDates("bachata").getFirst().spotsLeft()).isEqualTo(20);

        RegistrationResponse jpeg = mixed.registerWithReceipt(zelle, receipt(new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0}));
        assertThat(jpeg.receiptReceived()).isTrue();
    }

    @Test
    void inPersonIgnoresAnUploadedReceipt() {
        setPrices("bachata", "20.00", "16.00");
        List<ClassDate> dates = allBookableDates("bachata");

        RegistrationResponse response = controller.registerWithReceipt("bachata",
                paying(PaymentMethod.IN_PERSON, dates.get(0), dates.get(1)), receipt(PNG));

        assertThat(response.receiptReceived()).isFalse();
    }

    /** The first bytes of a PNG file */
    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0};

    private static MockMultipartFile receipt(byte[] data) {
        return new MockMultipartFile("receipt", "receipt.png", "image/png", data);
    }

    @Test
    void inPersonHasNoZelleDetails() {
        setPrices("bachata", "20.00", "16.00");
        List<ClassDate> dates = allBookableDates("bachata");

        RegistrationResponse response = controller.register("bachata", ana(dates.get(0), dates.get(1)));

        assertThat(response.paymentMethod()).isEqualTo(PaymentMethod.IN_PERSON);
    }

    @Test
    void onlyAFreeClassNeedsNoPaymentMethod() {
        setPrices("bachata", "20.00", "16.00");

        RegistrationResponse response = controller.register("bachata", paying(null, allBookableDates("bachata").getFirst()));

        assertThat(response.total()).isEqualByComparingTo("0.00");
        assertThat(response.paymentMethod()).isNull();
    }

    private static Registration paying(PaymentMethod method, ClassDate... dates) {
        return new Registration(picks(dates), "Ana", "Lopez", "ana.reg@example.com", null, false, method, true);
    }

    private void setPrices(String classId, String price, String price4Classes) {
        DanceClassEntity c = classes.findBySlugAndActiveTrue(classId).orElseThrow();
        c.setPrice(price == null ? null : new BigDecimal(price));
        c.setPrice4Classes(price4Classes == null ? null : new BigDecimal(price4Classes));
        classes.flush();
    }

    /** "16.00" per date (null when unknown), for readable assertions */
    private static List<String> prices(List<BookedDate> dates) {
        return dates.stream().map(d -> d.price() == null ? null : d.price().setScale(2).toPlainString()).toList();
    }

    private static Registration ana(ClassDate... dates) {
        return new Registration(picks(dates), "Ana", "Lopez", "ana.reg@example.com", "407-555-0100", false,
                PaymentMethod.IN_PERSON, true);
    }

    private static Registration ben(ClassDate... dates) {
        return new Registration(picks(dates), "Ben", "Ruiz", "ben.reg@example.com", null, false, PaymentMethod.IN_PERSON, true);
    }

    private static Registration withPaidOk(Registration r) {
        return new Registration(r.picks(), r.firstName(), r.lastName(), r.email(), r.phone(), true,
                r.paymentMethod(), true);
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
