package com.miva.registrations;

import java.util.List;

import com.miva.domain.PaymentMethod;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Body of POST /api/classes/{id}/registrations and POST /api/registrations. Mirrored by Registration
 * in frontend/src/types.ts. Books every pick or none of them.
 *
 * @param paidOk        true once the student has been told their free first class of this class is already
 *                      used and chose to register anyway; when false (or missing) and the free class is used,
 *                      the request is refused with 409 and code FREE_CLASS_USED, and nothing is booked
 * @param paymentMethod how the student will pay (chosen on the payment page). Required unless there is
 *                      nothing to pay (only free first classes); otherwise the request is refused with 400
 * @param privacyAccepted the student ticked "I have read the privacy policy" (GDPR consent): required,
 *                      saved on the student with the policy's version (com.miva.privacy.PrivacyPolicy)
 */
public record Registration(
        @NotEmpty @Size(max = 30) List<@Valid @NotNull ClassPick> picks,
        @NotBlank @Size(max = 60) String firstName,
        @NotBlank @Size(max = 60) String lastName,
        @NotBlank @Email @Size(max = 200) String email,
        @Size(max = 30) String phone,
        boolean paidOk,
        PaymentMethod paymentMethod,
        @AssertTrue(message = "Please confirm you have read the privacy policy.") boolean privacyAccepted) {
}
