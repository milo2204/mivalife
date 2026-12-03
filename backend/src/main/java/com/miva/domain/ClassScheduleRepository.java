package com.miva.domain;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ClassScheduleRepository extends JpaRepository<ClassSchedule, Long> {

    List<ClassSchedule> findByActiveTrueOrderByDayOfWeekAscStartTimeAsc();

    List<ClassSchedule> findByDanceClassIdAndActiveTrue(Long danceClassId);

    List<ClassSchedule> findByInstructorIdAndActiveTrue(Long instructorId);
}
