package com.miva.admin;

import java.util.List;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Add or edit a custom role (POST /api/admin/roles, PUT /api/admin/roles/{id}).
 *
 * @param parentId    the role whose permissions it also gets (e.g. STUDENT), or null
 * @param permissions permission codes it gets itself (see GET /api/admin/user-options)
 */
public record RoleForm(@NotBlank @Size(max = 30)
                       @Pattern(regexp = "[\\p{L}0-9 _-]+", message = "Use letters, digits, spaces, - or _")
                       String name,
                       @Size(max = 200) String description,
                       Long parentId,
                       List<String> permissions) {
}
