package com.miva.admin;

import java.util.List;

import com.miva.domain.PaymentStatus;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Body of POST /api/admin/students/{id}/payment: mark these bookings Paid (VERIFIED), Not paid (NOT_VERIFIED),
 * or back to not checked (PENDING). Mirrored by PaymentForm in frontend/src/admin/adminTypes.ts.
 */
public record PaymentForm(@NotNull PaymentStatus status, @NotEmpty @Size(max = 200) List<@NotNull Long> bookingIds) {
}
