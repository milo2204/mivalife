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

/**
 * A message sent from the website's contact form. Table: inquiry
 * (Named "...Entity" because com.miva.inquiries.Inquiry is the JSON the form sends.)
 */
@Entity
@Table(name = "inquiry")
public class InquiryEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false, length = 200)
    private String email;

    @Column(length = 30)
    private String phone;

    @Column(name = "interested_in", length = 50)
    private String interestedIn;

    @Column(nullable = false, length = 2000)
    private String message;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private InquiryStatus status = InquiryStatus.NEW;

    /** Set when the person who asked becomes a student */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "student_id")
    private Student student;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "privacy_accepted_at")
    private Instant privacyAcceptedAt;

    @Column(name = "privacy_version", length = 20)
    private String privacyVersion;

    protected InquiryEntity() {
    }

    public InquiryEntity(String name, String email, String phone, String interestedIn, String message) {
        this.name = name;
        this.email = email;
        this.phone = phone;
        this.interestedIn = interestedIn;
        this.message = message;
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public String getEmail() { return email; }
    public String getPhone() { return phone; }
    public String getInterestedIn() { return interestedIn; }
    public String getMessage() { return message; }
    public InquiryStatus getStatus() { return status; }
    public Student getStudent() { return student; }
    public Instant getCreatedAt() { return createdAt; }

    public Instant getPrivacyAcceptedAt() { return privacyAcceptedAt; }
    public String getPrivacyVersion() { return privacyVersion; }

    /** The sender ticked "I have read the privacy policy" (this version) when sending the form. */
    public void acceptPrivacyPolicy(Instant when, String version) {
        this.privacyAcceptedAt = when;
        this.privacyVersion = version;
    }

    public void setStatus(InquiryStatus status) { this.status = status; }
    public void setStudent(Student student) { this.student = student; }
}
