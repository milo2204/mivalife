package com.miva.admin;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Body of POST /api/admin/categories and PUT /api/admin/categories/{id}. Mirrored by CategoryForm in
 * frontend/src/admin/adminTypes.ts.
 *
 * @param slug      only used when adding a category; blank = made from the name ("Latin & Urban" -> "latin-urban").
 *                  It can't change later.
 * @param sortOrder position in the website's filters, lowest first; null when adding = last
 */
public record CategoryForm(
        @Size(max = 60) @Pattern(regexp = "^$|^[a-z0-9]+(-[a-z0-9]+)*$",
                message = "use lowercase letters, digits and dashes, e.g. latin-urban") String slug,
        @NotBlank @Size(max = 100) String name,
        @Min(0) @Max(9999) Integer sortOrder,
        /* Spanish name for the website's Spanish page; empty = show the English name */
        @Size(max = 100) String nameEs) {
}
