package com.miva.admin;

import java.time.Instant;

import com.miva.domain.UserType;

/**
 * A sign-in account on the admin page's Users page. Mirrored by AdminUser in frontend/src/admin/adminTypes.ts.
 *
 * @param instructorId   the linked instructor record (type INSTRUCTOR), or null
 * @param studentId      the linked student record (type STUDENT), or null
 * @param lastLoginAt    null = never signed in
 */
public record AdminUser(long id, String email, String firstName, String lastName, UserType type, long roleId,
                        String roleName, boolean enabled, Long instructorId, String instructorName, Long studentId,
                        Instant createdAt, Instant lastLoginAt) {
}
