package com.miva.domain;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ClassScheduleRepository extends JpaRepository<ClassSchedule, Long> {

    List<ClassSchedule> findByActiveTrueOrderByDayOfWeekAscStartTimeAsc();

    List<ClassSchedule> findByDanceClassIdAndActiveTrue(Long danceClassId);

    List<ClassSchedule> findByInstructorIdAndActiveTrue(Long instructorId);

    /** Deletes every weekly time of a class (its sessions must be deleted first). */
    @Modifying
    @Query(value = "DELETE FROM class_schedule WHERE dance_class_id = :classId", nativeQuery = true)
    int deleteAllOfClass(@Param("classId") Long danceClassId);
}
