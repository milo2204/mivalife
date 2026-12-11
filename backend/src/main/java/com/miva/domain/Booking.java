package com.miva.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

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

    /** What this date costs the student in US dollars, set when booked; null = unknown (no price set) */
    @Column(precision = 8, scale = 2)
    private BigDecimal price;

    /** How the student will pay; null = nothing to pay, or booked before payment methods existed */
    @Enumerated(EnumType.STRING)
    @Column(name = "payment_method", length = 20)
    private PaymentMethod paymentMethod;

    /** Whether the studio verified the payment (admin "Registered students": Paid / Not paid) */
    @Enumerated(EnumType.STRING)
    @Column(name = "payment_status", nullable = false, length = 20)
    private PaymentStatus paymentStatus = PaymentStatus.PENDING;

    @Column(name = "payment_checked_at")
    private Instant paymentCheckedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "payment_checked_by")
    private AppUser paymentCheckedBy;

    /** Shared by the 4 bookings of one 4-class bundle; null = not bought in a bundle */
    @Column(name = "bundle_id")
    private UUID bundleId;

    protected Booking() {
    }

    /** Records the studio's check of the payment: who and when. */
    public void markPayment(PaymentStatus status, AppUser by) {
        this.paymentStatus = status;
        this.paymentCheckedAt = Instant.now();
        this.paymentCheckedBy = by;
    }

    /** Whether there is something to pay: a price above zero, or a price still to be confirmed. */
    public boolean hasSomethingToPay() {
        return price == null || price.signum() > 0;
    }

    public Booking(ClassSession session, Student student) {
        this.session = session;
        this.student = student;
    }

    /** bookedAt: when the student registered (the 30 days to reschedule count from it). */
    public Booking(ClassSession session, Student student, Instant bookedAt) {
        this(session, student);
        this.bookedAt = bookedAt;
    }

    /** Cancels the booking now. */
    public void cancel() {
        this.status = BookingStatus.CANCELLED;
        this.cancelledAt = Instant.now();
    }

    /** Moves the booking to another date (rescheduling); price, payment and bundle stay the same. */
    public void moveTo(ClassSession session) {
        this.session = session;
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
    public BigDecimal getPrice() { return price; }
    public PaymentMethod getPaymentMethod() { return paymentMethod; }
    public PaymentStatus getPaymentStatus() { return paymentStatus; }
    public Instant getPaymentCheckedAt() { return paymentCheckedAt; }
    public UUID getBundleId() { return bundleId; }

    public void setStatus(BookingStatus status) { this.status = status; }
    public void setBundleId(UUID bundleId) { this.bundleId = bundleId; }
    public void setPrice(BigDecimal price) { this.price = price; }
    public void setPaymentMethod(PaymentMethod paymentMethod) { this.paymentMethod = paymentMethod; }
}
