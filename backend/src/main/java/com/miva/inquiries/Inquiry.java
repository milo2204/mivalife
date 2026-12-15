package com.miva.inquiries;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** A message sent from the website's contact form. */
public record Inquiry(
        @NotBlank @Size(max = 100) String name,
        @NotBlank @Email @Size(max = 200) String email,
        @Size(max = 30) String phone,
        @Size(max = 50) String interestedIn,
        @NotBlank @Size(max = 2000) String message,
        // GDPR consent: the sender ticked "I have read the privacy policy"
        @AssertTrue(message = "Please confirm you have read the privacy policy.") boolean privacyAccepted) {
}
