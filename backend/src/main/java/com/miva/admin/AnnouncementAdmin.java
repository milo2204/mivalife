package com.miva.admin;

import static com.miva.classes.ClassCatalog.STUDIO_ZONE;

import java.time.Clock;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.miva.domain.Announcement;
import com.miva.domain.AnnouncementImage;
import com.miva.domain.AnnouncementImageRepository;
import com.miva.domain.AnnouncementRepository;

/** The admin page's Announcements: the home page's carousel slides. Needs announcements.manage. */
@Service
@Transactional
public class AnnouncementAdmin {

    private static final Logger log = LoggerFactory.getLogger(AnnouncementAdmin.class);

    private final AnnouncementRepository announcements;
    private final AnnouncementImageRepository images;
    private final Clock clock;

    public AnnouncementAdmin(AnnouncementRepository announcements, AnnouncementImageRepository images,
                             ObjectProvider<Clock> clock) {
        this.announcements = announcements;
        this.images = images;
        this.clock = clock.getIfAvailable(Clock::systemUTC);
    }

    /** Every slide, in carousel order. */
    @Transactional(readOnly = true)
    public List<AdminAnnouncement> list() {
        LocalDate today = today();
        return announcements.findAllByOrderBySortOrderAscIdAsc().stream().map(a -> toAdmin(a, today)).toList();
    }

    /** Adds a slide at the end of the carousel. */
    public AdminAnnouncement add(AnnouncementForm form, String adminEmail) {
        Announcement a = new Announcement(form.title().trim());
        apply(a, form);
        a.setSortOrder(announcements.maxSortOrder() + 1);
        announcements.save(a);
        log.info("ADMIN <{}> added announcement #{} '{}'", adminEmail, a.getId(), a.getTitle());
        return toAdmin(a, today());
    }

    public AdminAnnouncement update(long id, AnnouncementForm form, String adminEmail) {
        Announcement a = find(id);
        a.setTitle(form.title().trim());
        apply(a, form);
        log.info("ADMIN <{}> updated announcement #{} '{}'", adminEmail, id, a.getTitle());
        return toAdmin(a, today());
    }

    /** Deletes a slide and its image. */
    public void delete(long id, String adminEmail) {
        Announcement a = find(id);
        images.findById(id).ifPresent(images::delete);
        announcements.delete(a);
        log.info("ADMIN <{}> deleted announcement #{} '{}'", adminEmail, id, a.getTitle());
    }

    /** New carousel order: every slide's id, first to last. */
    public List<AdminAnnouncement> reorder(List<Long> ids, String adminEmail) {
        Map<Long, Announcement> all = announcements.findAll().stream()
                .collect(Collectors.toMap(Announcement::getId, Function.identity()));
        if (ids == null || ids.size() != all.size() || !all.keySet().equals(new HashSet<>(ids))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "The announcements changed meanwhile. Please reload the page and try again.");
        }
        for (int i = 0; i < ids.size(); i++) {
            all.get(ids.get(i)).setSortOrder(i + 1);
        }
        announcements.flush();
        log.info("ADMIN <{}> reordered the announcements: {}", adminEmail, ids);
        return list();
    }

    /** Sets or replaces the slide's image; the website shows it right away. */
    public AdminAnnouncement setImage(long id, ClassPhoto photo, String adminEmail) {
        Announcement a = find(id);
        images.findById(id).ifPresentOrElse(
                image -> image.replace(photo.contentType(), photo.data()),
                () -> images.save(new AnnouncementImage(id, photo.contentType(), photo.data())));
        a.setImageUpdatedAt(clock.instant());
        log.info("ADMIN <{}> set the image of announcement #{} ({}, {} KB)", adminEmail, id, photo.contentType(),
                photo.data().length / 1024);
        return toAdmin(a, today());
    }

    public AdminAnnouncement removeImage(long id, String adminEmail) {
        Announcement a = find(id);
        images.findById(id).ifPresent(images::delete);
        if (a.getImageUpdatedAt() != null) {
            a.setImageUpdatedAt(null);
            log.info("ADMIN <{}> removed the image of announcement #{}", adminEmail, id);
        }
        return toAdmin(a, today());
    }

    private static void apply(Announcement a, AnnouncementForm form) {
        boolean hasLabel = form.linkLabel() != null && !form.linkLabel().isBlank();
        boolean hasUrl = form.linkUrl() != null && !form.linkUrl().isBlank();
        if (hasLabel != hasUrl) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, hasLabel
                    ? "Add the address the button goes to, or clear the button's text."
                    : "Add the button's text, or clear its address.");
        }
        if (form.startsOn() != null && form.endsOn() != null && form.endsOn().isBefore(form.startsOn())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The last day can't be before the first day.");
        }
        // Formatted text: only the editor's safe tags are kept
        a.setBody(RichText.clean(form.body()));
        a.setTitleEs(form.titleEs());
        a.setBodyEs(RichText.clean(form.bodyEs()));
        a.setLinkLabel(form.linkLabel());
        a.setLinkLabelEs(hasLabel ? form.linkLabelEs() : null);
        a.setLinkUrl(form.linkUrl());
        a.setStartsOn(form.startsOn());
        a.setEndsOn(form.endsOn());
        a.setActive(form.active());
    }

    private Announcement find(long id) {
        return announcements.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                "That announcement no longer exists. Please reload the page."));
    }

    private LocalDate today() {
        return LocalDate.now(clock.withZone(STUDIO_ZONE));
    }

    private static AdminAnnouncement toAdmin(Announcement a, LocalDate today) {
        AdminAnnouncement.Status status;
        if (!a.isActive()) {
            status = AdminAnnouncement.Status.HIDDEN;
        } else if (a.getEndsOn() != null && today.isAfter(a.getEndsOn())) {
            status = AdminAnnouncement.Status.ENDED;
        } else if (a.getStartsOn() != null && today.isBefore(a.getStartsOn())) {
            status = AdminAnnouncement.Status.SCHEDULED;
        } else {
            status = AdminAnnouncement.Status.SHOWING;
        }
        return new AdminAnnouncement(a.getId(), a.getTitle(), a.getBody(), a.getTitleEs(), a.getBodyEs(),
                a.getLinkLabel(), a.getLinkLabelEs(), a.getLinkUrl(), a.getStartsOn(), a.getEndsOn(), a.isActive(),
                a.getSortOrder(), status, a.getImageUrl());
    }
}
