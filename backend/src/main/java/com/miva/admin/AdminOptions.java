package com.miva.admin;

import java.util.List;

/** Choices for the admin page's forms. Mirrored by AdminOptions in frontend/src/admin/adminTypes.ts. */
public record AdminOptions(List<Option> categories, List<Option> instructors) {

    public record Option(long id, String name) {
    }
}
