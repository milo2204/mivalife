package com.miva.domain;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** A weekly recurring time slot, e.g. "Bachata, Tuesdays 7:30 PM". Table: class_schedule */
@Entity
@Table(name = "class_schedule")
public class ClassSchedule {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "dance_class_id", nullable = false)
    private DanceClassEntity danceClass;

    /** Who usually teaches this slot (optional) */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "instructor_id")
    private Instructor instructor;

    /** ISO-8601: 1 = Monday ... 7 = Sunday */
    @Column(name = "day_of_week", nullable = false)
    private int dayOfWeek;

    @Column(name = "start_time", nullable = false)
    private LocalTime startTime;

    /** Null = use the class duration */
    @Column(name = "duration_min")
    private Integer durationMin;

    /** Null = use the class default capacity */
    @Column(name = "capacity")
    private Integer capacity;

    @Column(name = "valid_from", nullable = false)
    private LocalDate validFrom = LocalDate.now();

    /** Null = no end date */
    @Column(name = "valid_until")
    private LocalDate validUntil;

    @Column(nullable = false)
    private boolean active = true;

    protected ClassSchedule() {
    }

    public ClassSchedule(DanceClassEntity danceClass, DayOfWeek day, LocalTime startTime) {
        this.danceClass = danceClass;
        this.dayOfWeek = day.getValue();
        this.startTime = startTime;
    }

    /** True if this slot runs in the week of the given date (active and within its valid dates). */
    /** Running on that date or starting later (not ended, not removed): shown on the class cards. */
    public boolean isCurrentOrUpcoming(LocalDate date) {
        return active && (validUntil == null || !validUntil.isBefore(date));
    }

    public boolean isCurrent(LocalDate date) {
        return active
                && !validFrom.isAfter(date)
                && (validUntil == null || !validUntil.isBefore(date));
    }

    public DayOfWeek getDay() { return DayOfWeek.of(dayOfWeek); }
    public int effectiveDurationMin() { return durationMin != null ? durationMin : danceClass.getDurationMin(); }
    public int effectiveCapacity() { return capacity != null ? capacity : danceClass.getDefaultCapacity(); }

    public Long getId() { return id; }
    public DanceClassEntity getDanceClass() { return danceClass; }
    public Instructor getInstructor() { return instructor; }
    public int getDayOfWeek() { return dayOfWeek; }
    public LocalTime getStartTime() { return startTime; }
    public Integer getDurationMin() { return durationMin; }
    public Integer getCapacity() { return capacity; }
    public LocalDate getValidFrom() { return validFrom; }
    public LocalDate getValidUntil() { return validUntil; }
    public boolean isActive() { return active; }

    public void setInstructor(Instructor instructor) { this.instructor = instructor; }
    public void setDay(DayOfWeek day) { this.dayOfWeek = day.getValue(); }
    public void setStartTime(LocalTime startTime) { this.startTime = startTime; }
    public void setDurationMin(Integer durationMin) { this.durationMin = durationMin; }
    public void setCapacity(Integer capacity) { this.capacity = capacity; }
    public void setValidFrom(LocalDate validFrom) { this.validFrom = validFrom; }
    public void setValidUntil(LocalDate validUntil) { this.validUntil = validUntil; }
    public void setActive(boolean active) { this.active = active; }
}
