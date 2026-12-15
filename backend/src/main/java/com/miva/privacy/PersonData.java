package com.miva.privacy;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Everything the studio stores about one person, found by their email (GDPR right of access). The admin
 * page shows it and downloads it as a JSON file to send them. Mirrored by PersonData in
 * frontend/src/admin/adminTypes.ts.
 *
 * @param student  their student record, or null
 * @param bookings their class bookings (empty without a student record), most recent first
 * @param messages contact-form messages from this email or linked to their student record, newest first
 * @param account  their sign-in account for the admin page, or null
 */
public record PersonData(String email, Instant exportedAt, StudentData student, List<BookingData> bookings,
                         List<MessageData> messages, AccountData account) {

    public record StudentData(long id, String firstName, String lastName, String email, String phone,
                              LocalDate dateOfBirth, String emergencyContactName, String emergencyContactPhone,
                              Instant waiverSignedAt, boolean marketingOptIn, String notes, Instant createdAt,
                              Instant privacyAcceptedAt, String privacyVersion) {
    }

    public record BookingData(long id, String className, Instant classStartsAt, String status, Instant bookedAt,
                              Instant cancelledAt, BigDecimal price, String paymentMethod, String paymentStatus) {
    }

    public record MessageData(long id, Instant sentAt, String name, String email, String phone, String interestedIn,
                              String message, String status, Instant privacyAcceptedAt, String privacyVersion) {
    }

    public record AccountData(long id, String email, String firstName, String lastName, String type, String role,
                              boolean enabled, Instant createdAt, Instant lastSignInAt) {
    }
}
