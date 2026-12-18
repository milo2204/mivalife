package com.miva.admin;

import java.time.LocalDate;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Body of POST /api/admin/announcements and PUT /api/admin/announcements/{id}. Mirrored by
 * AnnouncementForm in frontend/src/admin/adminTypes.ts. Empty text = none (Spanish: the English is shown).
 *
 * @param body      formatted text from the admin page's editor, as HTML; cleaned by RichText before saving
 * @param linkLabel the button's text; give it together with linkUrl, or leave both empty for no button
 * @param linkUrl   where the button goes: a page of this website ("/#classes", "/faq.html") or a full
 *                  http(s):// address
 * @param startsOn  first day shown (studio time); null = from now on
 * @param endsOn    last day shown; null = no end. Not before startsOn
 * @param active    false = hidden from the website
 */
public record AnnouncementForm(
        @NotBlank @Size(max = 120) String title,
        @Size(max = 5000, message = "is too long") String body,
        @Size(max = 120) String titleEs,
        @Size(max = 5000, message = "is too long") String bodyEs,
        @Size(max = 40) String linkLabel,
        @Size(max = 40) String linkLabelEs,
        @Size(max = 500)
        // "/x" or "#x" on this website (not "//other-site"), or http(s)://; never javascript: and the like
        @Pattern(regexp = "^$|^(/(?!/)|#|https?://)\\S*$",
                message = "use a page of this website (e.g. /#classes) or a full address starting with https://")
        String linkUrl,
        LocalDate startsOn,
        LocalDate endsOn,
        boolean active) {
}
