package com.miva.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * The image of an announcement slide. Table: announcement_image, one row per slide at most (its id is the
 * slide's). Announcement.imageUpdatedAt tells whether a slide has one without loading it.
 */
@Entity
@Table(name = "announcement_image")
public class AnnouncementImage {

    @Id
    @Column(name = "announcement_id")
    private Long announcementId;

    /** image/jpeg, image/png or image/webp: checked from the bytes when uploaded */
    @Column(name = "content_type", nullable = false, length = 30)
    private String contentType;

    @Column(nullable = false)
    private byte[] data;

    protected AnnouncementImage() {
    }

    public AnnouncementImage(Long announcementId, String contentType, byte[] data) {
        this.announcementId = announcementId;
        this.contentType = contentType;
        this.data = data;
    }

    public Long getAnnouncementId() { return announcementId; }
    public String getContentType() { return contentType; }
    public byte[] getData() { return data; }

    public void replace(String contentType, byte[] data) {
        this.contentType = contentType;
        this.data = data;
    }
}
