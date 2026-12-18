package com.miva.announcements;

import static com.miva.classes.ClassCatalog.STUDIO_ZONE;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.miva.domain.Announcement;
import com.miva.domain.AnnouncementImageRepository;
import com.miva.domain.AnnouncementRepository;
import com.miva.i18n.Lang;

/**
 * The home page's announcements carousel (public, no sign-in):
 *
 *   GET /api/announcements             the slides showing today, in carousel order and the page's language
 *   GET /api/announcements/{id}/image  a slide's image
 *
 * Slides are managed on the admin page (com.miva.admin.AnnouncementAdmin).
 */
@RestController
@RequestMapping("/api/announcements")
@Transactional(readOnly = true)
public class AnnouncementController {

    private final AnnouncementRepository announcements;
    private final AnnouncementImageRepository images;
    private final Clock clock;

    /** clock: the system clock unless a Clock bean exists (tests pin "today" with one). */
    public AnnouncementController(AnnouncementRepository announcements, AnnouncementImageRepository images,
                                  ObjectProvider<Clock> clock) {
        this.announcements = announcements;
        this.images = images;
        this.clock = clock.getIfAvailable(Clock::systemUTC);
    }

    /** Active slides whose dates include today (studio time); hidden, scheduled and ended ones are left out. */
    @GetMapping
    public List<AnnouncementSlide> current() {
        LocalDate today = LocalDate.now(clock.withZone(STUDIO_ZONE));
        return announcements.findAllByOrderBySortOrderAscIdAsc().stream()
                .filter(a -> a.showsOn(today))
                .map(AnnouncementController::slide)
                .toList();
    }

    /**
     * A slide's image. Its address (imageUrl) changes with every upload, so browsers may keep it for a year.
     * The type was checked from the bytes when uploaded.
     */
    @GetMapping("/{id}/image")
    public ResponseEntity<byte[]> image(@PathVariable long id) {
        return images.findById(id)
                .map(image -> ResponseEntity.ok()
                        .contentType(MediaType.parseMediaType(image.getContentType()))
                        .cacheControl(CacheControl.maxAge(Duration.ofDays(365)).cachePublic().immutable())
                        .body(image.getData()))
                .orElse(ResponseEntity.notFound().build());
    }

    private static AnnouncementSlide slide(Announcement a) {
        String url = a.getLinkUrl();
        return new AnnouncementSlide(a.getId(), Lang.pick(a.getTitle(), a.getTitleEs()),
                Lang.pick(a.getBody(), a.getBodyEs()), a.getImageUrl(),
                url == null ? null : Lang.pick(a.getLinkLabel(), a.getLinkLabelEs()), url);
    }
}
