package com.miva.domain;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** One dated occurrence of a class, the thing students book. Table: class_session */
@Entity
@Table(name = "class_session")
public class ClassSession {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Null for one-off sessions such as workshops */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "schedule_id")
    private ClassSchedule schedule;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "dance_class_id", nullable = false)
    private DanceClassEntity danceClass;

    /** Who teaches this particular session (can differ from the usual instructor) */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "instructor_id")
    private Instructor instructor;

    @Column(name = "starts_at", nullable = false)
    private Instant startsAt;

    @Column(name = "ends_at", nullable = false)
    private Instant endsAt;

    @Column(nullable = false)
    private int capacity;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SessionStatus status = SessionStatus.SCHEDULED;

    @Column(length = 1000)
    private String notes;

    protected ClassSession() {
    }

    public ClassSession(DanceClassEntity danceClass, Instant startsAt, Instant endsAt, int capacity) {
        this.danceClass = danceClass;
        this.startsAt = startsAt;
        this.endsAt = endsAt;
        this.capacity = capacity;
    }

    public Long getId() { return id; }
    public ClassSchedule getSchedule() { return schedule; }
    public DanceClassEntity getDanceClass() { return danceClass; }
    public Instructor getInstructor() { return instructor; }
    public Instant getStartsAt() { return startsAt; }
    public Instant getEndsAt() { return endsAt; }
    public int getCapacity() { return capacity; }
    public SessionStatus getStatus() { return status; }
    public String getNotes() { return notes; }

    public void setSchedule(ClassSchedule schedule) { this.schedule = schedule; }
    public void setInstructor(Instructor instructor) { this.instructor = instructor; }
    public void setStartsAt(Instant startsAt) { this.startsAt = startsAt; }
    public void setEndsAt(Instant endsAt) { this.endsAt = endsAt; }
    public void setCapacity(int capacity) { this.capacity = capacity; }
    public void setStatus(SessionStatus status) { this.status = status; }
    public void setNotes(String notes) { this.notes = notes; }
}
