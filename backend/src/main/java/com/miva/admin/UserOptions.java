package com.miva.admin;

import java.util.List;

/**
 * What the Users page's forms pick from (GET /api/admin/user-options).
 *
 * @param emailOn     whether emails can be sent (SMTP set); false = "set your password" links don't go out
 * @param permissions every permission a role can be given
 * @param instructors instructor records a user of type INSTRUCTOR can be linked to
 */
public record UserOptions(boolean emailOn, List<PermissionOption> permissions, List<InstructorOption> instructors) {

    public record PermissionOption(String code, String description) {
    }

    /** @param userId the user already linked to this instructor, or null */
    public record InstructorOption(long id, String name, String email, boolean active, Long userId) {
    }
}
