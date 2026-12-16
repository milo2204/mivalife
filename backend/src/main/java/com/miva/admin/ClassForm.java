package com.miva.admin;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Body of POST /api/admin/classes and PUT /api/admin/classes/{id}. Mirrored by ClassForm in
 * frontend/src/admin/adminTypes.ts.
 *
 * @param slug only used when adding a class; blank = made from the name ("Hip Hop" -> "hip-hop").
 *             It can't change later because it is in the website's URLs.
 * @param price cost of one class in US dollars, e.g. 18.00 (at most 2 decimals). Required when adding
 *              a class; when editing, null leaves the price as it is.
 * @param price4Classes cost of each class when the student takes 4 classes, in US dollars, e.g. 16.00;
 *                      same rules as price.
 */
public record ClassForm(
        @Size(max = 60) @Pattern(regexp = "^$|^[a-z0-9]+(-[a-z0-9]+)*$",
                message = "use lowercase letters, digits and dashes, e.g. hip-hop") String slug,
        @NotBlank @Size(max = 100) String name,
        @NotNull Long categoryId,
        @NotBlank @Size(max = 1000) String description,
        @NotBlank @Size(max = 60) String level,
        @Min(5) @Max(480) int durationMin,
        @Min(1) @Max(500) int defaultCapacity,
        @DecimalMin(value = "0.00", message = "can't be negative")
        @Digits(integer = 6, fraction = 2, message = "use dollars and cents, e.g. 18.00") BigDecimal price,
        @DecimalMin(value = "0.00", message = "can't be negative")
        @Digits(integer = 6, fraction = 2, message = "use dollars and cents, e.g. 16.00") BigDecimal price4Classes,
        boolean active,
        // Spanish text for the website's Spanish page; empty = show the English text
        @Size(max = 100) String nameEs,
        @Size(max = 1000) String descriptionEs,
        @Size(max = 60) String levelEs,
        // The card's button: true = "Register mixed classes", false = "Register"; null = false when adding,
        // unchanged when editing
        Boolean registerMixed) {
}
