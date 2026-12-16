package com.miva.admin;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * A class as the admin page shows it, hidden ones included. Mirrored by AdminClass in
 * frontend/src/admin/adminTypes.ts.
 *
 * @param slug   id used by the public API, e.g. "bachata"
 * @param price  cost of one class in US dollars, e.g. 18.00; null = not set yet
 * @param price4Classes cost of each class when the student takes 4 classes, in US dollars, e.g. 16.00
 *                      (4 classes = 4 x this); null = not set yet
 * @param active false = hidden from the website and not bookable
 * @param nameEs        Spanish name for the website's Spanish page; null = the English one is shown
 * @param descriptionEs Spanish description; null = the English one
 * @param levelEs       Spanish level; null = the English one
 * @param imageUrl      where the card's photo loads from (same as on the website); null = no photo
 * @param registerMixed the card's button: true = "Register mixed classes", false = "Register"
 */
public record AdminClass(long id, String slug, String name, long categoryId, String categoryName,
                         String description, String level, int durationMin, int defaultCapacity,
                         BigDecimal price, BigDecimal price4Classes, boolean active, int sortOrder,
                         List<Slot> schedules, String nameEs, String descriptionEs, String levelEs,
                         String imageUrl, boolean registerMixed) {

    /**
     * One weekly time.
     *
     * @param dayOfWeek   1 = Monday ... 7 = Sunday
     * @param startTime   "19:30"
     * @param durationMin null = the class's duration
     * @param capacity    null = the class's default capacity
     * @param validUntil  null = no end date
     * @param active      false = removed (kept because past sessions point to it)
     */
    public record Slot(long id, int dayOfWeek, String startTime, Integer durationMin, Integer capacity,
                       Long instructorId, String instructorName, LocalDate validFrom, LocalDate validUntil,
                       boolean active) {
    }
}
