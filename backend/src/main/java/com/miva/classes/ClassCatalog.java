package com.miva.classes;

import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Component;

/**
 * The studio's class list.
 *
 * SAMPLE DATA: the descriptions, levels, durations and time slots below are
 * placeholders. Replace them with MIVA's real schedule. Later this list can
 * move to PostgreSQL (see Step 3 of the hosting guide) without changing the API.
 */
@Component
public class ClassCatalog {

    private static final String BARRE_BALLET = "Barre & Ballet";
    private static final String LATIN_URBAN = "Latin & Urban";

    private final List<DanceClass> classes = List.of(
            new DanceClass("barre", "Barre", BARRE_BALLET,
                    "Low-impact, high-burn workout at the ballet barre. Small movements that build strength, posture and balance.",
                    "All levels", 50, List.of("Mon 9:00 AM", "Wed 9:00 AM", "Sat 10:00 AM")),
            new DanceClass("ballet", "Ballet", BARRE_BALLET,
                    "Classical technique from the ground up: positions, port de bras, turns and grace.",
                    "Beginner", 60, List.of("Tue 6:00 PM", "Thu 6:00 PM")),
            new DanceClass("hip-hop", "Hip Hop", LATIN_URBAN,
                    "Grooves, footwork and choreography to today's music. Come ready to sweat.",
                    "All levels", 60, List.of("Mon 7:00 PM", "Sat 12:00 PM")),
            new DanceClass("merengue", "Merengue", LATIN_URBAN,
                    "The easiest Latin dance to start with: simple steps, lots of turns, nonstop fun.",
                    "Beginner", 45, List.of("Wed 7:00 PM")),
            new DanceClass("bachata", "Bachata", LATIN_URBAN,
                    "Learn the basic, partner connection and sensual styling of this Dominican classic.",
                    "Beginner to intermediate", 60, List.of("Tue 7:30 PM", "Fri 7:30 PM")),
            new DanceClass("reggaeton", "Reggaeton", LATIN_URBAN,
                    "High-energy choreography with perreo, dembow rhythm and attitude.",
                    "All levels", 50, List.of("Thu 7:30 PM", "Sat 1:15 PM")));

    public List<DanceClass> findAll() {
        return classes;
    }

    public Optional<DanceClass> findById(String id) {
        return classes.stream().filter(c -> c.id().equals(id)).findFirst();
    }
}
