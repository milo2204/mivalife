package com.miva;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import com.miva.classes.ClassController;
import com.miva.classes.DanceClass;
import com.miva.domain.Booking;
import com.miva.domain.BookingRepository;
import com.miva.domain.BookingStatus;
import com.miva.domain.ClassSchedule;
import com.miva.domain.ClassScheduleRepository;
import com.miva.domain.ClassSession;
import com.miva.domain.ClassSessionRepository;
import com.miva.domain.DanceClassEntity;
import com.miva.domain.DanceClassRepository;
import com.miva.domain.InquiryRepository;
import com.miva.domain.Instructor;
import com.miva.domain.InstructorRepository;
import com.miva.domain.Student;
import com.miva.domain.StudentRepository;
import com.miva.inquiries.Inquiry;
import com.miva.inquiries.InquiryController;

/**
 * Runs against the local PostgreSQL database (see README, "Local database").
 * Each test runs in a transaction that is rolled back, so test data never stays behind.
 */
@SpringBootTest
@Transactional
class MivaApplicationTests {

    @Autowired private ClassController classController;
    @Autowired private InquiryController inquiryController;
    @Autowired private DanceClassRepository danceClasses;
    @Autowired private InstructorRepository instructors;
    @Autowired private ClassScheduleRepository schedules;
    @Autowired private ClassSessionRepository sessions;
    @Autowired private StudentRepository students;
    @Autowired private BookingRepository bookings;
    @Autowired private InquiryRepository inquiries;

    @Test
    void listsTheSixSeededClassesWithTheirTimes() {
        List<DanceClass> list = classController.list();

        assertThat(list).hasSize(6);
        DanceClass bachata = list.stream().filter(c -> c.id().equals("bachata")).findFirst().orElseThrow();
        assertThat(bachata.category()).isEqualTo("Latin & Urban");
        assertThat(bachata.schedule()).containsExactly("Tue 7:30 PM", "Fri 7:30 PM");
    }

    @Test
    void unknownClassReturns404() {
        assertThat(classController.get("tango").getStatusCode().value()).isEqualTo(404);
    }

    @Test
    void contactFormSavesAnInquiry() {
        long before = inquiries.count();

        inquiryController.create(new Inquiry("Ana", "ana@example.com", " ", "Bachata", "Is bachata OK for beginners?", true));

        assertThat(inquiries.count()).isEqualTo(before + 1);
    }

    @Test
    void studentCanBookASessionTaughtByAnInstructor() {
        DanceClassEntity bachata = danceClasses.findBySlugAndActiveTrue("bachata").orElseThrow();
        Instructor miguel = instructors.save(new Instructor("Miguel", "German"));
        ClassSchedule tuesday = new ClassSchedule(bachata, DayOfWeek.TUESDAY, LocalTime.of(19, 30));
        tuesday.setInstructor(miguel);
        tuesday = schedules.save(tuesday);

        Instant start = Instant.parse("2026-12-09T00:30:00Z");
        ClassSession session = new ClassSession(bachata, start, start.plus(Duration.ofMinutes(60)), tuesday.effectiveCapacity());
        session.setSchedule(tuesday);
        session.setInstructor(miguel);
        session = sessions.save(session);

        Student ana = students.save(new Student("Ana", "Lopez", "ana.test@example.com"));
        Booking booking = bookings.saveAndFlush(new Booking(session, ana));

        assertThat(booking.getStatus()).isEqualTo(BookingStatus.BOOKED);
        assertThat(bookings.countBySessionIdAndStatusIn(session.getId(), List.of(BookingStatus.BOOKED))).isEqualTo(1);
        assertThat(bookings.existsBySessionIdAndStudentId(session.getId(), ana.getId())).isEqualTo(true);
        assertThat(schedules.findByInstructorIdAndActiveTrue(miguel.getId())).hasSize(1);
    }
}
