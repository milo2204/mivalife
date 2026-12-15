package com.miva.admin;

import com.miva.domain.UserType;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Add or edit a user (POST /api/admin/users, PUT /api/admin/users/{id}).
 *
 * @param instructorId type INSTRUCTOR: the instructor record to link; null = a new one made from the
 *                     user's name and email (or the instructor that already has that email)
 * @param password     optional (at least 12 characters): when adding, empty = the user chooses it from the
 *                     emailed link (sent either way); when editing, empty = keep it
 * @param enabled      false = can't sign in; null = true
 */
public record UserForm(@NotBlank @Email @Size(max = 200) String email,
                       @NotBlank @Size(max = 60) String firstName,
                       @NotBlank @Size(max = 60) String lastName,
                       @NotNull UserType type,
                       @NotNull Long roleId,
                       Long instructorId,
                       @Size(max = 200) String password,
                       Boolean enabled) {
}
