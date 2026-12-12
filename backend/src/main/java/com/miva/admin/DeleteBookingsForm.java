package com.miva.admin;

import java.util.List;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Body of POST /api/admin/students/{id}/bookings/delete: the bookings to delete (one class line; a bundle's
 * classes all go). Mirrored by deleteBookings in frontend/src/admin/adminApi.ts.
 */
public record DeleteBookingsForm(@NotEmpty @Size(max = 200) List<@NotNull Long> bookingIds) {
}
