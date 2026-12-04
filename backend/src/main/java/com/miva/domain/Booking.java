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

/** A student's spot in a class session (also used for the waitlist). Table: booking */
@Entity
@Table(name = "booking")
public class Booking {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "session_id", nullable = false)
    private ClassSession session;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    private Student student;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private BookingStatus status = BookingStatus.BOOKED;

    @Column(name = "booked_at", nullable = false, updatable = false)
    private Instant bookedAt = Instant.now();

    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    @Column(name = "checked_in_at")
    private Instant checkedInAt;

    protected Booking() {
    }

    public Booking(ClassSession session, Student student) {
        this.session = session;
        this.student = student;
    }

    /** Cancels the booking now. */
    public void cancel() {
        this.status = BookingStatus.CANCELLED;
        this.cancelledAt = Instant.now();
    }

    /** Gives a cancelled booking its spot back. */
    public void rebook() {
        this.status = BookingStatus.BOOKED;
        this.cancelledAt = null;
    }

    /** Marks the student as present now. */
    public void checkIn() {
        this.status = BookingStatus.ATTENDED;
        this.checkedInAt = Instant.now();
    }

    public Long getId() { return id; }
    public ClassSession getSession() { return session; }
    public Student getStudent() { return student; }
    public BookingStatus getStatus() { return status; }
    public Instant getBookedAt() { return bookedAt; }
    public Instant getCancelledAt() { return cancelledAt; }
    public Instant getCheckedInAt() { return checkedInAt; }

    public void setStatus(BookingStatus status) { this.status = status; }
}
