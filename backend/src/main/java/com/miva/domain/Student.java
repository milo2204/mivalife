package com.miva.domain;

import java.time.Instant;
import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** A student of the studio. Table: student */
@Entity
@Table(name = "student")
public class Student {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "first_name", nullable = false, length = 60)
    private String firstName;

    @Column(name = "last_name", nullable = false, length = 60)
    private String lastName;

    @Column(nullable = false, unique = true, length = 200)
    private String email;

    @Column(length = 30)
    private String phone;

    @Column(name = "date_of_birth")
    private LocalDate dateOfBirth;

    @Column(name = "emergency_contact_name", length = 120)
    private String emergencyContactName;

    @Column(name = "emergency_contact_phone", length = 30)
    private String emergencyContactPhone;

    @Column(name = "waiver_signed_at")
    private Instant waiverSignedAt;

    @Column(name = "marketing_opt_in", nullable = false)
    private boolean marketingOptIn;

    @Column(length = 2000)
    private String notes;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    /** When they last ticked "I have read the privacy policy" on the registration form, and its version. */
    @Column(name = "privacy_accepted_at")
    private Instant privacyAcceptedAt;

    @Column(name = "privacy_version", length = 20)
    private String privacyVersion;

    /** Set when an admin erased this student (see erase); null for everyone else. */
    @Column(name = "erased_at")
    private Instant erasedAt;

    protected Student() {
    }

    public Student(String firstName, String lastName, String email) {
        this.firstName = firstName;
        this.lastName = lastName;
        this.email = email;
    }

    public Long getId() { return id; }
    public String getFirstName() { return firstName; }
    public String getLastName() { return lastName; }
    public String getFullName() { return firstName + " " + lastName; }
    public String getEmail() { return email; }
    public String getPhone() { return phone; }
    public LocalDate getDateOfBirth() { return dateOfBirth; }
    public String getEmergencyContactName() { return emergencyContactName; }
    public String getEmergencyContactPhone() { return emergencyContactPhone; }
    public Instant getWaiverSignedAt() { return waiverSignedAt; }
    public boolean isMarketingOptIn() { return marketingOptIn; }
    public String getNotes() { return notes; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getPrivacyAcceptedAt() { return privacyAcceptedAt; }
    public String getPrivacyVersion() { return privacyVersion; }
    public Instant getErasedAt() { return erasedAt; }
    public boolean isErased() { return erasedAt != null; }

    /** They accepted this version of the privacy policy now (the latest acceptance is kept). */
    public void acceptPrivacyPolicy(Instant when, String version) {
        this.privacyAcceptedAt = when;
        this.privacyVersion = version;
    }

    /**
     * GDPR erasure: replaces the name and email (the email must stay unique) and empties every other
     * personal field. The row itself stays, so the bookings' amounts and payment status still add up in
     * the studio's accounts, without saying who paid. Someone who registers again later with the same
     * email gets a new student record.
     */
    public void erase(Instant when) {
        this.firstName = "Erased";
        this.lastName = "student #" + id;
        this.email = "erased-" + id + "@erased.invalid";
        this.phone = null;
        this.dateOfBirth = null;
        this.emergencyContactName = null;
        this.emergencyContactPhone = null;
        this.waiverSignedAt = null;
        this.marketingOptIn = false;
        this.notes = null;
        this.privacyAcceptedAt = null;
        this.privacyVersion = null;
        this.erasedAt = when;
    }

    public void setFirstName(String firstName) { this.firstName = firstName; }
    public void setLastName(String lastName) { this.lastName = lastName; }
    public void setEmail(String email) { this.email = email; }
    public void setPhone(String phone) { this.phone = phone; }
    public void setDateOfBirth(LocalDate dateOfBirth) { this.dateOfBirth = dateOfBirth; }
    public void setEmergencyContactName(String name) { this.emergencyContactName = name; }
    public void setEmergencyContactPhone(String phone) { this.emergencyContactPhone = phone; }
    public void setWaiverSignedAt(Instant waiverSignedAt) { this.waiverSignedAt = waiverSignedAt; }
    public void setMarketingOptIn(boolean marketingOptIn) { this.marketingOptIn = marketingOptIn; }
    public void setNotes(String notes) { this.notes = notes; }
}
