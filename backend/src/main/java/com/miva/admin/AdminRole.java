package com.miva.admin;

import java.util.List;

/**
 * A role on the admin page's Users page. Mirrored by AdminRole in frontend/src/admin/adminTypes.ts.
 *
 * @param builtIn        ADMIN, INSTRUCTOR, STUDENT: shown, but can't be changed or deleted
 * @param parentId       the role whose permissions this one also gets, or null
 * @param permissions    permission codes given to this role itself
 * @param allPermissions its own plus every inherited one: what its users may do
 * @param users          how many users have this role
 */
public record AdminRole(long id, String name, String description, boolean builtIn, Long parentId,
                        String parentName, List<String> permissions, List<String> allPermissions, long users) {
}
