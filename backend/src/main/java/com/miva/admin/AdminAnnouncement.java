package com.miva.admin;

import java.time.LocalDate;

/**
 * An announcement slide as the admin page shows it, hidden and past ones included. Mirrored by
 * AdminAnnouncement in frontend/src/admin/adminTypes.ts.
 *
 * @param startsOn first day shown (studio time); null = from now on
 * @param endsOn   last day shown; null = no end
 * @param active   false = hidden from the website
 * @param status   SHOWING (on the website today), SCHEDULED (starts later), ENDED or HIDDEN
 * @param imageUrl the slide's image (same address as on the website); null = none
 */
public record AdminAnnouncement(long id, String title, String body, String titleEs, String bodyEs,
                                String linkLabel, String linkLabelEs, String linkUrl,
                                LocalDate startsOn, LocalDate endsOn, boolean active, int sortOrder,
                                Status status, String imageUrl) {

    public enum Status { SHOWING, SCHEDULED, ENDED, HIDDEN }
}
