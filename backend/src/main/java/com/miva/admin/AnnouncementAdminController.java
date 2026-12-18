package com.miva.admin;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.miva.security.StudioUser;

import jakarta.validation.Valid;

/**
 * The admin page's Announcements (the home page's carousel). Every call needs announcements.manage.
 *
 *   GET    /api/admin/announcements              every slide, in carousel order
 *   POST   /api/admin/announcements              add a slide (at the end)
 *   PUT    /api/admin/announcements/{id}         edit, hide or show a slide
 *   DELETE /api/admin/announcements/{id}         delete a slide
 *   PUT    /api/admin/announcements/order        new order: every slide's id, first to last
 *   POST   /api/admin/announcements/{id}/image   set the slide's image (multipart "image")
 *   DELETE /api/admin/announcements/{id}/image   remove the slide's image
 */
@RestController
@RequestMapping("/api/admin/announcements")
@PreAuthorize("hasAuthority('announcements.manage')")
public class AnnouncementAdminController {

    private final AnnouncementAdmin admin;

    public AnnouncementAdminController(AnnouncementAdmin admin) {
        this.admin = admin;
    }

    @GetMapping
    public List<AdminAnnouncement> list() {
        return admin.list();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AdminAnnouncement add(@Valid @RequestBody AnnouncementForm form, @AuthenticationPrincipal StudioUser user) {
        return admin.add(form, user.getUsername());
    }

    @PutMapping("/{id}")
    public AdminAnnouncement update(@PathVariable long id, @Valid @RequestBody AnnouncementForm form,
                                    @AuthenticationPrincipal StudioUser user) {
        return admin.update(id, form, user.getUsername());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable long id, @AuthenticationPrincipal StudioUser user) {
        admin.delete(id, user.getUsername());
    }

    @PutMapping("/order")
    public List<AdminAnnouncement> reorder(@RequestBody List<Long> ids, @AuthenticationPrincipal StudioUser user) {
        return admin.reorder(ids, user.getUsername());
    }

    /** A JPEG, PNG or WEBP of at most 5 MB (the same check as class photos). */
    @PostMapping(path = "/{id}/image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public AdminAnnouncement setImage(@PathVariable long id,
                                      @RequestPart(name = "image", required = false) MultipartFile image,
                                      @AuthenticationPrincipal StudioUser user) {
        return admin.setImage(id, ClassPhoto.from(image), user.getUsername());
    }

    @DeleteMapping("/{id}/image")
    public AdminAnnouncement removeImage(@PathVariable long id, @AuthenticationPrincipal StudioUser user) {
        return admin.removeImage(id, user.getUsername());
    }
}
