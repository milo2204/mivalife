package com.miva.classes;

import java.util.List;

/**
 * One class style offered by the studio.
 *
 * @param id          URL-friendly key, e.g. "bachata"
 * @param name        display name
 * @param category    "Barre & Ballet" or "Latin & Urban"
 * @param description one or two sentences for the website
 * @param level       who it is for
 * @param durationMin length of one session in minutes
 * @param schedule    weekly time slots, e.g. "Mon 7:00 PM"
 * @param slots       the same weekly times, with spots left and capacity of each one's next date
 * @param imageUrl    the card's photo, e.g. "/api/classes/bachata/image?v=1803992400000"; null = none
 * @param registerMixed the card's button (set on the admin page): true = "Register mixed classes" (one
 *                    calendar with every class), false = "Register" (this class only)
 */
public record DanceClass(
        String id,
        String name,
        String category,
        String description,
        String level,
        int durationMin,
        List<String> schedule,
        List<ClassSlot> slots,
        String imageUrl,
        boolean registerMixed) {
}
